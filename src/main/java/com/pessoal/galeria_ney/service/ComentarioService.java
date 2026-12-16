package com.pessoal.galeria_ney.service;

import com.pessoal.galeria_ney.domain.Comentario;
import com.pessoal.galeria_ney.domain.Obra;
import com.pessoal.galeria_ney.domain.UserRole;
import com.pessoal.galeria_ney.domain.Usuario;
import com.pessoal.galeria_ney.infra.exception.RecursoNaoEncontradoException;
import com.pessoal.galeria_ney.infra.exception.RegraDeNegocioException;
import com.pessoal.galeria_ney.repository.ComentarioRepository;
import com.pessoal.galeria_ney.repository.ObraRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ComentarioService {

    static final int TAMANHO_MAXIMO_PAGINA = 50;

    private final ComentarioRepository comentarioRepository;
    private final ObraRepository obraRepository;

    public ComentarioService(ComentarioRepository comentarioRepository, ObraRepository obraRepository) {
        this.comentarioRepository = comentarioRepository;
        this.obraRepository = obraRepository;
    }

    /** Sem limite de quantidade: o mesmo usuário pode comentar quantas vezes quiser na mesma obra. */
    @Transactional
    public Comentario comentar(UUID obraId, String texto, Usuario autor) {
        String limpo = texto == null ? "" : texto.trim();
        if (limpo.isEmpty()) {
            throw new RegraDeNegocioException("texto", "O comentário não pode estar vazio");
        }
        if (limpo.length() > Comentario.TAMANHO_MAXIMO) {
            throw new RegraDeNegocioException("texto", "O comentário deve ter no máximo " + Comentario.TAMANHO_MAXIMO + " caracteres");
        }

        Obra obra = buscarObraAtiva(obraId);
        return comentarioRepository.save(Comentario.builder().obra(obra).autor(autor).texto(limpo).build());
    }

    @Transactional(readOnly = true)
    public Page<Comentario> listar(UUID obraId, Pageable pageable) {
        buscarObraAtiva(obraId);
        // Ordenação e tamanho de página definidos aqui: o cliente não escolhe o campo de sort.
        Pageable segura = PageRequest.of(pageable.getPageNumber(),
                Math.min(pageable.getPageSize(), TAMANHO_MAXIMO_PAGINA), Sort.by("dataCriacao").descending());
        return comentarioRepository.findByObraId(obraId, segura);
    }

    /** Podem apagar: o autor do comentário, o dono da obra e o ADMIN. */
    @Transactional
    public void excluir(UUID obraId, UUID comentarioId, Usuario logado) {
        Comentario comentario = comentarioRepository.findById(comentarioId)
                .filter(c -> c.getObra().getId().equals(obraId))
                .orElseThrow(() -> new RecursoNaoEncontradoException("id", "Comentário não encontrado"));

        boolean admin = logado.getRole() == UserRole.ADMIN;
        boolean autorDoComentario = comentario.getAutor().getId().equals(logado.getId());
        boolean donoDaObra = comentario.getObra().getAutor() != null
                && comentario.getObra().getAutor().getId().equals(logado.getId());

        if (!admin && !autorDoComentario && !donoDaObra) {
            throw new AccessDeniedException("Você não pode excluir este comentário.");
        }
        comentarioRepository.delete(comentario);
    }

    private Obra buscarObraAtiva(UUID obraId) {
        return obraRepository.findById(obraId)
                .filter(Obra::isAtivo)
                .orElseThrow(() -> new RecursoNaoEncontradoException("id", "Obra não encontrada"));
    }
}
