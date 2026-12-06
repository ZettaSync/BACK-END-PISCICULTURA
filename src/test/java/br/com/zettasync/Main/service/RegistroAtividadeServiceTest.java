package br.com.zettasync.Main.service;

import br.com.zettasync.Main.dto.AcaoRegistroDTO;
import br.com.zettasync.Main.dto.RegistroDiaDTO;
import br.com.zettasync.Main.entity.LogRegistroAtividade;
import br.com.zettasync.Main.entity.RegistroAtividade;
import br.com.zettasync.Main.entity.Usuario;
import br.com.zettasync.Main.enums.AcaoLog;
import br.com.zettasync.Main.enums.DiaSemana;
import br.com.zettasync.Main.enums.TipoAtividade;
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

@ExtendWith(MockitoExtension.class)
class RegistroAtividadeServiceTest {

    @Mock
    private RegistroAtividadeRepository registroRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private LogRegistroAtividadeRepository logRepository;

    @InjectMocks
    private RegistroAtividadeService service;

    @Test
    void marcarLimpeza_atualizaRegistroEGravaLog() {
        RegistroAtividade registro = novoRegistro();
        Usuario usuario = novoUsuario();
        prepararBusca(registro, usuario);

        RegistroDiaDTO resposta = service.marcar(
                10L, dto(TipoAtividade.LIMPEZA));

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

        RegistroDiaDTO resposta = service.marcar(
                10L, dto(TipoAtividade.TPA));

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

        RegistroDiaDTO resposta = service.desfazer(
                10L, dto(TipoAtividade.LIMPEZA));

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

        RegistroDiaDTO resposta = service.desfazer(
                10L, dto(TipoAtividade.TPA));

        assertFalse(registro.isTpaFeita());
        assertNull(registro.getTpaPor());
        assertNull(registro.getTpaHora());
        assertFalse(resposta.isTpaFeita());

        LogRegistroAtividade log = logSalvo();
        assertEquals(TipoAtividade.TPA, log.getTipo());
        assertEquals(AcaoLog.DESMARCOU, log.getAcao());
        assertSame(usuario, log.getUsuario());
    }

    @Test
    void marcar_lancaErroQuandoRegistroNaoExiste() {
        when(registroRepository.findById(10L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class,
                () -> service.marcar(10L, dto(TipoAtividade.LIMPEZA)));

        verifyNoInteractions(usuarioRepository, logRepository);
    }

    @Test
    void marcar_lancaErroQuandoUsuarioNaoExiste() {
        when(registroRepository.findById(10L))
                .thenReturn(Optional.of(novoRegistro()));
        when(usuarioRepository.findById(7L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class,
                () -> service.marcar(10L, dto(TipoAtividade.LIMPEZA)));

        verify(registroRepository, never()).save(any());
        verifyNoInteractions(logRepository);
    }

    @Test
    void marcar_lancaErroQuandoTipoEstaAusente() {
        AcaoRegistroDTO dto = dto(TipoAtividade.LIMPEZA);
        dto.setTipo(null);
        when(registroRepository.findById(10L))
                .thenReturn(Optional.of(novoRegistro()));

        assertThrows(RequisicaoInvalidaException.class,
                () -> service.marcar(10L, dto));

        verifyNoInteractions(usuarioRepository, logRepository);
    }

    @Test
    void marcar_lancaErroQuandoAtividadeJaEstaMarcada() {
        RegistroAtividade registro = novoRegistro();
        registro.setLimpezaFeita(true);
        prepararBusca(registro, novoUsuario());

        assertThrows(RequisicaoInvalidaException.class,
                () -> service.marcar(10L, dto(TipoAtividade.LIMPEZA)));

        verify(registroRepository, never()).save(any());
        verifyNoInteractions(logRepository);
    }

    @Test
    void desfazer_lancaErroQuandoAtividadeNaoEstaMarcada() {
        RegistroAtividade registro = novoRegistro();
        prepararBusca(registro, novoUsuario());

        assertThrows(RequisicaoInvalidaException.class,
                () -> service.desfazer(10L, dto(TipoAtividade.TPA)));

        verify(registroRepository, never()).save(any());
        verifyNoInteractions(logRepository);
    }

    private void prepararBusca(RegistroAtividade registro, Usuario usuario) {
        when(registroRepository.findById(10L)).thenReturn(Optional.of(registro));
        when(usuarioRepository.findById(7L)).thenReturn(Optional.of(usuario));
    }

    private RegistroAtividade novoRegistro() {
        RegistroAtividade registro = new RegistroAtividade(DiaSemana.SEG);
        registro.setId(10L);
        return registro;
    }

    private Usuario novoUsuario() {
        Usuario usuario = new Usuario("Débora");
        usuario.setId(7L);
        usuario.setAtivo(true);
        return usuario;
    }

    private AcaoRegistroDTO dto(TipoAtividade tipo) {
        AcaoRegistroDTO dto = new AcaoRegistroDTO();
        dto.setTipo(tipo);
        dto.setUsuarioId(7L);
        return dto;
    }

    private LogRegistroAtividade logSalvo() {
        ArgumentCaptor<LogRegistroAtividade> captor =
                ArgumentCaptor.forClass(LogRegistroAtividade.class);
        verify(logRepository).save(captor.capture());
        return captor.getValue();
    }
}
