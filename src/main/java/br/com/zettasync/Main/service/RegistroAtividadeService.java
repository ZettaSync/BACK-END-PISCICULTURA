package br.com.zettasync.Main.service;

import br.com.zettasync.Main.dto.AcaoRegistroDTO;
import br.com.zettasync.Main.dto.RegistroDiaDTO;
import br.com.zettasync.Main.entity.LogRegistroAtividade;
import br.com.zettasync.Main.entity.RegistroAtividade;
import br.com.zettasync.Main.entity.Usuario;
import br.com.zettasync.Main.enums.AcaoLog;
import br.com.zettasync.Main.enums.TipoAtividade;
import br.com.zettasync.Main.exception.NaoAutorizadoException;
import br.com.zettasync.Main.exception.RecursoNaoEncontradoException;
import br.com.zettasync.Main.exception.RequisicaoInvalidaException;
import br.com.zettasync.Main.repository.LogRegistroAtividadeRepository;
import br.com.zettasync.Main.repository.RegistroAtividadeRepository;
import br.com.zettasync.Main.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Regras de marcar e desfazer Limpeza (L) e TPA (RF-03 e RF-04).
 *
 * BE-14: quem marcou ou desfez vem SEMPRE da sessão (o operador logado), nunca
 * do corpo do JSON. O horário também é gravado aqui no servidor, nunca enviado
 * pelo front. Assim o histórico do laboratório é confiável.
 *
 * @Service = marca esta classe como "camada de regras de negócio". O Spring
 * cria UMA instância dela sozinho (um "bean") e entrega ao Controller.
 * Fluxo: Angular -> Controller -> Service -> Repository -> Banco.
 */
@Service
public class RegistroAtividadeService {

    // Cada repository acessa uma das informações necessárias:
    // o registro diário, o usuário (operador) e o histórico de auditoria.
    private final RegistroAtividadeRepository registroRepository;
    private final UsuarioRepository usuarioRepository;
    private final LogRegistroAtividadeRepository logRepository;

    // Injeção de dependência: o Spring fornece as dependências automaticamente.
    public RegistroAtividadeService(RegistroAtividadeRepository registroRepository,
                                    UsuarioRepository usuarioRepository,
                                    LogRegistroAtividadeRepository logRepository) {
        this.registroRepository = registroRepository;
        this.usuarioRepository = usuarioRepository;
        this.logRepository = logRepository;
    }

    /**
     * Marca L ou TPA e registra quem marcou.
     *
     * @param registroId  id do registro (a "célula" da planilha), vem da URL
     * @param operadorId  id do operador LOGADO, vem da sessão (BE-13), não do JSON
     * @param dto         corpo do JSON, com apenas o "tipo" (LIMPEZA ou TPA)
     *
     * @Transactional = o estado do registro e o log são salvos juntos ou
     * desfeitos juntos (rollback). Exemplo: se o log falhar, a Limpeza do
     * aquário do Oscar NÃO fica marcada sem rastro de quem marcou.
     */
    @Transactional
    public RegistroDiaDTO marcar(Long registroId, Long operadorId, AcaoRegistroDTO dto) {
        // Ordem: registro (404 se não existir) -> corpo (400) -> operador da sessão (401).
        RegistroAtividade registro = buscarRegistro(registroId);
        validarCorpo(dto);
        Usuario operador = buscarOperadorDaSessao(operadorId);

        // Evita registrar uma nova marcação se a atividade já estiver feita.
        if (estaMarcada(registro, dto.getTipo())) {
            throw new RequisicaoInvalidaException(
                    "Essa atividade já está marcada neste registro.");
        }

        // BE-14: o operador gravado é o da sessão e o horário é o do servidor
        // (o método marcar da entidade usa LocalDateTime.now()).
        registro.marcar(dto.getTipo(), operador);
        registroRepository.save(registro);

        // O log permanece mesmo se a ação for desfeita depois.
        // Ele guarda o ID do operador (chave estrangeira) e a hora (@PrePersist da entidade).
        LogRegistroAtividade log = new LogRegistroAtividade(registro, dto.getTipo(), AcaoLog.MARCOU, operador);
        logRepository.save(log);

        // Devolve os dados no formato público da API (DTO), não a entidade JPA.
        return paraDTO(registro);
    }

