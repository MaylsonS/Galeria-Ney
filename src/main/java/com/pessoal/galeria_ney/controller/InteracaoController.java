package com.pessoal.galeria_ney.controller;

import com.pessoal.galeria_ney.domain.Comentario;
import com.pessoal.galeria_ney.domain.Usuario;
import com.pessoal.galeria_ney.dto.ComentarioRequestDTO;
import com.pessoal.galeria_ney.dto.ComentarioResponseDTO;
import com.pessoal.galeria_ney.service.ComentarioService;
import com.pessoal.galeria_ney.service.InteracaoService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Curtidas e comentários de uma obra. Leitura de comentários é pública (GET /obras/** em SecurityConfigurations);
 * curtir, comentar e excluir exigem login.
 */
@RestController
@RequestMapping("/obras/{obraId}")
public class InteracaoController {

    private final InteracaoService interacaoService;
    private final ComentarioService comentarioService;

    public InteracaoController(InteracaoService interacaoService, ComentarioService comentarioService) {
        this.interacaoService = interacaoService;
        this.comentarioService = comentarioService;
    }

    @PostMapping("/curtidas")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> curtir(@PathVariable UUID obraId, @AuthenticationPrincipal Usuario logado) {
        interacaoService.curtirObra(obraId, logado.getId());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/curtidas")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> descurtir(@PathVariable UUID obraId, @AuthenticationPrincipal Usuario logado) {
        interacaoService.descurtirObra(obraId, logado.getId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/comentarios")
    public ResponseEntity<Page<ComentarioResponseDTO>> listarComentarios(
            @PathVariable UUID obraId,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(comentarioService.listar(obraId, pageable).map(ComentarioResponseDTO::new));
    }

    @PostMapping("/comentarios")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ComentarioResponseDTO> comentar(
            @PathVariable UUID obraId,
            @Valid @RequestBody ComentarioRequestDTO dados,
            @AuthenticationPrincipal Usuario logado) {
        Comentario criado = comentarioService.comentar(obraId, dados.texto(), logado);
        return ResponseEntity.status(HttpStatus.CREATED).body(new ComentarioResponseDTO(criado));
    }

    @DeleteMapping("/comentarios/{comentarioId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> excluirComentario(
            @PathVariable UUID obraId,
            @PathVariable UUID comentarioId,
            @AuthenticationPrincipal Usuario logado) {
        comentarioService.excluir(obraId, comentarioId, logado);
        return ResponseEntity.noContent().build();
    }
}
