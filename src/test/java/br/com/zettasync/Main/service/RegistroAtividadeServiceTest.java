package br.com.zettasync.Main.service;

import br.com.zettasync.Main.dto.AcaoRegistroDTO;
import br.com.zettasync.Main.dto.RegistroDiaDTO;
import br.com.zettasync.Main.entity.LogRegistroAtividade;
import br.com.zettasync.Main.entity.RegistroAtividade;
import br.com.zettasync.Main.entity.Usuario;
import br.com.zettasync.Main.enums.AcaoLog;
import br.com.zettasync.Main.enums.DiaSemana;
import br.com.zettasync.Main.enums.TipoAtividade;
import br.com.zettasync.Main.exception.NaoAutorizadoException;
import br.com.zettasync.Main.exception.RecursoNaoEncontradoException;
import br.com.zettasync.Main.exception.RequisicaoInvalidaException;
import br.com.zettasync.Main.repository.LogRegistroAtividadeRepository;
import br.com.zettasync.Main.repository.RegistroAtividadeRepository;
import br.com.zettasync.Main.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Testes do RegistroAtividadeService (marcar/desfazer L e TPA).
 *
 * Teste unitário = verifica UM comportamento isolado, sem banco de verdade.
 * Os repositories são "mocks" (dublês falsos do Mockito): ensinamos o que
 * devem responder com when(...).thenReturn(...).
 *
 * @ExtendWith(MockitoExtension.class) liga o Mockito em modo "estrito": se um
 * when(...) for escrito e nunca usado, o teste falha (evita configuração inútil).
 *
 * BE-14: o operador agora chega como parâmetro (operadorId, vindo da sessão),
 * e não mais dentro do corpo (AcaoRegistroDTO só tem o "tipo").
 */
@ExtendWith(MockitoExtension.class)
class RegistroAtividadeServiceTest {

    // Id do operador logado usado na maioria dos cenários (a Débora).
    private static final Long OPERADOR_ID = 7L;

    // @Mock = cria um repository FALSO (não acessa o banco).
    @Mock
    private RegistroAtividadeRepository registroRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private LogRegistroAtividadeRepository logRepository;

    // @InjectMocks = cria o service de verdade e entrega a ele os mocks acima.
    @InjectMocks
    private RegistroAtividadeService service;

    @Test
    void marcarLimpeza_atualizaRegistroEGravaLog() {
        RegistroAtividade registro = novoRegistro();
        Usuario usuario = novoUsuario();
        prepararBusca(registro, usuario);

        RegistroDiaDTO resposta = service.marcar(10L, OPERADOR_ID, dto(TipoAtividade.LIMPEZA));

        assertTrue(registro.isLimpezaFeita());
        assertSame(usuario, registro.getLimpezaPor());
        assertNotNull(registro.getLimpezaHora());
        assertTrue(resposta.isLimpezaFeita());
        assertEquals("Débora", resposta.getLimpezaPor());

        LogRegistroAtividade log = logSalvo();
        assertSame(registro, log.getRegistro());
        assertEquals(TipoAtividade.LIMPEZA, log.getTipo());
        assertEquals(AcaoLog.MARCOU, log.getAcao());
        assertSame(usuario, log.getUsuario());
        verify(registroRepository).save(registro);
    }

    @Test
    void marcarTpa_atualizaRegistroEGravaLog() {
        RegistroAtividade registro = novoRegistro();
        Usuario usuario = novoUsuario();
        prepararBusca(registro, usuario);

        RegistroDiaDTO resposta = service.marcar(10L, OPERADOR_ID, dto(TipoAtividade.TPA));

        assertTrue(registro.isTpaFeita());
        assertSame(usuario, registro.getTpaPor());
        assertNotNull(registro.getTpaHora());
        assertTrue(resposta.isTpaFeita());

        LogRegistroAtividade log = logSalvo();
        assertEquals(TipoAtividade.TPA, log.getTipo());
        assertEquals(AcaoLog.MARCOU, log.getAcao());
        assertSame(usuario, log.getUsuario());
    }