    /**
     * Desfaz L ou TPA e registra no log QUEM desfez.
     * Atenção: quem desfaz pode ser outra pessoa, não quem marcou. Exemplo:
     * a Débora marcou a TPA por engano e o bolsista desfez. O log de DESMARCOU
     * guarda o bolsista, e o log de MARCOU anterior continua guardando a Débora.
     */
    @Transactional
    public RegistroDiaDTO desfazer(Long registroId, Long operadorId, AcaoRegistroDTO dto) {
        RegistroAtividade registro = buscarRegistro(registroId);
        validarCorpo(dto);
        Usuario operador = buscarOperadorDaSessao(operadorId);

        // Não há o que desfazer se a atividade não estiver marcada.
        if (!estaMarcada(registro, dto.getTipo())) {
            throw new RequisicaoInvalidaException(
                    "Essa atividade ainda não está marcada neste registro.");
        }

        // Limpa o estado atual (feito, quem, hora), mas NÃO apaga os logs anteriores.
        registro.desfazer(dto.getTipo());
        registroRepository.save(registro);

        // A ação de desfazer vira um NOVO evento de auditoria, com o operador da sessão.
        LogRegistroAtividade log = new LogRegistroAtividade(
                registro, dto.getTipo(), AcaoLog.DESMARCOU, operador);
        logRepository.save(log);

        return paraDTO(registro);
    }

    // Procura o registro diário pelo ID e transforma ausência em uma resposta 404.
    private RegistroAtividade buscarRegistro(Long id) {
        return registroRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Registro de atividade com id " + id + " não encontrado."));
    }

    // Confere o corpo da requisição: precisa existir e trazer o "tipo" (LIMPEZA ou TPA).
    // BE-14: não validamos mais "usuarioId", porque o operador vem da sessão.
    private void validarCorpo(AcaoRegistroDTO dto) {
        if (dto == null) {
            throw new RequisicaoInvalidaException(
                    "O corpo da requisição é obrigatório.");
        }
        if (dto.getTipo() == null) {
            throw new RequisicaoInvalidaException(
                    "O campo 'tipo' é obrigatório.");
        }
    }

    /**
     * BE-14: converte o id do operador da sessão no Usuario do banco.
     * Qualquer problema aqui é problema de SESSÃO, por isso devolve 401
     * (NaoAutorizadoException) e não 400/404:
     *  - id nulo: a rota não passou pelo interceptor (erro de configuração);
     *  - id inexistente: sessão apontando para um operador que não existe;
     *  - operador inativo: foi desativado depois de fazer login. Ele não pode
     *    mais registrar ações, mesmo com o token ainda dentro da validade.
     */
    private Usuario buscarOperadorDaSessao(Long operadorId) {
        if (operadorId == null) {
            throw new NaoAutorizadoException("Operador da sessão não identificado.");
        }
        Usuario operador = usuarioRepository.findById(operadorId)
                .orElseThrow(() -> new NaoAutorizadoException("Operador da sessão não encontrado."));
        if (!operador.isAtivo()) {
            throw new NaoAutorizadoException("Operador inativo não pode registrar atividades.");
        }
        return operador;
    }

    // Consulta o campo correspondente ao tipo escolhido (Limpeza ou TPA).
    private boolean estaMarcada(RegistroAtividade registro, TipoAtividade tipo) {
        if (tipo == TipoAtividade.LIMPEZA) {
            return registro.isLimpezaFeita();
        }
        return registro.isTpaFeita();
    }

    // Copia os dados da entidade RegistroAtividade para o RegistroDiaDTO (contrato JSON da Seção 4).
    // Mostra o NOME do operador (texto), não o objeto Usuario inteiro.
    private RegistroDiaDTO paraDTO(RegistroAtividade registro) {
        RegistroDiaDTO dto = new RegistroDiaDTO();
        dto.setId(registro.getId());
        dto.setDiaSemana(registro.getDiaSemana());

        dto.setLimpezaFeita(registro.isLimpezaFeita());
        dto.setLimpezaPor(registro.getLimpezaPor() != null
                ? registro.getLimpezaPor().getNome()
                : null);
        dto.setLimpezaHora(registro.getLimpezaHora());

        dto.setTpaFeita(registro.isTpaFeita());
        dto.setTpaPor(registro.getTpaPor() != null
                ? registro.getTpaPor().getNome()
                : null);
        dto.setTpaHora(registro.getTpaHora());

        return dto;
    }
}
