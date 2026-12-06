package br.com.zettasync.Main.service;

import br.com.zettasync.Main.dto.AcaoRegistroDTO;
import br.com.zettasync.Main.dto.RegistroDiaDTO;
import br.com.zettasync.Main.entity.LogRegistroAtividade;
import br.com.zettasync.Main.entity.RegistroAtividade;
import br.com.zettasync.Main.entity.Usuario;
import br.com.zettasync.Main.enums.AcaoLog;
import br.com.zettasync.Main.enums.TipoAtividade;
import br.com.zettasync.Main.exception.RecursoNaoEncontradoException;
import br.com.zettasync.Main.exception.RequisicaoInvalidaException;
import br.com.zettasync.Main.repository.LogRegistroAtividadeRepository;
import br.com.zettasync.Main.repository.RegistroAtividadeRepository;
import br.com.zettasync.Main.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RegistroAtividadeService {

    // Cada repository acessa uma das informações necessárias
    // o registro diário, o usuário escolhido e o histórico de auditoria
    private final RegistroAtividadeRepository registroRepository;
    private final UsuarioRepository usuarioRepository;
    private final LogRegistroAtividadeRepository logRepository;

    // O Spring fornece as dependências automaticamente (injeção de dependência)
    public RegistroAtividadeService(RegistroAtividadeRepository registroRepository, UsuarioRepository usuarioRepository, LogRegistroAtividadeRepository logRepository) {
        this.registroRepository = registroRepository;
        this.usuarioRepository = usuarioRepository;
        this.logRepository = logRepository;
    }

    // Atualiza o estado da atividade e registra quem a marcou
    // A transação garante que o estado e o log sejam salvos juntos ou revertidos juntos
    @Transactional
    public RegistroDiaDTO marcar(Long registroId, AcaoRegistroDTO dto) {
        // O ID do registro vem da URL, os dados da atividade e do usuário vem no DTO
        RegistroAtividade registro = buscarRegistro(registroId);
        Usuario usuario = buscarUsuario(dto);

        // Evita registrar uma nova marcação se a atividade já estiver feita
        if (estaMarcada(registro, dto.getTipo())) {
            throw new RequisicaoInvalidaException(
                    "Essa atividade já está marcada neste registro.");
        }

        // Atualiza o estado atual do registro, feito, usuário e horário
        registro.marcar(dto.getTipo(), usuario);
        registroRepository.save(registro);

        // O log permanece mesmo se a ação for desfeita depois
        LogRegistroAtividade log = new LogRegistroAtividade(registro, dto.getTipo(), AcaoLog.MARCOU, usuario);
        logRepository.save(log);

        // Devolve os dados atualizados no formato público da API, não a entidade JPA
        return paraDTO(registro);
    }

    // Desfaz a atividade e registra no histórico quem executou o desfazer
    @Transactional
    public RegistroDiaDTO desfazer(Long registroId, AcaoRegistroDTO dto) {
        RegistroAtividade registro = buscarRegistro(registroId);
        Usuario usuario = buscarUsuario(dto);

        // Não há o que desfazer se a atividade não estiver marcada
        if (!estaMarcada(registro, dto.getTipo())) {
            throw new RequisicaoInvalidaException(
                    "Essa atividade ainda não está marcada neste registro.");
        }

        // Limpa o estado atual da atividade, mas não apaga os logs anteriores
        registro.desfazer(dto.getTipo());
        registroRepository.save(registro);

        // Registra a ação de desfazer como um novo evento de auditoria
        LogRegistroAtividade log = new LogRegistroAtividade(
                registro, dto.getTipo(), AcaoLog.DESMARCOU, usuario);
        logRepository.save(log);

        return paraDTO(registro);
    }

    // Procura o registro diário pelo ID e transforma ausência em uma resposta 404
    private RegistroAtividade buscarRegistro(Long id) {
        return registroRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Registro de atividade com id " + id + " não encontrado."));
    }

    // Confere os dados recebidos e busca o usuário que será associado à ação
    private Usuario buscarUsuario(AcaoRegistroDTO dto) {
        if (dto == null) {
            throw new RequisicaoInvalidaException(
                    "O corpo da requisição é obrigatório.");
        }

        if (dto.getTipo() == null) {
            throw new RequisicaoInvalidaException(
                    "O campo 'tipo' é obrigatório.");
        }

        if (dto.getUsuarioId() == null) {
            throw new RequisicaoInvalidaException(
                    "O campo 'usuarioId' é obrigatório.");
        }

        // Um ID informado que não existe resulta em 404
        Usuario usuario = usuarioRepository.findById(dto.getUsuarioId())
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                    "Usuário com id " + dto.getUsuarioId() + " não encontrado."));

        // Usuários inativos não podem ser associados a novas ações
        if (!usuario.isAtivo()) {
            throw new RequisicaoInvalidaException(
                    "Não é possível registrar atividade para um usuário inativo.");
        }

        return usuario;
    }

    // Consulta o campo correspondente ao tipo escolhido (Limpeza ou TPA)
    private boolean estaMarcada(
            RegistroAtividade registro, TipoAtividade tipo) {
        if (tipo == TipoAtividade.LIMPEZA) {
            return registro.isLimpezaFeita();
        }
        return registro.isTpaFeita();
    }

    //copia os dados da entidade RegistroAtividade para RegistroDiaDTO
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