    @Test
    void desfazerLimpeza_limpaEstadoEGravaNovoLog() {
        RegistroAtividade registro = novoRegistro();
        Usuario usuario = novoUsuario();
        registro.marcar(TipoAtividade.LIMPEZA, usuario);
        prepararBusca(registro, usuario);

        RegistroDiaDTO resposta = service.desfazer(10L, OPERADOR_ID, dto(TipoAtividade.LIMPEZA));

        assertFalse(registro.isLimpezaFeita());
        assertNull(registro.getLimpezaPor());
        assertNull(registro.getLimpezaHora());
        assertFalse(resposta.isLimpezaFeita());

        LogRegistroAtividade log = logSalvo();
        assertEquals(TipoAtividade.LIMPEZA, log.getTipo());
        assertEquals(AcaoLog.DESMARCOU, log.getAcao());
        assertSame(usuario, log.getUsuario());
    }

    @Test
    void desfazerTpa_limpaEstadoEGravaNovoLog() {
        RegistroAtividade registro = novoRegistro();
        Usuario usuario = novoUsuario();
        registro.marcar(TipoAtividade.TPA, usuario);
        prepararBusca(registro, usuario);

        RegistroDiaDTO resposta = service.desfazer(10L, OPERADOR_ID, dto(TipoAtividade.TPA));

        assertFalse(registro.isTpaFeita());
        assertNull(registro.getTpaPor());
        assertNull(registro.getTpaHora());
        assertFalse(resposta.isTpaFeita());

        LogRegistroAtividade log = logSalvo();
        assertEquals(TipoAtividade.TPA, log.getTipo());
        assertEquals(AcaoLog.DESMARCOU, log.getAcao());
        assertSame(usuario, log.getUsuario());
    }

    // BE-14: quem DESFAZ é o operador da sessão, mesmo que a marcação original seja de outra pessoa.
    @Test
    void desfazer_logGuardaQuemDesfez_naoQuemMarcou() {
        Usuario debora = novoUsuario();            // id 7, marcou a TPA
        Usuario bolsista = new Usuario("Bolsista");
        bolsista.setId(8L);                        // id 8, é quem está logado e desfaz
        RegistroAtividade registro = novoRegistro();
        registro.marcar(TipoAtividade.TPA, debora);

        when(registroRepository.findById(10L)).thenReturn(Optional.of(registro));
        when(usuarioRepository.findById(8L)).thenReturn(Optional.of(bolsista));

        service.desfazer(10L, 8L, dto(TipoAtividade.TPA));

        LogRegistroAtividade log = logSalvo();
        assertEquals(AcaoLog.DESMARCOU, log.getAcao());
        assertSame(bolsista, log.getUsuario());
    }

