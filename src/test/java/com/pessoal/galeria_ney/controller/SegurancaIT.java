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
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Regressão das falhas críticas: usa JWT real, passando por todo o filtro de segurança. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
class SegurancaIT {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ObraRepository obras;
    @Autowired TokenService tokens;
    @Autowired PasswordEncoder encoder;
    @MockitoBean MidiaStorageService storage;

    Usuario user, outro, admin;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        obras.deleteAll();
        usuarios.deleteAll();
        user = usuarios.save(new Usuario("user@x.com", encoder.encode("senha-user-1"), UserRole.USER));
        outro = usuarios.save(new Usuario("outro@x.com", encoder.encode("senha-outro-1"), UserRole.USER));
        admin = usuarios.save(new Usuario("admin@x.com", encoder.encode("senha-admin-1"), UserRole.ADMIN));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private String bearer(Usuario u) {
        return "Bearer " + tokens.generateToken(u);
    }

    private MockHttpServletRequestBuilder editar(Usuario alvo, Usuario autor, String login, String role, String senha) {
        var r = multipart(HttpMethod.PUT, "/auth/usuarios/" + alvo.getId())
                .param("login", login).header("Authorization", bearer(autor));
        if (role != null) r.param("role", role);
        if (senha != null) r.param("senha", senha);
        return r;
    }

    private MockHttpServletRequestBuilder postObra(Usuario autor, String json) {
        return post("/obras").header("Authorization", bearer(autor))
                .contentType(MediaType.APPLICATION_JSON).content(json);
    }

    // ---------- Falha 1: escalada de privilégio e takeover ----------

    @Test
    @DisplayName("USER não consegue se promover a ADMIN: role enviada é ignorada")
    void userNaoViraAdmin() throws Exception {
        mvc.perform(editar(user, user, "user@x.com", "ADMIN", null)).andExpect(status().isOk());
        assertEquals(UserRole.USER, usuarios.findById(user.getId()).orElseThrow().getRole());
    }

    @Test
    @DisplayName("USER não consegue alterar a senha de outro usuário (403)")
    void userNaoTrocaSenhaDeOutro() throws Exception {
        mvc.perform(editar(admin, user, "admin@x.com", "ADMIN", "hackeado123")).andExpect(status().isForbidden());
        assertTrue(encoder.matches("senha-admin-1", usuarios.findById(admin.getId()).orElseThrow().getSenha()));
    }

    @Test
    @DisplayName("USER edita o próprio perfil e a nova senha vale no login")
    void userEditaProprioPerfil() throws Exception {
        mvc.perform(editar(user, user, "user@x.com", null, "nova-senha-123")).andExpect(status().isOk());
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"login\":\"user@x.com\",\"senha\":\"nova-senha-123\"}")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("ADMIN pode promover outro usuário")
    void adminPromoveUsuario() throws Exception {
        mvc.perform(editar(user, admin, "user@x.com", "ADMIN", null)).andExpect(status().isOk());
        assertEquals(UserRole.ADMIN, usuarios.findById(user.getId()).orElseThrow().getRole());
    }

    @Test
    @DisplayName("Não permite rebaixar o último ADMIN")
    void naoRebaixaUltimoAdmin() throws Exception {
        mvc.perform(editar(admin, admin, "admin@x.com", "USER", null)).andExpect(status().isBadRequest());
        assertEquals(UserRole.ADMIN, usuarios.findById(admin.getId()).orElseThrow().getRole());
    }

    @Test
    @DisplayName("Login duplicado e senha curta retornam 400, não 500")
    void loginDuplicadoESenhaCurta() throws Exception {
        mvc.perform(editar(user, user, "outro@x.com", null, null)).andExpect(status().isBadRequest());
        mvc.perform(editar(user, user, "user@x.com", null, "abc")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Registro de usuário continua restrito ao ADMIN")
    void registroSoAdmin() throws Exception {
        var req = multipart("/auth/register").param("login", "n@x.com").param("senha", "senha-nova-1").param("role", "USER");
        mvc.perform(req.header("Authorization", bearer(user))).andExpect(status().isForbidden());
    }

    // ---------- Falha 2: obra sem URL envenenava a vitrine ----------

    @Test
    @DisplayName("POST de IMAGEM sem URL retorna 400 e NÃO grava a obra")
    void imagemSemUrlNaoEGravada() throws Exception {
        mvc.perform(postObra(user, "{\"titulo\":\"x\",\"tipo\":\"IMAGEM\"}")).andExpect(status().isBadRequest());
        assertEquals(0, obras.count());
        mvc.perform(get("/obras")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Listagem não quebra mesmo se existir obra legada sem URL no banco")
    void listagemToleraObraLegadaSemUrl() throws Exception {
        obras.save(Obra.builder().titulo("legada").tipo(TipoObra.IMAGEM).autor(user).build());
        mvc.perform(get("/obras")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Editar só o título de uma imagem mantém a URL")
    void editarTituloMantemUrl() throws Exception {
        Obra o = obras.save(Obra.builder().titulo("a").tipo(TipoObra.IMAGEM).urlMidia("https://cdn.exemplo.com/a.jpg").autor(user).build());
        mvc.perform(put("/obras/" + o.getId()).header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content("{\"titulo\":\"novo\",\"tipo\":\"IMAGEM\"}"))
                .andExpect(status().isOk());
        Obra salva = obras.findById(o.getId()).orElseThrow();
        assertEquals("novo", salva.getTitulo());
        assertEquals("https://cdn.exemplo.com/a.jpg", salva.getUrlMidia());
    }

    // ---------- Falha 3: links maliciosos ----------

    @Test
    @DisplayName("Rejeita javascript:, domínio falso e imagem com esquema perigoso")
    void rejeitaUrlsMaliciosas() throws Exception {
        mvc.perform(postObra(user, "{\"titulo\":\"x\",\"tipo\":\"VIDEO_YOUTUBE\",\"urlMidia\":\"javascript:alert(1)//youtube.com/embed/\"}")).andExpect(status().isBadRequest());
        mvc.perform(postObra(user, "{\"titulo\":\"x\",\"tipo\":\"AUDIO_SPOTIFY\",\"urlMidia\":\"https://evil.com/?spotify.com/embed/\"}")).andExpect(status().isBadRequest());
        mvc.perform(postObra(user, "{\"titulo\":\"x\",\"tipo\":\"IMAGEM\",\"urlMidia\":\"javascript:alert(1)\"}")).andExpect(status().isBadRequest());
        assertEquals(0, obras.count());
    }

    @Test
    @DisplayName("Aceita link legítimo do YouTube")
    void aceitaYoutubeValido() throws Exception {
        mvc.perform(postObra(user, "{\"titulo\":\"x\",\"tipo\":\"VIDEO_YOUTUBE\",\"urlMidia\":\"https://youtu.be/dQw4w9WgXcQ?si=abc\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.urlEmbed").value("https://www.youtube.com/embed/dQw4w9WgXcQ"));
    }

    // ---------- Obra excluída ----------

    @Test
    @DisplayName("GET de obra excluída retorna 404")
    void obraExcluidaRetorna404() throws Exception {
        Obra o = obras.save(Obra.builder().titulo("a").tipo(TipoObra.IMAGEM).urlMidia("https://cdn.exemplo.com/a.jpg").autor(user).build());
        mvc.perform(delete("/obras/" + o.getId()).header("Authorization", bearer(user))).andExpect(status().isNoContent());
        mvc.perform(get("/obras/" + o.getId())).andExpect(status().isNotFound());
    }
}
