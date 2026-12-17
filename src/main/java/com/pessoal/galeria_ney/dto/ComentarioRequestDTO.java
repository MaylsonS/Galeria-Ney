package com.pessoal.galeria_ney.dto;

import com.pessoal.galeria_ney.domain.Comentario;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ComentarioRequestDTO(
        @NotBlank(message = "O comentário não pode estar vazio")
        @Size(max = Comentario.TAMANHO_MAXIMO, message = "O comentário deve ter no máximo 500 caracteres")
        String texto
) {}
