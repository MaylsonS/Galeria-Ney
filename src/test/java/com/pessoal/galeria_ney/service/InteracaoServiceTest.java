package com.pessoal.galeria_ney.service;

import com.pessoal.galeria_ney.domain.Obra;
import com.pessoal.galeria_ney.infra.exception.RecursoNaoEncontradoException;
import com.pessoal.galeria_ney.infra.exception.RegraDeNegocioException;
import com.pessoal.galeria_ney.repository.ObraRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InteracaoServiceTest {

    @Mock
    private ObraRepository obraRepository;

    @InjectMocks
    private InteracaoService interacaoService;

    @Test
    @DisplayName("CT01 - Deve impedir que o mesmo usuário curta a obra duas vezes")
    void naoDevePermitirCurtidaDuplicada() {
        UUID usuarioId = UUID.randomUUID();
        UUID obraId = UUID.randomUUID();

        Obra obra = Obra.builder().id(obraId).build();
        obra.getCurtidas().add(usuarioId); // Simulando que o usuário já curtiu

        when(obraRepository.findById(obraId)).thenReturn(Optional.of(obra));

        // A execução: tenta curtir de novo
        RegraDeNegocioException ex = assertThrows(RegraDeNegocioException.class, () -> {
            interacaoService.curtirObra(obraId, usuarioId);
        });

        assertEquals("Você já curtiu esta obra", ex.getMessage());
    }

    @Test
    @DisplayName("Deve registrar a curtida de um usuário que ainda não curtiu")
    void devePermitirPrimeiraCurtida() {
        UUID usuarioId = UUID.randomUUID();
        UUID obraId = UUID.randomUUID();
        Obra obra = Obra.builder().id(obraId).build();
        when(obraRepository.findById(obraId)).thenReturn(Optional.of(obra));

        interacaoService.curtirObra(obraId, usuarioId);

        assertTrue(obra.getCurtidas().contains(usuarioId));
        verify(obraRepository).save(obra);
    }

    @Test
    @DisplayName("Curtida duplicada não grava nada")
    void curtidaDuplicadaNaoGrava() {
        UUID usuarioId = UUID.randomUUID();
        UUID obraId = UUID.randomUUID();
        Obra obra = Obra.builder().id(obraId).build();
        obra.getCurtidas().add(usuarioId);
        when(obraRepository.findById(obraId)).thenReturn(Optional.of(obra));

        assertThrows(RegraDeNegocioException.class, () -> interacaoService.curtirObra(obraId, usuarioId));

        verify(obraRepository, never()).save(any());
        assertEquals(1, obra.getCurtidas().size());
    }

    @Test
    @DisplayName("Obra inexistente ou excluída não pode ser curtida")
    void obraInexistenteOuExcluida() {
        UUID obraId = UUID.randomUUID();
        UUID excluidaId = UUID.randomUUID();
        when(obraRepository.findById(obraId)).thenReturn(Optional.empty());
        when(obraRepository.findById(excluidaId)).thenReturn(Optional.of(Obra.builder().id(excluidaId).ativo(false).build()));

        assertThrows(RecursoNaoEncontradoException.class, () -> interacaoService.curtirObra(obraId, UUID.randomUUID()));
        assertThrows(RecursoNaoEncontradoException.class, () -> interacaoService.curtirObra(excluidaId, UUID.randomUUID()));
        verify(obraRepository, never()).save(any());
    }

    @Test
    @DisplayName("Descurtir remove a curtida do usuário e só dele")
    void deveDescurtir() {
        UUID usuarioId = UUID.randomUUID();
        UUID outroId = UUID.randomUUID();
        UUID obraId = UUID.randomUUID();
        Obra obra = Obra.builder().id(obraId).build();
        obra.getCurtidas().add(usuarioId);
        obra.getCurtidas().add(outroId);
        when(obraRepository.findById(obraId)).thenReturn(Optional.of(obra));

        interacaoService.descurtirObra(obraId, usuarioId);

        assertFalse(obra.getCurtidas().contains(usuarioId));
        assertTrue(obra.getCurtidas().contains(outroId));
        verify(obraRepository).save(obra);
    }

    @Test
    @DisplayName("Não é possível descurtir uma obra que não foi curtida")
    void naoDescurtaSemTerCurtido() {
        UUID obraId = UUID.randomUUID();
        when(obraRepository.findById(obraId)).thenReturn(Optional.of(Obra.builder().id(obraId).build()));

        assertThrows(RegraDeNegocioException.class, () -> interacaoService.descurtirObra(obraId, UUID.randomUUID()));
    }
}
