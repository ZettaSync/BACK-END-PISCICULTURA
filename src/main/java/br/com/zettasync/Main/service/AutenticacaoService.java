package br.com.zettasync.Main.service;

import br.com.zettasync.Main.dto.LoginRequestDTO;
import br.com.zettasync.Main.dto.SessaoDTO;
import br.com.zettasync.Main.entity.SessaoOperador;
import br.com.zettasync.Main.entity.Usuario;
import br.com.zettasync.Main.exception.NaoAutorizadoException;
import br.com.zettasync.Main.exception.RequisicaoInvalidaException;
import br.com.zettasync.Main.repository.SessaoOperadorRepository;
import br.com.zettasync.Main.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;

// Login por nome + senha da equipe, sessões com token e validação das rotas (BE-13).
@Service
public class AutenticacaoService {

    private final SessaoOperadorRepository sessaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final String senhaEquipe;
    private final long horasSessao;

    public AutenticacaoService(SessaoOperadorRepository sessaoRepository,
                               UsuarioRepository usuarioRepository,
                               @Value("${app.equipe.senha}") String senhaEquipe,
                               @Value("${app.sessao.horas:12}") long horasSessao) {
        this.sessaoRepository = sessaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.senhaEquipe = senhaEquipe;
        this.horasSessao = horasSessao;
    }

    // Valida nome e senha da equipe e cria uma sessão para o operador.
    @Transactional
    public SessaoDTO login(LoginRequestDTO dto) {
        if (dto == null || dto.nome() == null || dto.nome().isBlank()) {
            throw new RequisicaoInvalidaException("O nome é obrigatório.");
        }
        if (!senhaValida(dto.senhaEquipe())) {
            throw new NaoAutorizadoException("Senha da equipe inválida.");
        }

        // filter: operador inativo não entra. orElseThrow: nome inexistente dá 401.
        Usuario usuario = usuarioRepository.findByNomeIgnoreCase(dto.nome().trim())
                .filter(Usuario::isAtivo)
                .orElseThrow(() -> new NaoAutorizadoException("Operador não encontrado ou inativo."));

        LocalDateTime agora = LocalDateTime.now();
        SessaoOperador sessao = new SessaoOperador();
        sessao.setToken(gerarToken());
        sessao.setUsuario(usuario);
        sessao.setCriadaEm(agora);
        sessao.setExpiraEm(agora.plusHours(horasSessao));

        return paraDTO(sessaoRepository.save(sessao));
    }

    // Consulta a sessão atual, para o front saber quem está logado.
    @Transactional
    public SessaoDTO sessaoAtual(String authorization) {
        return paraDTO(validar(authorization));
    }

    // Usado pelo interceptor em todas as rotas protegidas. Lança 401 se a sessão não for válida.
    // Não apaga sessões expiradas: a exceção faria o rollback desfazer a exclusão.
    @Transactional
    public SessaoOperador validar(String authorization) {
        String token = extrairToken(authorization);
        SessaoOperador sessao = sessaoRepository.findByToken(token)
                .orElseThrow(() -> new NaoAutorizadoException("Sessão inválida."));

        if (!sessao.getExpiraEm().isAfter(LocalDateTime.now())) {
            throw new NaoAutorizadoException("Sessão expirada. Faça login novamente.");
        }
        return sessao;
    }

    // BE-14: valida o token (igual ao método validar) e devolve SÓ o id do operador logado.
    // Quem usa: o SessaoInterceptor, que guarda esse id na requisição para o
    // Controller e o Service saberem quem está agindo.
    // Por que devolver o id (um número) e não o objeto Usuario? O Usuario da sessão é
    // LAZY (carregado só quando lido). Lendo o id aqui, DENTRO da transação, evitamos
    // depender de a conexão ainda estar aberta mais adiante. Exemplo no LAO: devolve 1
    // quando quem está logado é a Débora.
    @Transactional
    public Long validarEObterOperadorId(String authorization) {
        return validar(authorization).getUsuario().getId();
    }

    // Encerra a sessão. Se o token já não existir, não faz nada.
    @Transactional
    public void logout(String authorization) {
        String token = extrairToken(authorization);
        sessaoRepository.findByToken(token).ifPresent(sessaoRepository::delete);
    }

    // Lê "Bearer <token>" do header. Sem cabeçalho ou em formato errado, dá 401.
    private String extrairToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new NaoAutorizadoException("Sessão não informada.");
        }
        String token = authorization.substring(7).trim();
        if (token.isEmpty()) {
            throw new NaoAutorizadoException("Sessão não informada.");
        }
        return token;
    }

    // Comparação em tempo constante, para não vazar informação pelo tempo de resposta.
    private boolean senhaValida(String informada) {
        if (informada == null) {
            return false;
        }
        return MessageDigest.isEqual(
                senhaEquipe.getBytes(StandardCharsets.UTF_8),
                informada.getBytes(StandardCharsets.UTF_8));
    }

    // 32 bytes aleatórios viram 64 caracteres hexadecimais.
    private String gerarToken() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private SessaoDTO paraDTO(SessaoOperador sessao) {
        Usuario u = sessao.getUsuario();
        return new SessaoDTO(sessao.getToken(), u.getId(), u.getNome(), u.getCargo(), sessao.getExpiraEm());
    }
}