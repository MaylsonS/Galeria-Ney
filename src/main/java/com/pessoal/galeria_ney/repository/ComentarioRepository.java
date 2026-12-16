package com.pessoal.galeria_ney.repository;

import com.pessoal.galeria_ney.domain.Comentario;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ComentarioRepository extends JpaRepository<Comentario, UUID> {
    Page<Comentario> findByObraId(UUID obraId, Pageable pageable);
}