    @Test
    void marcar_lancaErroQuandoRegistroNaoExiste() {
        when(registroRepository.findById(10L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class,
                () -> service.marcar(10L, OPERADOR_ID, dto(TipoAtividade.LIMPEZA)));

        verifyNoInteractions(usuarioRepository, logRepository);
    }

    // BE-14: operador da sessão inexistente é problema de sessão (401), não 404.
    @Test
    void marcar_lancaNaoAutorizadoQuandoOperadorDaSessaoNaoExiste() {
        when(registroRepository.findById(10L)).thenReturn(Optional.of(novoRegistro()));
        when(usuarioRepository.findById(OPERADOR_ID)).thenReturn(Optional.empty());

        assertThrows(NaoAutorizadoException.class,
                () -> service.marcar(10L, OPERADOR_ID, dto(TipoAtividade.LIMPEZA)));

        verify(registroRepository, never()).save(any());
        verifyNoInteractions(logRepository);
    }

    // BE-14: operador desativado depois do login não pode mais registrar ações.
    @Test
    void marcar_lancaNaoAutorizadoQuandoOperadorEstaInativo() {
        Usuario inativo = novoUsuario();
        inativo.setAtivo(false);
        prepararBusca(novoRegistro(), inativo);

        assertThrows(NaoAutorizadoException.class,
                () -> service.marcar(10L, OPERADOR_ID, dto(TipoAtividade.LIMPEZA)));

        verify(registroRepository, never()).save(any());
        verifyNoInteractions(logRepository);
    }

    // BE-14: sem id de operador (rota fora do interceptor) nada é gravado.
    @Test
    void marcar_lancaNaoAutorizadoQuandoSessaoSemOperador() {
        when(registroRepository.findById(10L)).thenReturn(Optional.of(novoRegistro()));

        assertThrows(NaoAutorizadoException.class,
                () -> service.marcar(10L, null, dto(TipoAtividade.LIMPEZA)));

        verifyNoInteractions(usuarioRepository, logRepository);
        verify(registroRepository, never()).save(any());
    }

    @Test
    void marcar_lancaErroQuandoTipoEstaAusente() {
        AcaoRegistroDTO dto = dto(TipoAtividade.LIMPEZA);
        dto.setTipo(null);
        when(registroRepository.findById(10L))
                .thenReturn(Optional.of(novoRegistro()));

        assertThrows(RequisicaoInvalidaException.class,
                () -> service.marcar(10L, OPERADOR_ID, dto));

        verifyNoInteractions(usuarioRepository, logRepository);
    }

    @Test
    void marcar_lancaErroQuandoAtividadeJaEstaMarcada() {
        RegistroAtividade registro = novoRegistro();
        registro.setLimpezaFeita(true);
        prepararBusca(registro, novoUsuario());

        assertThrows(RequisicaoInvalidaException.class,
                () -> service.marcar(10L, OPERADOR_ID, dto(TipoAtividade.LIMPEZA)));

        verify(registroRepository, never()).save(any());
        verifyNoInteractions(logRepository);
    }

    @Test
    void desfazer_lancaErroQuandoAtividadeNaoEstaMarcada() {
        RegistroAtividade registro = novoRegistro();
        prepararBusca(registro, novoUsuario());

        assertThrows(RequisicaoInvalidaException.class,
                () -> service.desfazer(10L, OPERADOR_ID, dto(TipoAtividade.TPA)));

        verify(registroRepository, never()).save(any());
        verifyNoInteractions(logRepository);
    }

    // ---------------- auxiliares ----------------

    // Ensina os mocks a devolver o registro 10 e o operador da sessão (id 7).
    private void prepararBusca(RegistroAtividade registro, Usuario usuario) {
        when(registroRepository.findById(10L)).thenReturn(Optional.of(registro));
        when(usuarioRepository.findById(OPERADOR_ID)).thenReturn(Optional.of(usuario));
    }

    private RegistroAtividade novoRegistro() {
        RegistroAtividade registro = new RegistroAtividade(DiaSemana.SEG);
        registro.setId(10L);
        return registro;
    }

    private Usuario novoUsuario() {
        Usuario usuario = new Usuario("Débora");
        usuario.setId(OPERADOR_ID);
        usuario.setAtivo(true);
        return usuario;
    }

    // BE-14: o corpo só tem o tipo. O operador vem da sessão.
    private AcaoRegistroDTO dto(TipoAtividade tipo) {
        AcaoRegistroDTO dto = new AcaoRegistroDTO();
        dto.setTipo(tipo);
        return dto;
    }

    // ArgumentCaptor = "captura" o objeto que o service mandou salvar, para podermos inspecioná-lo.
    private LogRegistroAtividade logSalvo() {
        ArgumentCaptor<LogRegistroAtividade> captor =
                ArgumentCaptor.forClass(LogRegistroAtividade.class);
        verify(logRepository).save(captor.capture());
        return captor.getValue();
    }
}
