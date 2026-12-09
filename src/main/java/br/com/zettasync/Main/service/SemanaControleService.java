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
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

// @Service marca esta classe como "camada de regras de negócio".
// O Spring cria UMA instância dela automaticamente (isso se chama "bean")
// e entrega para quem precisar (aqui, o SemanaControleController).
// Fluxo da API:  Angular -> Controller -> Service -> Repository -> Banco
@Service
public class SemanaControleService {

    // Dias que aparecem na planilha, na ordem. List.of cria uma lista que não pode ser alterada.
    // "static final" = é uma constante: existe uma só para a classe toda e nunca muda.
    private static final List<DiaSemana> DIAS_UTEIS = List.of(
            DiaSemana.SEG, DiaSemana.TER, DiaSemana.QUA, DiaSemana.QUI, DiaSemana.SEX);

    // Tamanho máximo da observação (regra combinada para a BE-08).
    private static final int LIMITE_OBSERVACAO = 500;

    // Repositories = classes que conversam com o banco (buscar, salvar).
    private final SemanaControleRepository semanaRepository;
    private final AquarioTanqueRepository aquarioRepository;

    // Usado para conferir se os responsáveis existem e estão ativos.
    private final UsuarioRepository usuarioRepository;

    // Injeção de dependência: o Spring enxerga este construtor e entrega os
    // repositories prontos. Você nunca precisa escrever "new SemanaControleRepository()".
    public SemanaControleService(SemanaControleRepository semanaRepository,
                                 AquarioTanqueRepository aquarioRepository,
                                 UsuarioRepository usuarioRepository) {
        this.semanaRepository = semanaRepository;
        this.aquarioRepository = aquarioRepository;
        this.usuarioRepository = usuarioRepository;
    }

    // ---------- RF-02 / BE-06: semana atual ----------

    // @Transactional = abre uma "transação": um conjunto de operações no banco que
    // acontecem juntas. Se algo falhar no meio, o Spring desfaz (rollback) tudo,
    // evitando deixar dados pela metade. Aqui ela é de escrita, porque este método
    // pode criar a semana e adicionar tanques novos nela.
    @Transactional
    public SemanaControleDTO obterOuCriarSemanaAtual() {
        // Segunda-feira da semana de hoje (se hoje já é segunda, usa hoje mesmo).
        LocalDate inicio = segundaDaSemanaAtual();

        // Procura a semana no banco; se não achar, cria (orElseGet só executa se estiver vazio).
        SemanaControle semana = semanaRepository.findByDataInicio(inicio)
                .orElseGet(() -> criarSemana(inicio));

        // NOVO (BE-06): a semana pode ter sido criada ANTES de um tanque ser cadastrado
        // ou ativado (ex.: no LAO, o "TADS" foi ativado na terça, mas a semana nasceu na segunda).
        // Aqui conferimos se falta algum tanque ativo e, se faltar, adicionamos só os que faltam.
        // Semanas passadas NUNCA passam por aqui, então o histórico (RF-07) fica intacto.
        sincronizarTanquesAtivos(semana);

        // NOVO: na semana ATUAL, o checklist mostra só os tanques ATIVOS (o segundo
        // parâmetro "true" = "somente ativos"). Tanque desativado NÃO é apagado: a linha e as
        // marcações continuam no banco (RF-01), apenas não vão para a tela de trabalho.
        // Se o tanque for reativado depois, ele volta ao checklist com tudo o que já foi marcado.
        return paraDTO(semana, true);
    }

    // Monta uma semana nova (segunda a sexta) com uma linha para cada tanque ativo.
    private SemanaControle criarSemana(LocalDate inicio) {
        SemanaControle semana = new SemanaControle();
        semana.setDataInicio(inicio);
        semana.setDataFim(inicio.plusDays(4)); // sexta-feira

        // Para cada aquário/tanque ATIVO (desativados ficam de fora, RF-01), cria a linha da planilha.
        for (AquarioTanque tanque : aquarioRepository.findByAtivo(true, Sort.by("nomeRecipiente"))) {
            semana.addItem(criarItem(tanque));
        }

        // O cascade ALL persiste semana -> itens -> registros em um único save.
        // (cascade = "o que eu fizer com o pai, o JPA faz também com os filhos".)
        return semanaRepository.save(semana);
    }

    // Monta UMA linha da planilha (um tanque) com os 5 dias (SEG a SEX) em branco.
    // Foi separado em um método próprio porque duas partes do código precisam dele:
    // criar a semana inteira (criarSemana) e completar uma semana que já existe
    // (sincronizarTanquesAtivos). Assim a regra "5 dias, com L e TPA ainda não feitos"
    // fica escrita em um único lugar.
    private ItemChecklistSemanal criarItem(AquarioTanque tanque) {
        ItemChecklistSemanal item = new ItemChecklistSemanal();
        item.setAquarioTanque(tanque);

        // Cria os 5 registros (SEG a SEX), cada um com L e TPA ainda não feitos.
        for (DiaSemana dia : DIAS_UTEIS) {
            item.addRegistro(new RegistroAtividade(dia));
        }
        return item;
    }

