package com.pessoal.galeria_ney.dto;

import com.pessoal.galeria_ney.domain.Comentario;

import java.time.LocalDateTime;
import java.util.UUID;

public record ComentarioResponseDTO(
        UUID id,
        String texto,
        UUID obraId,
        UUID autorId,
        String autorLogin,
        String autorFoto,
        LocalDateTime dataCriacao
) {
    public ComentarioResponseDTO(Comentario c) {
        this(c.getId(), c.getTexto(), c.getObra().getId(), c.getAutor().getId(),
                c.getAutor().getLogin(), c.getAutor().getFotoPerfil(), c.getDataCriacao());
    }
}
