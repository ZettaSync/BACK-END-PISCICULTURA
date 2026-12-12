package br.com.zettasync.Main.service;

import br.com.zettasync.Main.dto.TarefaAvulsaDTO;
import br.com.zettasync.Main.entity.TarefaAvulsa;
import br.com.zettasync.Main.entity.Usuario;
import br.com.zettasync.Main.exception.NaoAutorizadoException;
import br.com.zettasync.Main.exception.RecursoNaoEncontradoException;
import br.com.zettasync.Main.exception.RequisicaoInvalidaException;
import br.com.zettasync.Main.repository.TarefaAvulsaRepository;
import br.com.zettasync.Main.repository.UsuarioRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Regras das tarefas avulsas (RF-05): criar na hora, listar do dia, concluir
 * e (BE-11) editar e desativar ("excluir" sem apagar do banco).
 *
 * BE-14: quem CRIOU e quem CONCLUIU a tarefa vem da sessão (operador logado),
 * nunca do JSON ou da URL. O horário da conclusão é gravado aqui no servidor.
 *
 * @Service = marca esta classe como "camada de regras de negócio". O Spring cria
 * UMA instância dela sozinho (um "bean") e entrega ao Controller.
 * Fluxo: Angular -> Controller -> Service -> Repository -> Banco.
 */
@Service
public class TarefaAvulsaService {

    // Limites iguais aos das colunas da entidade TarefaAvulsa.
    private static final int MAX_TITULO = 200;
    private static final int MAX_DESCRICAO = 1000;

    private final TarefaAvulsaRepository tarefaRepository;
    private final UsuarioRepository usuarioRepository;

    // Injeção de dependência: o Spring entrega os dois repositories prontos.
    public TarefaAvulsaService(TarefaAvulsaRepository tarefaRepository,
                               UsuarioRepository usuarioRepository) {
        this.tarefaRepository = tarefaRepository;
        this.usuarioRepository = usuarioRepository;
    }

    // Lista as tarefas ATIVAS de um dia: pendentes primeiro, depois por id.
    // Se a data não for enviada, usa hoje. Tarefas desativadas não aparecem.
    // @Transactional(readOnly = true): transação só de leitura. Necessária porque
    // criador/responsável são LAZY (buscados no banco só quando lidos em paraDTO).
    @Transactional(readOnly = true)
    public List<TarefaAvulsaDTO> listarPorData(LocalDate data) {
        LocalDate dia = (data != null) ? data : LocalDate.now();
        // Ordena por "concluida" (false vem antes de true) e depois por "id".
        Sort ordenacao = Sort.by("concluida", "id");

        List<TarefaAvulsaDTO> resposta = new ArrayList<>();
        for (TarefaAvulsa tarefa : tarefaRepository.findByDataPrevistaAndAtivoTrue(dia, ordenacao)) {
            resposta.add(paraDTO(tarefa));
        }
        return resposta;
    }

    // Cria uma tarefa. O id, os campos de conclusão e o "ativo" do DTO de entrada
    // são ignorados: uma tarefa nova sempre nasce ativa e pendente.
    // @Transactional (escrita): se algo falhar no meio, o Spring desfaz tudo (rollback).
    // BE-14: o parâmetro operadorId é o id do operador LOGADO (vem da sessão).
    // O campo "criadoPor" que o front enviar no JSON é IGNORADO: o criador da
    // tarefa é sempre quem está logado. Exemplo no LAO: se a Débora está logada
    // e o JSON diz "criadoPor": "Bolsista 1", a tarefa fica criada pela Débora.
    @Transactional
    public TarefaAvulsaDTO criar(Long operadorId, TarefaAvulsaDTO dto) {
        String titulo = validarTexto(dto.getTitulo(), "titulo", MAX_TITULO);
        Usuario criador = buscarOperadorDaSessao(operadorId);

        TarefaAvulsa tarefa = new TarefaAvulsa();
        tarefa.setTitulo(titulo);
        tarefa.setDescricao(limparDescricao(dto.getDescricao()));
        // Se não informar a data, a tarefa é para hoje.
        tarefa.setDataPrevista(dto.getDataPrevista() != null ? dto.getDataPrevista() : LocalDate.now());
        tarefa.setCriadoPor(criador);

        // Responsável é opcional: só busca o usuário se foi informado.
        if (dto.getResponsavel() != null && !dto.getResponsavel().isBlank()) {
            tarefa.setResponsavel(buscarUsuario(dto.getResponsavel(), "responsavel"));
        }

        // save() com id null faz um INSERT e devolve a tarefa já com o id gerado.
        return paraDTO(tarefaRepository.save(tarefa));
    }

