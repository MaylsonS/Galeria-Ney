package com.pessoal.galeria_ney.service;

import com.pessoal.galeria_ney.domain.UserRole;
import com.pessoal.galeria_ney.domain.Usuario;
import com.pessoal.galeria_ney.infra.exception.RegraDeNegocioException;
import com.pessoal.galeria_ney.repository.UsuarioRepository;
import com.pessoal.galeria_ney.service.storage.MidiaStorageService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@Service
public class UsuarioService {

    static final int TAMANHO_MINIMO_SENHA = 4;

    private final UsuarioRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final MidiaStorageService storageService;

    public UsuarioService(UsuarioRepository repository, PasswordEncoder passwordEncoder, MidiaStorageService storageService) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.storageService = storageService;
    }

    public List<Usuario> listarTodos() {
        return repository.findAll();
    }


    public Usuario registrar(String login, String senha, UserRole role, String descricao, MultipartFile foto) {
        String loginLimpo = validarLogin(login);
        validarSenha(senha);
        if (repository.findByLogin(loginLimpo) != null) {
            throw new RegraDeNegocioException("login", "Este login já está em uso.");
        }

        Usuario novo = new Usuario(loginLimpo, passwordEncoder.encode(senha), role);
        novo.setDescricao(descricao);
        if (foto != null && !foto.isEmpty()) {
            novo.setFotoPerfil(storageService.upload(foto));
        }
        return repository.save(novo);
    }


    public Usuario atualizar(UUID id, String login, String senha, UserRole role, String descricao, MultipartFile foto) {
        Usuario logado = getUsuarioLogado();
        boolean admin = logado.getRole() == UserRole.ADMIN;

        if (!admin && !logado.getId().equals(id)) {
            throw new AccessDeniedException("Você só pode editar o seu próprio perfil.");
        }

        Usuario usuario = repository.findById(id)
                .orElseThrow(() -> new RegraDeNegocioException("id", "Usuário não encontrado"));

        String loginLimpo = validarLogin(login);
        Usuario existente = (Usuario) repository.findByLogin(loginLimpo);
        if (existente != null && !existente.getId().equals(id)) {
            throw new RegraDeNegocioException("login", "Este login já está em uso.");
        }
        usuario.setLogin(loginLimpo);
        usuario.setDescricao(descricao);

        if (admin && role != null) {
            validarNaoRebaixarUltimoAdmin(usuario, role);
            usuario.setRole(role);
        }

        if (senha != null && !senha.isBlank()) {
            validarSenha(senha);
            usuario.setSenha(passwordEncoder.encode(senha));
        }

        if (foto != null && !foto.isEmpty()) {
            usuario.setFotoPerfil(storageService.upload(foto));
        }

        return repository.save(usuario);
    }

    private void validarNaoRebaixarUltimoAdmin(Usuario alvo, UserRole novoPapel) {
        if (alvo.getRole() == UserRole.ADMIN && novoPapel != UserRole.ADMIN
                && repository.countByRole(UserRole.ADMIN) <= 1) {
            throw new RegraDeNegocioException("role", "Não é possível remover o último administrador do sistema.");
        }
    }

    private String validarLogin(String login) {
        if (login == null || login.isBlank()) {
            throw new RegraDeNegocioException("login", "O login é obrigatório.");
        }
        return login.trim();
    }

    private void validarSenha(String senha) {
        if (senha == null || senha.length() < TAMANHO_MINIMO_SENHA) {
            throw new RegraDeNegocioException("senha", "A senha deve ter no mínimo " + TAMANHO_MINIMO_SENHA + " caracteres.");
        }
    }

    private Usuario getUsuarioLogado() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Usuario usuario)) {
            throw new AccessDeniedException("Autenticação necessária.");
        }
        return usuario;
    }
}
