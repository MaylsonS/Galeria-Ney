package com.pessoal.galeria_ney.controller;

import com.pessoal.galeria_ney.domain.UserRole;
import com.pessoal.galeria_ney.domain.Usuario;
import com.pessoal.galeria_ney.dto.AuthenticationDTO;
import com.pessoal.galeria_ney.dto.LoginResponseDTO;
import com.pessoal.galeria_ney.dto.UsuarioResponseDTO;
import com.pessoal.galeria_ney.service.UsuarioService;
import com.pessoal.galeria_ney.service.TokenService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("auth")
public class AuthenticationController {

    private final AuthenticationManager authenticationManager;
    private final UsuarioService usuarioService;
    private final TokenService tokenService;

    public AuthenticationController(AuthenticationManager authenticationManager, UsuarioService usuarioService, TokenService tokenService) {
        this.authenticationManager = authenticationManager;
        this.usuarioService = usuarioService;
        this.tokenService = tokenService;
    }


    @PostMapping("/login")
    public ResponseEntity login(@RequestBody @Valid AuthenticationDTO data) {
        var usernamePassword = new UsernamePasswordAuthenticationToken(data.login(), data.senha());
        var auth = this.authenticationManager.authenticate(usernamePassword);

        var token = tokenService.generateToken((Usuario) auth.getPrincipal());

        return ResponseEntity.ok(new LoginResponseDTO(token));
    }

    @PostMapping(value = "/register", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UsuarioResponseDTO> register(
            @RequestParam("login") String login,
            @RequestParam("senha") String senha,
            @RequestParam("role") UserRole role,
            @RequestParam(value = "descricao", required = false) String descricao,
            @RequestPart(value = "foto", required = false) MultipartFile foto) {

        Usuario novo = usuarioService.registrar(login, senha, role, descricao, foto);
        return ResponseEntity.ok(new UsuarioResponseDTO(novo));
    }

    // ADMIN edita qualquer usuário; um USER só edita o próprio perfil (regra no UsuarioService).
    @PutMapping(value = "/usuarios/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UsuarioResponseDTO> atualizarUsuario(
            @PathVariable java.util.UUID id,
            @RequestParam("login") String login,
            @RequestParam(value = "senha", required = false) String senha,
            @RequestParam(value = "role", required = false) UserRole role,
            @RequestParam(value = "descricao", required = false) String descricao,
            @RequestPart(value = "foto", required = false) MultipartFile foto) {

        Usuario atualizado = usuarioService.atualizar(id, login, senha, role, descricao, foto);
        return ResponseEntity.ok(new UsuarioResponseDTO(atualizado));
    }
}
