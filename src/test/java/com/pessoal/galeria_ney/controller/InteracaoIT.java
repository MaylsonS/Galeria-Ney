package com.pessoal.galeria_ney.controller;

import com.pessoal.galeria_ney.domain.*;
import com.pessoal.galeria_ney.repository.*;
import com.pessoal.galeria_ney.service.TokenService;
import com.pessoal.galeria_ney.service.storage.MidiaStorageService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Curtidas e comentários de ponta a ponta, com JWT real passando pelo filtro de segurança. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
class InteracaoIT {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ObraRepository obras;
    @Autowired ComentarioRepository comentarios;
    @Autowired TokenService tokens;
    @MockitoBean MidiaStorageService storage;

    Usuario dono, leitor, outro, admin;
    Obra obra;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        comentarios.deleteAll();
        obras.deleteAll();
        usuarios.deleteAll();
        dono = usuarios.save(new Usuario("dono@x.com", "x", UserRole.USER));
        leitor = usuarios.save(new Usuario("leitor@x.com", "x", UserRole.USER));
        outro = usuarios.save(new Usuario("outro@x.com", "x", UserRole.USER));
        admin = usuarios.save(new Usuario("admin@x.com", "x", UserRole.ADMIN));
        obra = obras.save(Obra.builder().titulo("Obra").tipo(TipoObra.IMAGEM).urlMidia("https://cdn.exemplo.com/a.jpg").autor(dono).build());
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private String bearer(Usuario u) {
        return "Bearer " + tokens.generateToken(u);
    }

    private String comentar(Usuario u, String texto) throws Exception {
        String json = mvc.perform(post("/obras/" + obra.getId() + "/comentarios").header("Authorization", bearer(u))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"texto\":\"" + texto + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");
    }

    // ---------- Curtidas ----------

    @Test
    @DisplayName("Curtir uma vez funciona; a segunda vez do mesmo usuário é recusada e o total não muda")
    void umaCurtidaPorUsuario() throws Exception {
        String url = "/obras/" + obra.getId() + "/curtidas";
        mvc.perform(post(url).header("Authorization", bearer(leitor))).andExpect(status().isNoContent());
        mvc.perform(post(url).header("Authorization", bearer(leitor))).andExpect(status().isBadRequest());
        mvc.perform(post(url).header("Authorization", bearer(outro))).andExpect(status().isNoContent());

        mvc.perform(get("/obras/" + obra.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCurtidas").value(2))
                .andExpect(jsonPath("$.curtidoPorMim").value(false));
        mvc.perform(get("/obras/" + obra.getId()).header("Authorization", bearer(leitor)))
                .andExpect(jsonPath("$.curtidoPorMim").value(true));
    }

    @Test
    @DisplayName("Descurtir devolve o contador e permite curtir de novo")
    void descurtir() throws Exception {
        String url = "/obras/" + obra.getId() + "/curtidas";
        mvc.perform(post(url).header("Authorization", bearer(leitor))).andExpect(status().isNoContent());
        mvc.perform(delete(url).header("Authorization", bearer(leitor))).andExpect(status().isNoContent());
        mvc.perform(delete(url).header("Authorization", bearer(leitor))).andExpect(status().isBadRequest());
        mvc.perform(get("/obras/" + obra.getId())).andExpect(jsonPath("$.totalCurtidas").value(0));
        mvc.perform(post(url).header("Authorization", bearer(leitor))).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Curtir sem login é bloqueado")
    void curtirSemLogin() throws Exception {
        mvc.perform(post("/obras/" + obra.getId() + "/curtidas")).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Curtir obra inexistente ou excluída retorna 404")
    void curtirObraInexistente() throws Exception {
        mvc.perform(post("/obras/" + java.util.UUID.randomUUID() + "/curtidas").header("Authorization", bearer(leitor)))
                .andExpect(status().isNotFound());
        obra.setAtivo(false);
        obras.save(obra);
        mvc.perform(post("/obras/" + obra.getId() + "/curtidas").header("Authorization", bearer(leitor)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("A listagem pública traz total de curtidas e curtidoPorMim")
    void listagemTrazContador() throws Exception {
        mvc.perform(post("/obras/" + obra.getId() + "/curtidas").header("Authorization", bearer(leitor))).andExpect(status().isNoContent());
        mvc.perform(get("/obras").header("Authorization", bearer(leitor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].totalCurtidas").value(1))
                .andExpect(jsonPath("$.content[0].curtidoPorMim").value(true));
    }

    // ---------- Comentários ----------

    @Test
    @DisplayName("O mesmo usuário comenta várias vezes e qualquer visitante lê os comentários")
    void variosComentarios() throws Exception {
        comentar(leitor, "primeiro");
        comentar(leitor, "segundo");
        comentar(leitor, "terceiro");

        mvc.perform(get("/obras/" + obra.getId() + "/comentarios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].texto").value("terceiro"))
                .andExpect(jsonPath("$.content[0].autorLogin").value("leitor@x.com"));
    }

    @Test
    @DisplayName("Comentar sem login, vazio ou acima de 500 caracteres é bloqueado")
    void comentarioInvalido() throws Exception {
        String url = "/obras/" + obra.getId() + "/comentarios";
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content("{\"texto\":\"oi\"}")).andExpect(status().isForbidden());
        mvc.perform(post(url).header("Authorization", bearer(leitor)).contentType(MediaType.APPLICATION_JSON).content("{\"texto\":\"  \"}")).andExpect(status().isBadRequest());
        mvc.perform(post(url).header("Authorization", bearer(leitor)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"texto\":\"" + "a".repeat(501) + "\"}")).andExpect(status().isBadRequest());
        assertEquals(0, comentarios.count());
    }

    @Test
    @DisplayName("Comentários de obra excluída não ficam acessíveis")
    void obraExcluidaEscondeComentarios() throws Exception {
        comentar(leitor, "oi");
        mvc.perform(delete("/obras/" + obra.getId()).header("Authorization", bearer(dono))).andExpect(status().isNoContent());
        mvc.perform(get("/obras/" + obra.getId() + "/comentarios")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Exclusão: autor, dono da obra e ADMIN podem; outro usuário recebe 403")
    void exclusaoDeComentario() throws Exception {
        String base = "/obras/" + obra.getId() + "/comentarios/";
        String c1 = comentar(leitor, "um");
        mvc.perform(delete(base + c1).header("Authorization", bearer(outro))).andExpect(status().isForbidden());
        mvc.perform(delete(base + c1).header("Authorization", bearer(leitor))).andExpect(status().isNoContent());

        String c2 = comentar(leitor, "dois");
        mvc.perform(delete(base + c2).header("Authorization", bearer(dono))).andExpect(status().isNoContent());

        String c3 = comentar(leitor, "tres");
        mvc.perform(delete(base + c3).header("Authorization", bearer(admin))).andExpect(status().isNoContent());
        mvc.perform(delete(base + c3).header("Authorization", bearer(admin))).andExpect(status().isNotFound());
    }
}