    /**
     * BE-11: edita os dados de uma tarefa (PUT /tarefas/{id}).
     * Só altera: titulo, descricao, dataPrevista e responsavel.
     * NÃO altera: id, criadoPor, concluída/concluidaPor/horário e ativo
     * (para desativar existe o método alterarStatus).
     *
     * Regras:
     *  - tarefa desativada não pode ser editada (reative antes);
     *  - tarefa já concluída não pode ser editada, para não reescrever o que
     *    já foi feito (o histórico de quem fez e quando fica fiel);
     *  - titulo é obrigatório; descricao vazia vira null;
     *  - dataPrevista não enviada = mantém a data atual da tarefa;
     *  - responsavel não enviado = REMOVE o responsável (PUT substitui os dados).
     */
    @Transactional
    public TarefaAvulsaDTO atualizar(Long id, TarefaAvulsaDTO dto) {
        // Busca a tarefa (ou lança 404 se o id não existir).
        TarefaAvulsa tarefa = buscarEntidade(id);

        if (!tarefa.isAtivo()) {
            throw new RequisicaoInvalidaException(
                    "Tarefa desativada não pode ser editada. Reative-a primeiro.");
        }
        if (tarefa.isConcluida()) {
            throw new RequisicaoInvalidaException("Tarefa concluída não pode ser editada.");
        }

        // Valida TUDO antes de alterar a entidade, para não deixar dados pela metade.
        String titulo = validarTexto(dto.getTitulo(), "titulo", MAX_TITULO);
        String descricao = limparDescricao(dto.getDescricao());
        Usuario novoResponsavel = null;
        if (dto.getResponsavel() != null && !dto.getResponsavel().isBlank()) {
            novoResponsavel = buscarUsuario(dto.getResponsavel(), "responsavel");
        }

        // Agora que está tudo válido, aplica as mudanças.
        tarefa.setTitulo(titulo);
        tarefa.setDescricao(descricao);
        if (dto.getDataPrevista() != null) {
            tarefa.setDataPrevista(dto.getDataPrevista());
        }
        tarefa.setResponsavel(novoResponsavel);

        // save() com id existente faz um UPDATE.
        return paraDTO(tarefaRepository.save(tarefa));
    }

    /**
     * BE-11: "exclui" ou reativa a tarefa SEM apagar do banco (PATCH /tarefas/{id}/status).
     * ativo=false = excluída (some da lista do dia). ativo=true = volta a aparecer.
     * Pode ser usado mesmo em tarefa concluída (ex.: concluída por engano).
     */
    @Transactional
    public TarefaAvulsaDTO alterarStatus(Long id, Boolean ativo) {
        // "Boolean" (com B maiúsculo) aceita null, então conseguimos detectar campo ausente.
        if (ativo == null) {
            throw new RequisicaoInvalidaException("O campo 'ativo' é obrigatório (true ou false).");
        }
        TarefaAvulsa tarefa = buscarEntidade(id);
        tarefa.setAtivo(ativo);
        return paraDTO(tarefaRepository.save(tarefa));
    }

