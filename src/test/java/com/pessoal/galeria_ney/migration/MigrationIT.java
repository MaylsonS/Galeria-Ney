package com.pessoal.galeria_ney.migration;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.*;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Roda as migrations num PostgreSQL de verdade (embutido, não precisa de Docker):
 * banco novo, banco legado criado pelo ddl-auto=update e falhas esperadas.
 */
class MigrationIT {

    static EmbeddedPostgres pg;

    @BeforeAll
    static void iniciar() throws Exception {
        pg = EmbeddedPostgres.start();
    }

    @AfterAll
    static void encerrar() throws Exception {
        pg.close();
    }

    // ---------- infraestrutura ----------

    private DataSource novoBanco() throws Exception {
        String nome = "db_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection c = pg.getPostgresDatabase().getConnection(); Statement st = c.createStatement()) {
            st.execute("CREATE DATABASE " + nome);
        }
        return pg.getDatabase("postgres", nome);
    }

    /** Mesma configuração de produção: baseline-on-migrate com baseline na versão 1. */
    private Flyway flyway(DataSource ds) {
        return Flyway.configure().dataSource(ds).locations("classpath:db/migration")
                .baselineOnMigrate(true).baselineVersion("1").load();
    }

    private void exec(DataSource ds, String sql) throws SQLException {
        try (Connection c = ds.getConnection(); Statement st = c.createStatement()) {
            st.execute(sql);
        }
    }

    private String um(DataSource ds, String sql) throws SQLException {
        try (Connection c = ds.getConnection(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            return rs.next() ? rs.getString(1) : null;
        }
    }

    private String script(String nome) throws Exception {
        try (var in = MigrationIT.class.getResourceAsStream("/db/migration/" + nome)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private void criarSchemaLegado(DataSource ds) throws Exception {
        exec(ds, script("V1__baseline.sql"));
    }

    private static final String USUARIO = "'11111111-1111-1111-1111-111111111111'";
    private static final String OBRA = "'22222222-2222-2222-2222-222222222222'";

    private void semear(DataSource ds, String autorDaObra) throws Exception {
        exec(ds, "INSERT INTO tb_usuarios (id, login, senha, role) VALUES (" + USUARIO + ", 'a@x.com', 'x', 'USER')");
        exec(ds, "INSERT INTO tb_obras (id, titulo, tipo, ativo, autor_id) VALUES (" + OBRA + ", 'Obra', 'IMAGEM', true, " + autorDaObra + ")");
    }

    // ---------- banco novo ----------

    @Test
    @DisplayName("Banco novo: aplica V1 e V2 e cria as restrições de integridade")
    void bancoNovo() throws Exception {
        DataSource ds = novoBanco();
        var resultado = flyway(ds).migrate();

        assertEquals(2, resultado.migrationsExecuted);
        assertNotNull(um(ds, "SELECT to_regclass('tb_comentarios')"));
        assertEquals("NO", um(ds, "SELECT is_nullable FROM information_schema.columns WHERE table_name='tb_obras' AND column_name='autor_id'"));
        assertEquals("NO", um(ds, "SELECT is_nullable FROM information_schema.columns WHERE table_name='obra_curtidas' AND column_name='usuario_id'"));
        assertEquals("1", um(ds, "SELECT count(*) FROM pg_constraint WHERE conrelid='obra_curtidas'::regclass AND contype='p'"));

        semear(ds, USUARIO);
        exec(ds, "INSERT INTO obra_curtidas (obra_id, usuario_id) VALUES (" + OBRA + ", " + USUARIO + ")");
        assertThrows(SQLException.class,
                () -> exec(ds, "INSERT INTO obra_curtidas (obra_id, usuario_id) VALUES (" + OBRA + ", " + USUARIO + ")"),
                "o banco deve recusar a mesma curtida duas vezes");
        assertThrows(SQLException.class,
                () -> exec(ds, "INSERT INTO tb_obras (id, titulo, tipo, ativo, autor_id) VALUES (gen_random_uuid(), 'x', 'IMAGEM', true, NULL)"),
                "o banco deve recusar obra sem autor");
        assertThrows(SQLException.class,
                () -> exec(ds, "INSERT INTO tb_obras (id, titulo, tipo, ativo, autor_id) VALUES (gen_random_uuid(), 'x', 'VIDEO', true, " + USUARIO + ")"),
                "o banco deve recusar tipo de obra desconhecido");
    }

    // ---------- banco legado ----------

    @Test
    @DisplayName("Banco legado: pula o V1 (baseline), roda só o V2 e limpa curtidas duplicadas e nulas")
    void bancoLegado() throws Exception {
        DataSource ds = novoBanco();
        criarSchemaLegado(ds);
        semear(ds, USUARIO);
        // sujeira que o schema antigo permitia
        exec(ds, "INSERT INTO obra_curtidas (obra_id, usuario_id) VALUES (" + OBRA + ", " + USUARIO + "), (" + OBRA + ", " + USUARIO + "), (" + OBRA + ", NULL)");

        var resultado = flyway(ds).migrate();

        assertEquals(1, resultado.migrationsExecuted, "só o V2 deve rodar; o V1 é a baseline");
        assertEquals("1", um(ds, "SELECT count(*) FROM obra_curtidas"));
        assertEquals("1", um(ds, "SELECT count(*) FROM tb_obras"), "os dados existentes devem ser preservados");

        List<String> historico = new ArrayList<>();
        try (Connection c = ds.getConnection(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT version || ':' || type FROM flyway_schema_history ORDER BY installed_rank")) {
            while (rs.next()) historico.add(rs.getString(1));
        }
        assertEquals(List.of("1:BASELINE", "2:SQL"), historico);
    }

    @Test
    @DisplayName("Banco legado com obra sem autor: a migration falha com mensagem clara e não altera nada")
    void obraSemAutorBloqueiaAMigration() throws Exception {
        DataSource ds = novoBanco();
        criarSchemaLegado(ds);
        semear(ds, "NULL");

        FlywayException erro = assertThrows(FlywayException.class, () -> flyway(ds).migrate());

        assertTrue(erro.getMessage().contains("obras sem autor"), erro.getMessage());
        assertNull(um(ds, "SELECT to_regclass('tb_comentarios')"), "a migration é transacional: nada pode ficar pela metade");
        assertEquals("YES", um(ds, "SELECT is_nullable FROM information_schema.columns WHERE table_name='tb_obras' AND column_name='autor_id'"));
    }

    @Test
    @DisplayName("Banco que o ddl-auto=update já alterou (tabela de comentários e PK existentes): V2 roda sem erro")
    void v2EhSeguroSobreBancoJaAlterado() throws Exception {
        DataSource ds = novoBanco();
        criarSchemaLegado(ds);
        semear(ds, USUARIO);
        exec(ds, script("V2__comentarios_e_integridade.sql")); // simula o update já ter aplicado tudo

        assertDoesNotThrow(() -> flyway(ds).migrate());
        assertEquals("1", um(ds, "SELECT count(*) FROM pg_constraint WHERE conrelid='obra_curtidas'::regclass AND contype='p'"));
    }
}
