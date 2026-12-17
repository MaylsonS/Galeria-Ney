package com.pessoal.galeria_ney.service;

import com.pessoal.galeria_ney.domain.*;
import com.pessoal.galeria_ney.infra.exception.RecursoNaoEncontradoException;
import com.pessoal.galeria_ney.infra.exception.RegraDeNegocioException;
import com.pessoal.galeria_ney.repository.ComentarioRepository;
import com.pessoal.galeria_ney.repository.ObraRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ComentarioServiceTest {

    @Mock ComentarioRepository comentarioRepository;
    @Mock ObraRepository obraRepository;
    @InjectMocks ComentarioService service;

    private Usuario usuario(UserRole role) {
        Usuario u = new Usuario("u" + UUID.randomUUID() + "@x.com", "x", role);
        u.setId(UUID.randomUUID());
        return u;
    }

    private Obra obraDe(Usuario autor) {
        return Obra.builder().id(UUID.randomUUID()).autor(autor).build();
    }

    @Test
    @DisplayName("Mesmo usuário pode comentar várias vezes na mesma obra")
    void variosComentariosDoMesmoUsuario() {
        Usuario autor = usuario(UserRole.USER);
        Obra obra = obraDe(usuario(UserRole.USER));
        when(obraRepository.findById(obra.getId())).thenReturn(Optional.of(obra));
        when(comentarioRepository.save(any(Comentario.class))).thenAnswer(i -> i.getArgument(0));

        service.comentar(obra.getId(), "primeiro", autor);
        service.comentar(obra.getId(), "segundo", autor);

        verify(comentarioRepository, times(2)).save(any(Comentario.class));
    }

    @Test
    @DisplayName("Remove espaços das bordas do texto")
    void limpaTexto() {
        Obra obra = obraDe(usuario(UserRole.USER));
        when(obraRepository.findById(obra.getId())).thenReturn(Optional.of(obra));
        when(comentarioRepository.save(any(Comentario.class))).thenAnswer(i -> i.getArgument(0));

        Comentario c = service.comentar(obra.getId(), "  oi  ", usuario(UserRole.USER));

        assertEquals("oi", c.getTexto());
    }

    @ParameterizedTest
    @CsvSource(value = {"NULL", "''", "'   '"}, nullValues = "NULL")
    @DisplayName("Rejeita comentário vazio, branco ou nulo")
    void rejeitaVazio(String texto) {
        assertThrows(RegraDeNegocioException.class, () -> service.comentar(UUID.randomUUID(), texto, usuario(UserRole.USER)));
        verify(comentarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Limite de 500 caracteres: 500 passa, 501 falha")
    void limiteDeCaracteres() {
        Obra obra = obraDe(usuario(UserRole.USER));
        when(obraRepository.findById(obra.getId())).thenReturn(Optional.of(obra));
        when(comentarioRepository.save(any(Comentario.class))).thenAnswer(i -> i.getArgument(0));

        assertDoesNotThrow(() -> service.comentar(obra.getId(), "a".repeat(500), usuario(UserRole.USER)));
        assertThrows(RegraDeNegocioException.class, () -> service.comentar(obra.getId(), "a".repeat(501), usuario(UserRole.USER)));
    }

    @Test
    @DisplayName("Não comenta em obra inexistente ou excluída")
    void obraInexistenteOuExcluida() {
        UUID inexistente = UUID.randomUUID();
        Obra excluida = obraDe(usuario(UserRole.USER));
        excluida.setAtivo(false);
        when(obraRepository.findById(inexistente)).thenReturn(Optional.empty());
        when(obraRepository.findById(excluida.getId())).thenReturn(Optional.of(excluida));

        assertThrows(RecursoNaoEncontradoException.class, () -> service.comentar(inexistente, "oi", usuario(UserRole.USER)));
        assertThrows(RecursoNaoEncontradoException.class, () -> service.comentar(excluida.getId(), "oi", usuario(UserRole.USER)));
    }

    @Test
    @DisplayName("Listagem limita o tamanho da página")
    void limitaTamanhoDaPagina() {
        Obra obra = obraDe(usuario(UserRole.USER));
        when(obraRepository.findById(obra.getId())).thenReturn(Optional.of(obra));
        when(comentarioRepository.findByObraId(eq(obra.getId()), any())).thenReturn(new PageImpl<>(List.of()));

        service.listar(obra.getId(), PageRequest.of(0, 100000));

        verify(comentarioRepository).findByObraId(eq(obra.getId()),
                argThat(p -> p.getPageSize() == ComentarioService.TAMANHO_MAXIMO_PAGINA));
    }

    // quem é: A = autor do comentário, D = dono da obra, M = ADMIN, O = outro usuário
    @ParameterizedTest
    @CsvSource({"A,false", "D,false", "M,false", "O,true"})
    @DisplayName("Exclusão: autor, dono da obra e ADMIN podem; outro usuário não")
    void permissaoDeExclusao(String quem, boolean esperaNegado) {
        Usuario autorComentario = usuario(UserRole.USER);
        Usuario donoObra = usuario(UserRole.USER);
        Usuario admin = usuario(UserRole.ADMIN);
        Usuario outro = usuario(UserRole.USER);
        Obra obra = obraDe(donoObra);
        Comentario comentario = Comentario.builder().id(UUID.randomUUID()).obra(obra).autor(autorComentario).texto("x").build();
        when(comentarioRepository.findById(comentario.getId())).thenReturn(Optional.of(comentario));

        Usuario logado = switch (quem) {
            case "A" -> autorComentario;
            case "D" -> donoObra;
            case "M" -> admin;
            default -> outro;
        };

        if (esperaNegado) {
            assertThrows(AccessDeniedException.class, () -> service.excluir(obra.getId(), comentario.getId(), logado));
            verify(comentarioRepository, never()).delete(any());
        } else {
            service.excluir(obra.getId(), comentario.getId(), logado);
            verify(comentarioRepository).delete(comentario);
        }
    }

    @Test
    @DisplayName("Comentário de outra obra não pode ser apagado pela URL errada")
    void comentarioDeOutraObra() {
        Obra obra = obraDe(usuario(UserRole.USER));
        Comentario comentario = Comentario.builder().id(UUID.randomUUID()).obra(obra).autor(usuario(UserRole.USER)).texto("x").build();
        when(comentarioRepository.findById(comentario.getId())).thenReturn(Optional.of(comentario));

        assertThrows(RecursoNaoEncontradoException.class,
                () -> service.excluir(UUID.randomUUID(), comentario.getId(), usuario(UserRole.ADMIN)));
    }
}