    // Marca a tarefa como concluída, gravando quem concluiu e quando.
    // Não permite concluir de novo, para não sobrescrever quem fez de fato.
    // BE-11: também não permite concluir uma tarefa desativada.
    // BE-14: quem concluiu é o operador da sessão (operadorId). Não existe mais
    // nome na URL (?usuario=...). O horário é o do servidor (entidade usa LocalDateTime.now()).
    // A autoria de criação (criadoPor) não muda: criar e concluir podem ser pessoas diferentes.
    @Transactional
    public TarefaAvulsaDTO concluir(Long id, Long operadorId) {
        TarefaAvulsa tarefa = buscarEntidade(id);

        if (!tarefa.isAtivo()) {
            throw new RequisicaoInvalidaException(
                    "Tarefa desativada não pode ser concluída. Reative-a primeiro.");
        }
        if (tarefa.isConcluida()) {
            throw new RequisicaoInvalidaException("Esta tarefa já foi concluída.");
        }

        // Só busca o operador depois das regras acima (tarefa existe, ativa, pendente).
        tarefa.concluir(buscarOperadorDaSessao(operadorId));
        return paraDTO(tarefaRepository.save(tarefa));
    }

    // Busca a tarefa pelo id. findById devolve um Optional (uma "caixa" que pode
    // estar vazia). orElseThrow lança a exceção se estiver vazia (vira HTTP 404).
    private TarefaAvulsa buscarEntidade(Long id) {
        return tarefaRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Tarefa com id " + id + " não encontrada."));
    }

    // BE-14: converte o id do operador da sessão no Usuario do banco.
    // Problema aqui = problema de SESSÃO, por isso devolve 401 (NaoAutorizadoException):
    //  - id nulo: a rota não passou pelo interceptor (erro de configuração);
    //  - id inexistente: sessão apontando para um operador que não existe;
    //  - operador inativo: foi desativado depois do login e não pode mais agir.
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

    // Converte o NOME recebido do front no Usuario do banco (usado só para o "responsavel").
    // Ex.: "Débora" -> objeto Usuario da Débora. Sem nome ou nome inexistente = erro.
    private Usuario buscarUsuario(String nome, String campo) {
        if (nome == null || nome.isBlank()) {
            throw new RequisicaoInvalidaException("O campo '" + campo + "' é obrigatório.");
        }
        return usuarioRepository.findByNomeIgnoreCase(nome.trim())
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Operador '" + nome.trim() + "' não encontrado."));
    }

    // Valida texto obrigatório: não pode ser vazio nem passar do limite. Devolve sem espaços nas pontas.
    private String validarTexto(String texto, String campo, int limite) {
        if (texto == null || texto.isBlank()) {
            throw new RequisicaoInvalidaException("O campo '" + campo + "' é obrigatório.");
        }
        String limpo = texto.trim();
        if (limpo.length() > limite) {
            throw new RequisicaoInvalidaException(
                    "O campo '" + campo + "' aceita no máximo " + limite + " caracteres.");
        }
        return limpo;
    }

    // Descrição é opcional. Texto vazio vira null.
    private String limparDescricao(String descricao) {
        if (descricao == null || descricao.isBlank()) {
            return null;
        }
        return validarTexto(descricao, "descricao", MAX_DESCRICAO);
    }

    // Entidade -> DTO. Mostra o nome dos operadores, não o objeto Usuario.
    // Nunca devolvemos a entidade direto ao Angular: o DTO controla o que é exposto.
    private TarefaAvulsaDTO paraDTO(TarefaAvulsa t) {
        TarefaAvulsaDTO dto = new TarefaAvulsaDTO();
        dto.setId(t.getId());
        dto.setTitulo(t.getTitulo());
        dto.setDescricao(t.getDescricao());
        dto.setDataPrevista(t.getDataPrevista());
        dto.setCriadoPor(t.getCriadoPor().getNome());
        dto.setResponsavel(t.getResponsavel() != null ? t.getResponsavel().getNome() : null);
        dto.setConcluida(t.isConcluida());
        dto.setConcluidaPor(t.getConcluidaPor() != null ? t.getConcluidaPor().getNome() : null);
        dto.setHorarioConclusao(t.getHorarioConclusao());
        dto.setAtivo(t.isAtivo());
        return dto;
    }
}
