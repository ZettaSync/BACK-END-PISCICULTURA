package br.com.zettasync.Main.service;

import br.com.zettasync.Main.dto.TarefaAvulsaDTO;
import br.com.zettasync.Main.entity.TarefaAvulsa;
import br.com.zettasync.Main.entity.Usuario;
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

// Regras das tarefas avulsas (RF-05): criar na hora, listar do dia e concluir.
@Service
public class TarefaAvulsaService {

    private static final int MAX_TITULO = 200;
    private static final int MAX_DESCRICAO = 1000;

    private final TarefaAvulsaRepository tarefaRepository;
    private final UsuarioRepository usuarioRepository;

    public TarefaAvulsaService(TarefaAvulsaRepository tarefaRepository,
                               UsuarioRepository usuarioRepository) {
        this.tarefaRepository = tarefaRepository;
        this.usuarioRepository = usuarioRepository;
    }

    // Lista as tarefas de um dia: pendentes primeiro, depois por id.
    // Se a data não for enviada, usa hoje.
    @Transactional(readOnly = true)
    public List<TarefaAvulsaDTO> listarPorData(LocalDate data) {
        LocalDate dia = (data != null) ? data : LocalDate.now();
        Sort ordenacao = Sort.by("concluida", "id");

        List<TarefaAvulsaDTO> resposta = new ArrayList<>();
        for (TarefaAvulsa tarefa : tarefaRepository.findByDataPrevista(dia, ordenacao)) {
            resposta.add(paraDTO(tarefa));
        }
        return resposta;
    }

    // Cria uma tarefa. O id e os campos de conclusão do DTO de entrada são ignorados.
    @Transactional
    public TarefaAvulsaDTO criar(TarefaAvulsaDTO dto) {
        String titulo = validarTexto(dto.getTitulo(), "titulo", MAX_TITULO);
        Usuario criador = buscarUsuario(dto.getCriadoPor(), "criadoPor");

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

        return paraDTO(tarefaRepository.save(tarefa));
    }

    // Marca a tarefa como concluída, gravando quem concluiu e quando.
    // Não permite concluir de novo, para não sobrescrever quem fez de fato.
    @Transactional
    public TarefaAvulsaDTO concluir(Long id, String nomeUsuario) {
        TarefaAvulsa tarefa = buscarEntidade(id);

        if (tarefa.isConcluida()) {
            throw new RequisicaoInvalidaException("Esta tarefa já foi concluída.");
        }


        tarefa.concluir(buscarUsuario(nomeUsuario, "usuario"));
        return paraDTO(tarefaRepository.save(tarefa));
    }

    private TarefaAvulsa buscarEntidade(Long id) {
        return tarefaRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Tarefa com id " + id + " não encontrada."));
    }

    // Converte o nome recebido do front no Usuario do banco.
    private Usuario buscarUsuario(String nome, String campo) {
        if (nome == null || nome.isBlank()) {
            throw new RequisicaoInvalidaException("O campo '" + campo + "' é obrigatório.");
        }
        return usuarioRepository.findByNomeIgnoreCase(nome.trim())
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Operador '" + nome.trim() + "' não encontrado."));
    }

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
        return dto;
    }
}