    // Garante que todo tanque ATIVO tenha uma linha na semana informada.
    // Regras:
    //  - só ADICIONA linhas que faltam; nunca remove nem altera as que já existem;
    //  - tanque desativado depois que a semana nasceu continua GUARDADO no banco, para não
    //    perder marcações já feitas (ex.: "TADS" com TPA de segunda). Ele só deixa de
    //    APARECER no checklist da semana atual (isso é feito em paraDTO, não aqui).
    private void sincronizarTanquesAtivos(SemanaControle semana) {
        // Guarda os ids dos tanques que JÁ estão na semana. Set (conjunto) serve para
        // perguntar "este id já está aqui?" de forma rápida, com contains().
        Set<Long> idsNaSemana = new HashSet<>();
        for (ItemChecklistSemanal item : semana.getItens()) {
            idsNaSemana.add(item.getAquarioTanque().getId());
        }

        // Marca se pelo menos um tanque foi adicionado (para saber se precisa do flush abaixo).
        boolean adicionou = false;

        // Percorre os tanques ativos e adiciona apenas os que ainda não estão na semana.
        for (AquarioTanque tanque : aquarioRepository.findByAtivo(true, Sort.by("nomeRecipiente"))) {
            if (!idsNaSemana.contains(tanque.getId())) {
                // A semana já é um objeto gerenciado pelo JPA (veio do banco dentro da transação).
                // Ao adicionar o item nela, o cascade ALL grava item + registros no banco.
                semana.addItem(criarItem(tanque));
                adicionou = true;
            }
        }

        // flush() = "execute agora os INSERTs pendentes". Sem isso, eles só sairiam no fim
        // do método (commit), e os registros novos ainda estariam SEM id quando montássemos
        // o JSON. O Angular precisa desses ids para marcar L/TPA (PATCH /registros/{id}/marcar).
        // Só chamamos quando algo foi adicionado, para não gastar ida ao banco à toa.
        if (adicionou) {
            semanaRepository.flush();
        }
    }

    // ---------- BE-08: Observações e Responsáveis ----------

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

        // 4) Devolve a semana completa e atualizada. Usa "true" (somente ativos) para
        // ficar igual ao GET /semanas/atual: se o Angular trocar o checklist por esta
        // resposta, os tanques inativos não podem reaparecer na tela.
        return paraDTO(semana, true);
    }

    // Segunda-feira da semana atual. Mesma conta usada para criar a semana vigente,
    // assim "semana atual" significa exatamente a mesma coisa em todo o sistema.
    // previousOrSame(MONDAY) = "a segunda-feira mais recente, ou hoje se hoje for segunda".
    private LocalDate segundaDaSemanaAtual() {
        return LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    // Busca a semana pelo id e garante que ela ainda pode ser editada.
    // Semanas anteriores à atual são somente leitura (RF-07).
    private SemanaControle buscarSemanaEditavel(Long semanaId) {
        // findById devolve um Optional (uma "caixa" que pode estar vazia).
        // orElseThrow: se a caixa estiver vazia, lança o erro 404 tratado no ApiExceptionHandler.
        SemanaControle semana = semanaRepository.findById(semanaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Semana não encontrada: id " + semanaId));

        // Se a semana começou antes da segunda-feira atual, ela já terminou: erro 400.
        if (semana.getDataInicio().isBefore(segundaDaSemanaAtual())) {
            throw new RequisicaoInvalidaException(
                    "A semana iniciada em " + semana.getDataInicio()
                            + " já foi encerrada e está em modo somente leitura.");
        }
        return semana;
    }

    // Procura, dentro da semana, a linha que pertence ao tanque informado.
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

    // ---------- BE-10: Histórico ----------

    // readOnly = true: transação só de leitura. Necessária aqui porque as listas
    // (responsáveis, registros) são LAZY (preguiçosas): o Hibernate só as busca no banco
    // quando alguém as lê, e isso precisa acontecer com a transação aberta, senão ocorre
    // LazyInitializationException. Por isso a conversão para DTO acontece dentro do método.
    @Transactional(readOnly = true)
    public List<SemanaControleDTO> listarSemanas() {
        // Da semana mais recente para a mais antiga; stream().map() converte cada uma em DTO.
        // O histórico é o registro fiel do que aconteceu, então usa "false": mostra TODOS
        // os tanques da semana, inclusive os que foram desativados depois.
        return semanaRepository.findAllByOrderByDataInicioDesc()
                .stream()
                .map(semana -> paraDTO(semana, false))
                .toList();
    }

    // ---------- Conversão ENTIDADE -> DTO ----------
    // Entidade = classe ligada ao banco. DTO = o formato do contrato JSON enviado ao Angular.
    // Converter evita expor detalhes internos do banco e mantém o contrato estável.

    // somenteAtivos = true  -> itens de tanques desativados ficam de fora do JSON (checklist de trabalho).
    // somenteAtivos = false -> devolve todos os itens (histórico).
    // O filtro age só no JSON: nada é removido da semana nem do banco.
    private SemanaControleDTO paraDTO(SemanaControle semana, boolean somenteAtivos) {
        SemanaControleDTO dto = new SemanaControleDTO();
        dto.setId(semana.getId());
        dto.setDataInicio(semana.getDataInicio());
        dto.setDataFim(semana.getDataFim());
        // Copiamos para uma lista nova para o DTO não ficar preso à lista gerenciada pelo JPA.
        dto.setResponsaveis(new ArrayList<>(semana.getResponsaveis()));

        List<ItemChecklistSemanalDTO> itens = new ArrayList<>();
        for (ItemChecklistSemanal item : semana.getItens()) {
            // "continue" pula para o próximo item sem converter este.
            // Aqui: se só queremos ativos e o tanque está inativo, ele não entra no JSON.
            if (somenteAtivos && !item.getAquarioTanque().isAtivo()) {
                continue;
            }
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
