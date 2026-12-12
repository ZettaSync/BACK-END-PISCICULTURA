package br.com.zettasync.Main.service;

import br.com.zettasync.Main.dto.TarefaAvulsaDTO;
import br.com.zettasync.Main.entity.TarefaAvulsa;
import br.com.zettasync.Main.entity.Usuario;
import br.com.zettasync.Main.exception.NaoAutorizadoException;
import br.com.zettasync.Main.exception.RecursoNaoEncontradoException;
import br.com.zettasync.Main.exception.RequisicaoInvalidaException;
import br.com.zettasync.Main.repository.TarefaAvulsaRepository;
import br.com.zettasync.Main.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Testes do TarefaAvulsaService.
 *
 * Um teste unitário verifica UM comportamento isolado. Aqui NÃO usamos o banco
 * de verdade: os repositories são "mocks" (dublês falsos criados pelo Mockito)
 * e nós ensinamos a eles o que responder com when(...).thenReturn(...).
 *
 * @ExtendWith(MockitoExtension.class) liga o Mockito neste teste. Ele é
 * "estrito": se um when(...) for escrito e nunca usado, o teste falha. Isso
 * evita deixar configuração inútil no código.
 */
@ExtendWith(MockitoExtension.class)
class TarefaAvulsaServiceTest {

    // @Mock = cria um repository FALSO (não acessa o banco).
    @Mock
    private TarefaAvulsaRepository tarefaRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    // @InjectMocks = cria o service de verdade e entrega a ele os mocks acima.
    @InjectMocks
    private TarefaAvulsaService service;

    // Cenário 1: criar tarefa com dados válidos.
    // BE-14: o criador é o operador da SESSÃO (id 1 = Débora), mesmo que o JSON
    // traga outro nome em "criadoPor". O nome do JSON é ignorado.
    @Test
    void criaTarefa_usaOperadorDaSessao_ignoraCriadoPorDoJson() {
        Usuario debora = usuario(1L, "Débora");
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(debora));
        // thenAnswer: simula o banco, que devolve a tarefa já com o id gerado (7).
        when(tarefaRepository.save(any(TarefaAvulsa.class))).thenAnswer(inv -> {
            TarefaAvulsa t = inv.getArgument(0);
            t.setId(7L);
            return t;
        });

        TarefaAvulsaDTO entrada = new TarefaAvulsaDTO();
        entrada.setTitulo("  Trocar filtro  ");
        entrada.setCriadoPor("Outra Pessoa"); // tentativa de forjar autoria: deve ser ignorada
        entrada.setDataPrevista(LocalDate.of(2026, 12, 4));

        TarefaAvulsaDTO saida = service.criar(1L, entrada);

