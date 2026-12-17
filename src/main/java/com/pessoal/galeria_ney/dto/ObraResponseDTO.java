package com.pessoal.galeria_ney.dto;

import com.pessoal.galeria_ney.domain.Obra;
import com.pessoal.galeria_ney.domain.TipoObra;
import com.pessoal.galeria_ney.infra.utils.EmbedUrlResolver;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ObraResponseDTO (
        UUID id,
        String titulo,
        String descricao,
        TipoObra tipo,
        String urlMidia,
        String urlEmbed,
        List<String> midias,
        LocalDate dataPostagem,
        UUID autorId,
        String autorLogin,
        int totalCurtidas,
        boolean curtidoPorMim
){
    public ObraResponseDTO(Obra obra) {
        this(obra, null);
    }

    /** usuarioId é o usuário logado (null para visitante anônimo). */
    public ObraResponseDTO(Obra obra, UUID usuarioId) {
        this(
                obra.getId(),
                obra.getTitulo(),
                obra.getDescricao(),
                obra.getTipo(),
                obra.getUrlMidia(),
                EmbedUrlResolver.getEmbedUrl(obra.getUrlMidia(), obra.getTipo()),
                obra.getMidias(),
                obra.getDataPostagem(),
                obra.getAutor() != null ? obra.getAutor().getId() : null,
                obra.getAutor() != null ? obra.getAutor().getLogin() : null,
                obra.getCurtidas().size(),
                usuarioId != null && obra.getCurtidas().contains(usuarioId)
        );
    }
}