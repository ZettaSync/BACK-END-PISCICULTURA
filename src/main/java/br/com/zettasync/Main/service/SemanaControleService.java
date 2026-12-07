package br.com.zettasync.Main.service;

import br.com.zettasync.Main.dto.AquarioTanqueDTO;
import br.com.zettasync.Main.dto.AtualizarObservacaoDTO;
import br.com.zettasync.Main.dto.AtualizarResponsaveisDTO;
import br.com.zettasync.Main.dto.ItemChecklistSemanalDTO;
import br.com.zettasync.Main.dto.RegistroDiaDTO;
import br.com.zettasync.Main.dto.SemanaControleDTO;
import br.com.zettasync.Main.entity.AquarioTanque;
import br.com.zettasync.Main.entity.ItemChecklistSemanal;
import br.com.zettasync.Main.entity.RegistroAtividade;
import br.com.zettasync.Main.entity.SemanaControle;
import br.com.zettasync.Main.entity.Usuario;
import br.com.zettasync.Main.enums.DiaSemana;
import br.com.zettasync.Main.exception.RecursoNaoEncontradoException;
import br.com.zettasync.Main.exception.RequisicaoInvalidaException;
import br.com.zettasync.Main.repository.AquarioTanqueRepository;
import br.com.zettasync.Main.repository.SemanaControleRepository;
import br.com.zettasync.Main.repository.UsuarioRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class SemanaControleService {

    // Dias que aparecem na planilha, na ordem. List.of cria uma lista que não pode ser alterada.
    private static final List<DiaSemana> DIAS_UTEIS = List.of(
            DiaSemana.SEG, DiaSemana.TER, DiaSemana.QUA, DiaSemana.QUI, DiaSemana.SEX);

    // Tamanho máximo da observação (regra combinada para a BE-08).
    private static final int LIMITE_OBSERVACAO = 500;

    // Repositories = classes que conversam com o banco (buscar, salvar).
    private final SemanaControleRepository semanaRepository;
    private final AquarioTanqueRepository aquarioRepository;

    // usado para conferir se os responsáveis existem e estão ativos.
    private final UsuarioRepository usuarioRepository;

    public SemanaControleService(SemanaControleRepository semanaRepository,
                                 AquarioTanqueRepository aquarioRepository,
                                 UsuarioRepository usuarioRepository) {
        this.semanaRepository = semanaRepository;
        this.aquarioRepository = aquarioRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @Transactional
    public SemanaControleDTO obterOuCriarSemanaAtual() {
        // Segunda-feira da semana de hoje (se hoje já é segunda, usa hoje mesmo).
        LocalDate inicio = segundaDaSemanaAtual();

        // Procura a semana no banco; se não achar, cria (orElseGet só executa se estiver vazio).
        SemanaControle semana = semanaRepository.findByDataInicio(inicio)
                .orElseGet(() -> criarSemana(inicio));

        return paraDTO(semana);
    }

    // Monta uma semana nova (segunda a sexta) com uma linha para cada tanque ativo.
    private SemanaControle criarSemana(LocalDate inicio) {
        SemanaControle semana = new SemanaControle();
        semana.setDataInicio(inicio);
        semana.setDataFim(inicio.plusDays(4)); // sexta-feira

        // Para cada aquário/tanque ATIVO (desativados ficam de fora, RF-01), cria a linha da planilha.
        for (AquarioTanque tanque : aquarioRepository.findByAtivo(true, Sort.by("nomeRecipiente"))) {
            ItemChecklistSemanal item = new ItemChecklistSemanal();
            item.setAquarioTanque(tanque);

            // Cria os 5 registros (SEG a SEX), cada um com L e TPA ainda não feitos.
            for (DiaSemana dia : DIAS_UTEIS) {
                item.addRegistro(new RegistroAtividade(dia));
            }

            semana.addItem(item);
        }

        // O cascade ALL persiste semana -> itens -> registros em um único save.
        return semanaRepository.save(semana);
    }

    @Transactional
    public ItemChecklistSemanalDTO atualizarObservacao(Long semanaId,
                                                       Long aquarioTanqueId,
                                                       AtualizarObservacaoDTO corpo) {
        // 1) Busca a semana e garante que ela ainda pode ser editada.
        SemanaControle semana = buscarSemanaEditavel(semanaId);

        // 2) Acha a linha do tanque dentro dessa semana.
        ItemChecklistSemanal item = buscarItemDaSemana(semana, aquarioTanqueId);

        // 3) Valida e limpa o texto recebido.
        String texto = validarObservacao(corpo);

        // 4) Altera o objeto. Não precisamos chamar save(): dentro de uma
        // @Transactional, o JPA percebe sozinho que o objeto mudou ("dirty checking")
        // e faz o UPDATE no banco quando o método termina com sucesso.
        item.setObservacao(texto);

        // 5) Devolve a linha atualizada no formato do contrato JSON.
        return paraItemDTO(item);
    }

    @Transactional
    public SemanaControleDTO definirResponsaveis(Long semanaId, AtualizarResponsaveisDTO corpo) {
        // 1) Busca a semana e garante que ela ainda pode ser editada.
        SemanaControle semana = buscarSemanaEditavel(semanaId);

        // 2) Valida os nomes e obtém a lista final (já com a grafia oficial do cadastro).
        List<String> nomes = validarResponsaveis(corpo);

        // 3) Troca o conteúdo da lista. Usamos clear() + addAll() na lista que o JPA já
        // gerencia, em vez de trocar por uma lista nova, porque assim o Hibernate sabe
        // exatamente o que apagar e o que inserir na tabela semana_responsavel.
        semana.getResponsaveis().clear();
        semana.getResponsaveis().addAll(nomes);

        // 4) Devolve a semana completa e atualizada.
        return paraDTO(semana);
    }

    // Segunda-feira da semana atual. Mesma conta usada para criar a semana vigente,
    // assim "semana atual" significa exatamente a mesma coisa em todo o sistema.
    private LocalDate segundaDaSemanaAtual() {
        return LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private SemanaControle buscarSemanaEditavel(Long semanaId) {
        // findById devolve um Optional (uma "caixa" que pode estar vazia).
        // orElseThrow: se a caixa estiver vazia, lança o erro 404 tratado no ApiExceptionHandler.
        SemanaControle semana = semanaRepository.findById(semanaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Semana não encontrada: id " + semanaId));

        if (semana.getDataInicio().isBefore(segundaDaSemanaAtual())) {
            throw new RequisicaoInvalidaException(
                    "A semana iniciada em " + semana.getDataInicio()
                            + " já foi encerrada e está em modo somente leitura.");
        }
        return semana;
    }

    private ItemChecklistSemanal buscarItemDaSemana(SemanaControle semana, Long aquarioTanqueId) {
        for (ItemChecklistSemanal item : semana.getItens()) {
            if (item.getAquarioTanque().getId().equals(aquarioTanqueId)) {
                return item;
            }
        }
        // Não achou: o tanque não existe ou não faz parte desta semana (ex.: foi cadastrado depois).
        throw new RecursoNaoEncontradoException(
                "Aquário/tanque " + aquarioTanqueId + " não encontrado na semana " + semana.getId() + ".");
    }

    // Confere o corpo da requisição e devolve o texto pronto para gravar.
    private String validarObservacao(AtualizarObservacaoDTO corpo) {
        // Campo ausente (null) é erro: para limpar, o front precisa enviar "" de propósito.
        if (corpo == null || corpo.getObservacao() == null) {
            throw new RequisicaoInvalidaException(
                    "O campo 'observacao' é obrigatório (envie \"\" para limpar a observação).");
        }

        // trim() tira espaços do começo e do fim. Um texto só com espaços vira "" (limpa).
        String texto = corpo.getObservacao().trim();

        if (texto.length() > LIMITE_OBSERVACAO) {
            throw new RequisicaoInvalidaException(
                    "A observação deve ter no máximo " + LIMITE_OBSERVACAO + " caracteres (recebido: "
                            + texto.length() + ").");
        }
        return texto;
    }

    // Confere a lista de responsáveis e devolve os nomes na grafia oficial do cadastro.
    private List<String> validarResponsaveis(AtualizarResponsaveisDTO corpo) {
        if (corpo == null || corpo.getResponsaveis() == null) {
            throw new RequisicaoInvalidaException(
                    "O campo 'responsaveis' é obrigatório (envie [] para ficar sem responsáveis).");
        }

        // Monta um "dicionário" dos usuários ATIVOS: nome em minúsculas -> nome oficial.
        // Assim "débora" e "Débora " são aceitos, e gravamos sempre "Débora", como no cadastro.
        Map<String, String> ativos = new HashMap<>();
        for (Usuario u : usuarioRepository.findByAtivo(true, Sort.by("nome"))) {
            ativos.put(normalizar(u.getNome()), u.getNome());
        }

        // LinkedHashSet = conjunto que não aceita repetidos e mantém a ordem de inserção.
        // Se o front mandar ["Débora", "débora"], a Débora entra uma vez só.
        Set<String> resultado = new LinkedHashSet<>();
        // Guarda os nomes que não foram encontrados, para mostrar todos de uma vez no erro.
        List<String> naoEncontrados = new ArrayList<>();

        for (String nome : corpo.getResponsaveis()) {
            if (nome == null || nome.isBlank()) {
                throw new RequisicaoInvalidaException(
                        "A lista de responsáveis não pode conter nomes vazios.");
            }
            String oficial = ativos.get(normalizar(nome));
            if (oficial == null) {
                naoEncontrados.add(nome.trim());
            } else {
                resultado.add(oficial);
            }
        }

        if (!naoEncontrados.isEmpty()) {
            throw new RequisicaoInvalidaException(
                    "Responsável(is) não encontrado(s) entre os usuários ativos: "
                            + String.join(", ", naoEncontrados));
        }
        return new ArrayList<>(resultado);
    }

    // Deixa o nome em um formato comparável: sem espaços nas pontas e em minúsculas.
    // Locale.ROOT garante o mesmo resultado em qualquer computador/idioma do servidor.
    private String normalizar(String nome) {
        return nome.trim().toLowerCase(Locale.ROOT);
    }


    @Transactional(readOnly = true)
    public List<SemanaControleDTO> listarSemanas() {
        return semanaRepository.findAllByOrderByDataInicioDesc()
                .stream()
                .map(this::paraDTO)
                .toList();
    }

    // ---------- Conversão ENTIDADE -> DTO ----------
    // Entidade = classe ligada ao banco. DTO = o formato do contrato JSON enviado ao Angular.
    // Converter evita expor detalhes internos do banco e mantém o contrato estável.

    private SemanaControleDTO paraDTO(SemanaControle semana) {
        SemanaControleDTO dto = new SemanaControleDTO();
        dto.setId(semana.getId());
        dto.setDataInicio(semana.getDataInicio());
        dto.setDataFim(semana.getDataFim());
        // Copiamos para uma lista nova para o DTO não ficar preso à lista gerenciada pelo JPA.
        dto.setResponsaveis(new ArrayList<>(semana.getResponsaveis()));

        List<ItemChecklistSemanalDTO> itens = new ArrayList<>();
        for (ItemChecklistSemanal item : semana.getItens()) {
            itens.add(paraItemDTO(item));
        }
        // Mesma ordem da lista de tanques: por nome do recipiente.
        itens.sort(Comparator.comparing(i -> i.getAquarioTanque().getNomeRecipiente()));
        dto.setItens(itens);
        return dto;
    }

    private ItemChecklistSemanalDTO paraItemDTO(ItemChecklistSemanal item) {
        ItemChecklistSemanalDTO dto = new ItemChecklistSemanalDTO();
        dto.setAquarioTanque(paraAquarioDTO(item.getAquarioTanque()));
        dto.setObservacao(item.getObservacao());
        dto.setResponsaveis(new ArrayList<>(item.getResponsaveis()));

        // Ordem fixa SEG -> SEX, independente da ordem que o banco devolveu.
        List<RegistroAtividade> ordenados = new ArrayList<>(item.getRegistros());
        ordenados.sort(Comparator.comparing(RegistroAtividade::getDiaSemana));

        List<RegistroDiaDTO> registros = new ArrayList<>();
        for (RegistroAtividade r : ordenados) {
            registros.add(paraRegistroDTO(r));
        }
        dto.setRegistros(registros);
        return dto;
    }

    private RegistroDiaDTO paraRegistroDTO(RegistroAtividade r) {
        RegistroDiaDTO dto = new RegistroDiaDTO();
        dto.setId(r.getId());
        dto.setDiaSemana(r.getDiaSemana());
        dto.setLimpezaFeita(r.isLimpezaFeita());
        // O contrato guarda só o NOME de quem fez (string); o "? :" evita erro se ninguém marcou ainda.
        dto.setLimpezaPor(r.getLimpezaPor() != null ? r.getLimpezaPor().getNome() : null);
        dto.setLimpezaHora(r.getLimpezaHora());
        dto.setTpaFeita(r.isTpaFeita());
        dto.setTpaPor(r.getTpaPor() != null ? r.getTpaPor().getNome() : null);
        dto.setTpaHora(r.getTpaHora());
        return dto;
    }

    // Mesmo mapeamento do AquarioTanqueService. Se o DTO de tanque mudar, atualize os dois.
    private AquarioTanqueDTO paraAquarioDTO(AquarioTanque tanque) {
        AquarioTanqueDTO dto = new AquarioTanqueDTO();
        dto.setId(tanque.getId());
        dto.setNomeRecipiente(tanque.getNomeRecipiente());
        dto.setSetor(tanque.getSetor());
        dto.setEspecies(new ArrayList<>(tanque.getEspecies()));
        dto.setAtivo(tanque.isAtivo());
        return dto;
    }
}