        assertEquals(7L, saida.getId());
        assertEquals("Trocar filtro", saida.getTitulo());
        assertEquals("Débora", saida.getCriadoPor());
        assertFalse(saida.isConcluida());
        assertNull(saida.getResponsavel());
        // BE-11: tarefa nova nasce ativa.
        assertTrue(saida.isAtivo());
    }

    // Cenário 2: sessão apontando para operador inexistente não cria tarefa (401).
    @Test
    void criar_rejeitaOperadorDaSessaoInexistente() {
        when(usuarioRepository.findById(99L)).thenReturn(Optional.empty());

        TarefaAvulsaDTO entrada = new TarefaAvulsaDTO();
        entrada.setTitulo("Qualquer coisa");

        assertThrows(NaoAutorizadoException.class, () -> service.criar(99L, entrada));
        // never() = garante que o save NUNCA foi chamado (nada foi gravado).
        verify(tarefaRepository, never()).save(any());
    }

    // BE-14: operador desativado depois do login não cria tarefa.
    @Test
    void criar_rejeitaOperadorInativo() {
        Usuario inativo = usuario(3L, "Ex-bolsista");
        inativo.setAtivo(false);
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(inativo));

        TarefaAvulsaDTO entrada = new TarefaAvulsaDTO();
        entrada.setTitulo("Qualquer coisa");

        assertThrows(NaoAutorizadoException.class, () -> service.criar(3L, entrada));
        verify(tarefaRepository, never()).save(any());
    }

    // BE-14: sem id de operador (rota fora do interceptor) nada é gravado.
    @Test
    void criar_rejeitaSessaoSemOperador() {
        TarefaAvulsaDTO entrada = new TarefaAvulsaDTO();
        entrada.setTitulo("Qualquer coisa");

        assertThrows(NaoAutorizadoException.class, () -> service.criar(null, entrada));
        verifyNoInteractions(usuarioRepository);
        verify(tarefaRepository, never()).save(any());
    }

    // Cenário 3: concluir grava quem concluiu (operador da sessão) e quando.
    // BE-14: quem criou (Débora) não muda; quem concluiu é o Bolsista (id 2).
    @Test
    void concluir_gravaOperadorDaSessaoEHorario_preservandoCriador() {
        TarefaAvulsa tarefa = new TarefaAvulsa();
        tarefa.setId(7L);
        tarefa.setTitulo("Trocar filtro");
        tarefa.setDataPrevista(LocalDate.of(2026, 12, 4));
        tarefa.setCriadoPor(usuario(1L, "Débora"));

        when(tarefaRepository.findById(7L)).thenReturn(Optional.of(tarefa));
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(usuario(2L, "Bolsista")));
        when(tarefaRepository.save(any(TarefaAvulsa.class))).thenAnswer(inv -> inv.getArgument(0));

        TarefaAvulsaDTO saida = service.concluir(7L, 2L);

        assertTrue(saida.isConcluida());
        assertEquals("Bolsista", saida.getConcluidaPor());
        assertNotNull(saida.getHorarioConclusao());
        // A autoria da criação continua intacta.
        assertEquals("Débora", saida.getCriadoPor());
    }

    // BE-14: operador da sessão inativo não conclui; a tarefa continua pendente.
    @Test
    void concluir_rejeitaOperadorInativo() {
        TarefaAvulsa tarefa = tarefaBase();
        Usuario inativo = usuario(3L, "Ex-bolsista");
        inativo.setAtivo(false);
        when(tarefaRepository.findById(7L)).thenReturn(Optional.of(tarefa));
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(inativo));

        assertThrows(NaoAutorizadoException.class, () -> service.concluir(7L, 3L));
        verify(tarefaRepository, never()).save(any());
        assertFalse(tarefa.isConcluida());
    }

    // Cenário 4: não concluir duas vezes.
    @Test
    void concluir_rejeitaTarefaJaConcluida() {
        TarefaAvulsa tarefa = new TarefaAvulsa();
        tarefa.setId(7L);
        tarefa.setCriadoPor(usuario(1L, "Débora"));
        tarefa.setConcluida(true);

        when(tarefaRepository.findById(7L)).thenReturn(Optional.of(tarefa));

        assertThrows(RequisicaoInvalidaException.class, () -> service.concluir(7L, 1L));
        verify(tarefaRepository, never()).save(any());
    }

    // ---------------- BE-11: novos cenários ----------------

    // Cenário 5: editar altera título, descrição, data e responsável,
    // mas mantém quem criou a tarefa.
    @Test
    void atualizar_alteraDadosEditaveis() {
        TarefaAvulsa tarefa = tarefaBase();
        when(tarefaRepository.findById(7L)).thenReturn(Optional.of(tarefa));
        when(usuarioRepository.findByNomeIgnoreCase("Bolsista"))
                .thenReturn(Optional.of(usuario(2L, "Bolsista")));
        when(tarefaRepository.save(any(TarefaAvulsa.class))).thenAnswer(inv -> inv.getArgument(0));

        TarefaAvulsaDTO entrada = new TarefaAvulsaDTO();
        entrada.setTitulo("  Trocar filtro do Oscar  ");
        entrada.setDescricao("Filtro externo");
        entrada.setDataPrevista(LocalDate.of(2026, 12, 9));
        entrada.setResponsavel("Bolsista");

        TarefaAvulsaDTO saida = service.atualizar(7L, entrada);

        assertEquals("Trocar filtro do Oscar", saida.getTitulo());
        assertEquals("Filtro externo", saida.getDescricao());
        assertEquals(LocalDate.of(2026, 12, 9), saida.getDataPrevista());
        assertEquals("Bolsista", saida.getResponsavel());
        // Quem criou não muda na edição.
        assertEquals("Débora", saida.getCriadoPor());
    }

    // Cenário 6: sem data mantém a data atual; sem responsável remove o responsável (PUT substitui).
    @Test
    void atualizar_semDataMantemData_semResponsavelRemoveResponsavel() {
        TarefaAvulsa tarefa = tarefaBase();
        tarefa.setResponsavel(usuario(2L, "Bolsista"));
        when(tarefaRepository.findById(7L)).thenReturn(Optional.of(tarefa));
        when(tarefaRepository.save(any(TarefaAvulsa.class))).thenAnswer(inv -> inv.getArgument(0));

        TarefaAvulsaDTO entrada = new TarefaAvulsaDTO();
        entrada.setTitulo("Trocar filtro");

        TarefaAvulsaDTO saida = service.atualizar(7L, entrada);

        assertEquals(LocalDate.of(2026, 12, 4), saida.getDataPrevista());
        assertNull(saida.getResponsavel());
    }

    // Cenário 7: tarefa concluída não pode ser editada.
    @Test
    void atualizar_rejeitaTarefaConcluida() {
        TarefaAvulsa tarefa = tarefaBase();
        tarefa.setConcluida(true);
        when(tarefaRepository.findById(7L)).thenReturn(Optional.of(tarefa));

        TarefaAvulsaDTO entrada = new TarefaAvulsaDTO();
        entrada.setTitulo("Novo título");

        assertThrows(RequisicaoInvalidaException.class, () -> service.atualizar(7L, entrada));
        verify(tarefaRepository, never()).save(any());
    }

    // Cenário 8: tarefa desativada não pode ser editada.
    @Test
    void atualizar_rejeitaTarefaDesativada() {
        TarefaAvulsa tarefa = tarefaBase();
        tarefa.setAtivo(false);
        when(tarefaRepository.findById(7L)).thenReturn(Optional.of(tarefa));

        TarefaAvulsaDTO entrada = new TarefaAvulsaDTO();
        entrada.setTitulo("Novo título");

        assertThrows(RequisicaoInvalidaException.class, () -> service.atualizar(7L, entrada));
        verify(tarefaRepository, never()).save(any());
    }

    // Cenário 9: título vazio é recusado e a tarefa original não é alterada.
    @Test
    void atualizar_rejeitaTituloVazio() {
        TarefaAvulsa tarefa = tarefaBase();
        when(tarefaRepository.findById(7L)).thenReturn(Optional.of(tarefa));

        TarefaAvulsaDTO entrada = new TarefaAvulsaDTO();
        entrada.setTitulo("   ");

        assertThrows(RequisicaoInvalidaException.class, () -> service.atualizar(7L, entrada));
        verify(tarefaRepository, never()).save(any());
        assertEquals("Trocar filtro", tarefa.getTitulo());
    }

    // Cenário 10: editar tarefa que não existe devolve 404.
    @Test
    void atualizar_rejeitaTarefaInexistente() {
        when(tarefaRepository.findById(99L)).thenReturn(Optional.empty());

        TarefaAvulsaDTO entrada = new TarefaAvulsaDTO();
        entrada.setTitulo("Qualquer coisa");

        assertThrows(RecursoNaoEncontradoException.class, () -> service.atualizar(99L, entrada));
    }

    // Cenário 11: "excluir" apenas desativa; a tarefa continua existindo no banco.
    @Test
    void alterarStatus_desativaSemApagar() {
        TarefaAvulsa tarefa = tarefaBase();
        when(tarefaRepository.findById(7L)).thenReturn(Optional.of(tarefa));
        when(tarefaRepository.save(any(TarefaAvulsa.class))).thenAnswer(inv -> inv.getArgument(0));

        TarefaAvulsaDTO saida = service.alterarStatus(7L, false);

        assertFalse(saida.isAtivo());
        // Garante que nunca houve exclusão de verdade.
        verify(tarefaRepository, never()).delete(any());
        verify(tarefaRepository, never()).deleteById(any());
    }

    // Cenário 12: dá para reativar uma tarefa desativada.
    @Test
    void alterarStatus_reativaTarefa() {
        TarefaAvulsa tarefa = tarefaBase();
        tarefa.setAtivo(false);
        when(tarefaRepository.findById(7L)).thenReturn(Optional.of(tarefa));
        when(tarefaRepository.save(any(TarefaAvulsa.class))).thenAnswer(inv -> inv.getArgument(0));

        TarefaAvulsaDTO saida = service.alterarStatus(7L, true);

        assertTrue(saida.isAtivo());
    }

    // Cenário 13: campo "ativo" ausente é erro 400 e nada é consultado ou gravado.
    @Test
    void alterarStatus_rejeitaAtivoNulo() {
        assertThrows(RequisicaoInvalidaException.class, () -> service.alterarStatus(7L, null));
        verifyNoInteractions(tarefaRepository);
    }

    // Cenário 14: tarefa desativada não pode ser concluída.
    @Test
    void concluir_rejeitaTarefaDesativada() {
        TarefaAvulsa tarefa = tarefaBase();
        tarefa.setAtivo(false);
        when(tarefaRepository.findById(7L)).thenReturn(Optional.of(tarefa));

        assertThrows(RequisicaoInvalidaException.class, () -> service.concluir(7L, 1L));
        verify(tarefaRepository, never()).save(any());
    }

    // Cenário 15: a lista do dia usa a consulta que só traz tarefas ativas.
    @Test
    void listarPorData_usaConsultaDeTarefasAtivas() {
        LocalDate dia = LocalDate.of(2026, 12, 4);
        when(tarefaRepository.findByDataPrevistaAndAtivoTrue(eq(dia), any(Sort.class)))
                .thenReturn(List.of(tarefaBase()));

        List<TarefaAvulsaDTO> lista = service.listarPorData(dia);

        assertEquals(1, lista.size());
        assertEquals("Trocar filtro", lista.get(0).getTitulo());
    }

    // Monta uma tarefa padrão (ativa e pendente) para os cenários acima.
    private TarefaAvulsa tarefaBase() {
        TarefaAvulsa tarefa = new TarefaAvulsa();
        tarefa.setId(7L);
        tarefa.setTitulo("Trocar filtro");
        tarefa.setDataPrevista(LocalDate.of(2026, 12, 4));
        tarefa.setCriadoPor(usuario(1L, "Débora"));
        return tarefa;
    }

    private Usuario usuario(Long id, String nome) {
        Usuario u = new Usuario(nome);
        u.setId(id);
        return u;
    }
}
