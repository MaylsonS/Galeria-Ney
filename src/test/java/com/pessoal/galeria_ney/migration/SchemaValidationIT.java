package com.pessoal.galeria_ney.migration;

import com.pessoal.galeria_ney.domain.*;
import com.pessoal.galeria_ney.repository.ComentarioRepository;
import com.pessoal.galeria_ney.repository.ObraRepository;
import com.pessoal.galeria_ney.repository.UsuarioRepository;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Sobe a aplicação inteira contra um PostgreSQL real, com Flyway ligado e ddl-auto=validate.
 * Se uma entidade divergir do schema das migrations, o contexto nem inicia e este teste quebra.
 */
@SpringBootTest(properties = {
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.show-sql=false"
})
@ActiveProfiles("test")
class SchemaValidationIT {

    static EmbeddedPostgres pg;

    @DynamicPropertySource
    static void banco(DynamicPropertyRegistry registry) throws Exception {
        pg = EmbeddedPostgres.start();
        registry.add("spring.datasource.url", () -> pg.getJdbcUrl("postgres", "postgres"));
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "");
    }

    @AfterAll
    static void encerrar() throws Exception {
        pg.close();
    }

    @Autowired UsuarioRepository usuarios;
    @Autowired ObraRepository obras;
    @Autowired ComentarioRepository comentarios;
    @Autowired JdbcTemplate jdbc;

    @Test
    @Transactional
    @DisplayName("As entidades batem com o schema das migrations (validate) e persistem em Postgres real")
    void entidadesPersistemNoSchemaMigrado() {
        Usuario autor = usuarios.save(new Usuario("autor-" + UUID.randomUUID() + "@x.com", "x", UserRole.USER));
        Obra obra = obras.save(Obra.builder().titulo("Obra").tipo(TipoObra.IMAGEM)
                .urlMidia("https://cdn.exemplo.com/a.jpg").autor(autor).build());
        comentarios.save(Comentario.builder().obra(obra).autor(autor).texto("oi").build());

        assertEquals(1, comentarios.findByObraId(obra.getId(), org.springframework.data.domain.PageRequest.of(0, 10)).getTotalElements());
        assertTrue(obras.findById(obra.getId()).orElseThrow().getMidias().isEmpty());
    }

    @Test
    @DisplayName("A curtida duplicada é barrada pelo próprio banco, não só pelo service")
    void bancoBarraCurtidaDuplicada() {
        Usuario autor = usuarios.save(new Usuario("autor-" + UUID.randomUUID() + "@x.com", "x", UserRole.USER));
        Obra obra = obras.save(Obra.builder().titulo("Obra").tipo(TipoObra.IMAGEM)
                .urlMidia("https://cdn.exemplo.com/a.jpg").autor(autor).build());

        jdbc.update("INSERT INTO obra_curtidas (obra_id, usuario_id) VALUES (?, ?)", obra.getId(), autor.getId());
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("INSERT INTO obra_curtidas (obra_id, usuario_id) VALUES (?, ?)", obra.getId(), autor.getId()));
    }
}
