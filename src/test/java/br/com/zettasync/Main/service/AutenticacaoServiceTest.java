package br.com.zettasync.Main.service;

import br.com.zettasync.Main.entity.ItemChecklistSemanal;
import br.com.zettasync.Main.repository.UsuarioRepository;
import br.com.zettasync.Main.dto.LoginRequestDTO;
import br.com.zettasync.Main.dto.SessaoDTO;
import br.com.zettasync.Main.entity.SessaoOperador;
import br.com.zettasync.Main.entity.Usuario;
import br.com.zettasync.Main.exception.NaoAutorizadoException;
import br.com.zettasync.Main.repository.SessaoOperadorRepository;
import br.com.zettasync.Main.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AutenticacaoServiceTest {

    @Mock
    private SessaoOperadorRepository sessaoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    private AutenticacaoService service;

    // Criado à mão, porque o construtor recebe a senha e as horas como valores simples.
    @BeforeEach
    void setUp() {
        service = new AutenticacaoService(sessaoRepository, usuarioRepository, "segredo", 12);
    }

    // Cenário 1: senha correta cria sessão com token de 64 caracteres.
    @Test
    void login_comSenhaCorreta_criaSessao() {
        when(usuarioRepository.findByNomeIgnoreCase("Débora")).thenReturn(Optional.of(usuario(1L, "Débora")));
        when(sessaoRepository.save(any(SessaoOperador.class))).thenAnswer(inv -> inv.getArgument(0));

        SessaoDTO sessao = service.login(new LoginRequestDTO("Débora", "segredo"));

        assertEquals(64, sessao.token().length());
        assertEquals(1L, sessao.usuarioId());
        assertEquals("Débora", sessao.nome());
    }

    // Cenário 2: senha errada não cria sessão.
    @Test
    void login_comSenhaErrada_lancaNaoAutorizado() {
        assertThrows(NaoAutorizadoException.class,
                () -> service.login(new LoginRequestDTO("Débora", "errada")));
        verify(sessaoRepository, never()).save(any());
    }

    // Cenário 3: sessão expirada é recusada.
    @Test
    void validar_sessaoExpirada_lancaNaoAutorizado() {
        SessaoOperador expirada = new SessaoOperador();
        expirada.setToken("abc");
        expirada.setUsuario(usuario(1L, "Débora"));
        expirada.setCriadaEm(LocalDateTime.now().minusHours(13));
        expirada.setExpiraEm(LocalDateTime.now().minusHours(1));
        when(sessaoRepository.findByToken("abc")).thenReturn(Optional.of(expirada));

        assertThrows(NaoAutorizadoException.class, () -> service.validar("Bearer abc"));
    }

    private Usuario usuario(Long id, String nome) {
        Usuario u = new Usuario(nome);
        u.setId(id);
        return u;
    }
}