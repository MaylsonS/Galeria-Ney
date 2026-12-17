package com.pessoal.galeria_ney.service;

import com.pessoal.galeria_ney.domain.Obra;
import com.pessoal.galeria_ney.infra.exception.RecursoNaoEncontradoException;
import com.pessoal.galeria_ney.infra.exception.RegraDeNegocioException;
import com.pessoal.galeria_ney.repository.ObraRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class InteracaoService {

    private final ObraRepository obraRepository;

    public InteracaoService(ObraRepository obraRepository) {
        this.obraRepository = obraRepository;
    }

    /** Cada usuário curte uma obra no máximo uma vez. */
    @Transactional
    public void curtirObra(UUID obraId, UUID usuarioId) {
        Obra obra = buscarObraAtiva(obraId);

        if (obra.getCurtidas().contains(usuarioId)) {
            throw new RegraDeNegocioException("curtida", "Você já curtiu esta obra");
        }

        obra.getCurtidas().add(usuarioId);
        obraRepository.save(obra);
    }

    @Transactional
    public void descurtirObra(UUID obraId, UUID usuarioId) {
        Obra obra = buscarObraAtiva(obraId);

        if (!obra.getCurtidas().remove(usuarioId)) {
            throw new RegraDeNegocioException("curtida", "Você ainda não curtiu esta obra");
        }

        obraRepository.save(obra);
    }

    private Obra buscarObraAtiva(UUID obraId) {
        return obraRepository.findById(obraId)
                .filter(Obra::isAtivo)
                .orElseThrow(() -> new RecursoNaoEncontradoException("id", "Obra não encontrada"));
    }
}
