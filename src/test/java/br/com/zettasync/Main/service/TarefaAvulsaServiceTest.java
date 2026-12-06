package br.com.zettasync.Main.service;

import br.com.zettasync.Main.dto.TarefaAvulsaDTO;
import br.com.zettasync.Main.entity.TarefaAvulsa;
import br.com.zettasync.Main.entity.Usuario;
import br.com.zettasync.Main.exception.RecursoNaoEncontradoException;
import br.com.zettasync.Main.exception.RequisicaoInvalidaException;
import br.com.zettasync.Main.repository.TarefaAvulsaRepository;
import br.com.zettasync.Main.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TarefaAvulsaServiceTest {

    @Mock
    private TarefaAvulsaRepository tarefaRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private TarefaAvulsaService service;

    // Cenário 1: criar tarefa com dados válidos.
    @Test
    void criaTarefa_comOperadorExistente() {
        Usuario debora = usuario(1L, "Débora");
        when(usuarioRepository.findByNomeIgnoreCase("Débora")).thenReturn(Optional.of(debora));
        when(tarefaRepository.save(any(TarefaAvulsa.class))).thenAnswer(inv -> {
            TarefaAvulsa t = inv.getArgument(0);
            t.setId(7L);
            return t;
        });

        TarefaAvulsaDTO entrada = new TarefaAvulsaDTO();
        entrada.setTitulo("  Trocar filtro  ");
        entrada.setCriadoPor("Débora");
        entrada.setDataPrevista(LocalDate.of(2026, 12, 4));

        TarefaAvulsaDTO saida = service.criar(entrada);

        assertEquals(7L, saida.getId());
        assertEquals("Trocar filtro", saida.getTitulo());
        assertEquals("Débora", saida.getCriadoPor());
        assertFalse(saida.isConcluida());
        assertNull(saida.getResponsavel());
    }

    // Cenário 2: operador inexistente não cria tarefa.
    @Test
    void criar_rejeitaOperadorInexistente() {
        when(usuarioRepository.findByNomeIgnoreCase("Fantasma")).thenReturn(Optional.empty());

        TarefaAvulsaDTO entrada = new TarefaAvulsaDTO();
        entrada.setTitulo("Qualquer coisa");
        entrada.setCriadoPor("Fantasma");

        assertThrows(RecursoNaoEncontradoException.class, () -> service.criar(entrada));
        verify(tarefaRepository, never()).save(any());
    }

    // Cenário 3: concluir grava quem concluiu e quando.
    @Test
    void concluir_gravaOperadorEHorario() {
        TarefaAvulsa tarefa = new TarefaAvulsa();
        tarefa.setId(7L);
        tarefa.setTitulo("Trocar filtro");
        tarefa.setDataPrevista(LocalDate.of(2026, 12, 4));
        tarefa.setCriadoPor(usuario(1L, "Débora"));

        when(tarefaRepository.findById(7L)).thenReturn(Optional.of(tarefa));
        when(usuarioRepository.findByNomeIgnoreCase("Bolsista"))
                .thenReturn(Optional.of(usuario(2L, "Bolsista")));
        when(tarefaRepository.save(any(TarefaAvulsa.class))).thenAnswer(inv -> inv.getArgument(0));

        TarefaAvulsaDTO saida = service.concluir(7L, "Bolsista");

        assertTrue(saida.isConcluida());
        assertEquals("Bolsista", saida.getConcluidaPor());
        assertNotNull(saida.getHorarioConclusao());
    }

    // Cenário 4: não concluir duas vezes.
    @Test
    void concluir_rejeitaTarefaJaConcluida() {
        TarefaAvulsa tarefa = new TarefaAvulsa();
        tarefa.setId(7L);
        tarefa.setCriadoPor(usuario(1L, "Débora"));
        tarefa.setConcluida(true);

        when(tarefaRepository.findById(7L)).thenReturn(Optional.of(tarefa));

        assertThrows(RequisicaoInvalidaException.class, () -> service.concluir(7L, "Débora"));
        verify(tarefaRepository, never()).save(any());
    }

    private Usuario usuario(Long id, String nome) {
        Usuario u = new Usuario(nome);
        u.setId(id);
        return u;
    }
}