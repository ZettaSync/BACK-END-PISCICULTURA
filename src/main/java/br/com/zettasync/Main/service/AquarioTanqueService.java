package br.com.zettasync.Main.service;

import br.com.zettasync.Main.dto.AquarioTanqueDTO;
import br.com.zettasync.Main.entity.AquarioTanque;
import br.com.zettasync.Main.entity.ItemChecklistSemanal;
import br.com.zettasync.Main.exception.RecursoNaoEncontradoException;
import br.com.zettasync.Main.exception.RequisicaoInvalidaException;
import br.com.zettasync.Main.repository.AquarioTanqueRepository;
import br.com.zettasync.Main.repository.ItemChecklistSemanalRepository;
import br.com.zettasync.Main.repository.LogRegistroAtividadeRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

// @Service marca esta classe como "camada de regras de negócio".
// O Spring cria UMA instância dela automaticamente (isso se chama "bean")
// e entrega para quem precisar (o controller).
// Fluxo da API:  Angular -> Controller -> Service -> Repository -> Banco
@Service
public class AquarioTanqueService {

    // Limites iguais aos definidos nas colunas da entidade AquarioTanque.
    private static final int MAX_NOME = 150;
    private static final int MAX_SETOR = 100;
    private static final int MAX_ESPECIE = 120;

    private final AquarioTanqueRepository repository;

    // Repositories extras, necessários só para o DELETE: precisamos limpar o
    // histórico (itens da planilha, registros e logs) antes de apagar o aquário.
    private final ItemChecklistSemanalRepository itemRepository;
    private final LogRegistroAtividadeRepository logRepository;

    // Injeção de dependência: o Spring entrega os 3 repositories prontos.
    public AquarioTanqueService(AquarioTanqueRepository repository,
                                ItemChecklistSemanalRepository itemRepository,
                                LogRegistroAtividadeRepository logRepository) {
        this.repository = repository;
        this.itemRepository = itemRepository;
        this.logRepository = logRepository;
    }

    // @Transactional(readOnly = true): abre uma "transação" só para leitura.
    // Transação = conjunto de operações no banco que acontecem juntas.
    // Aqui ela é necessária porque a lista de espécies é LAZY (preguiçosa):
    // o Hibernate só busca as espécies no banco quando alguém lê a lista,
    // e isso precisa acontecer com a transação aberta, senão ocorre
    // LazyInitializationException. Convertemos para DTO aqui dentro por isso.
    @Transactional(readOnly = true)
    public List<AquarioTanqueDTO> listar(Boolean ativo, String setor) {
        // Ordena sempre pelo nome do recipiente, para a lista vir organizada.
        // "nomeRecipiente" é o nome do ATRIBUTO da entidade (não da coluna).
        Sort ordenacao = Sort.by("nomeRecipiente");

        // Filtro de setor vazio ou só com espaços é tratado como "sem filtro".
        String setorLimpo = (setor == null || setor.isBlank()) ? null : setor.trim();

        List<AquarioTanque> encontrados;

        // Escolhe a consulta conforme os filtros enviados (?ativo=...&setor=...).
        if (ativo != null && setorLimpo != null) {
            encontrados = repository.findBySetorIgnoreCaseAndAtivo(setorLimpo, ativo, ordenacao);
        } else if (ativo != null) {
            encontrados = repository.findByAtivo(ativo, ordenacao);
        } else if (setorLimpo != null) {
            encontrados = repository.findBySetorIgnoreCase(setorLimpo, ordenacao);
        } else {
            encontrados = repository.findAll(ordenacao);
        }

        // Converte cada entidade (banco) em DTO (JSON).
        List<AquarioTanqueDTO> resposta = new ArrayList<>();
        for (AquarioTanque entidade : encontrados) {
            resposta.add(paraDTO(entidade));
        }
        return resposta;
    }

    @Transactional(readOnly = true)
    public AquarioTanqueDTO buscarPorId(Long id) {
        return paraDTO(buscarEntidade(id));
    }

    // @Transactional (sem readOnly) = transação de escrita.
    // Se algo falhar no meio do método, o Spring desfaz (rollback) tudo,
    // evitando deixar dados pela metade no banco.
    @Transactional
    public AquarioTanqueDTO criar(AquarioTanqueDTO dto) {
        validar(dto);

        // Cria uma entidade nova. O id fica null: o banco gera sozinho
        // (GenerationType.IDENTITY na entidade). Por isso ignoramos o id do DTO.
        AquarioTanque entidade = new AquarioTanque();
        preencher(entidade, dto);
        entidade.setAtivo(dto.isAtivo());

        // save() com id null executa um INSERT e devolve a entidade já com o id gerado.
        AquarioTanque salvo = repository.save(entidade);
        return paraDTO(salvo);
    }

    @Transactional
    public AquarioTanqueDTO atualizar(Long id, AquarioTanqueDTO dto) {
        validar(dto);

        // Busca o registro existente (ou lança 404 se não existir).
        AquarioTanque entidade = buscarEntidade(id);

        // Altera só nome, setor e espécies. O "ativo" NÃO muda aqui:
        // para isso existe o endpoint próprio de status (alterarStatus).
        preencher(entidade, dto);

        // save() com id existente executa um UPDATE.
        AquarioTanque salvo = repository.save(entidade);
        return paraDTO(salvo);
    }

    // Em vez de apagar o tanque, apenas muda o campo "ativo" (RF-01).
    // O histórico das semanas anteriores continua apontando para ele.
    @Transactional
    public AquarioTanqueDTO alterarStatus(Long id, Boolean ativo) {
        if (ativo == null) {
            throw new RequisicaoInvalidaException("O campo 'ativo' é obrigatório (true ou false).");
        }
        AquarioTanque entidade = buscarEntidade(id);
        entidade.setAtivo(ativo);
        return paraDTO(repository.save(entidade));
    }

    // EXCLUSÃO DEFINITIVA (DELETE físico). ATENÇÃO: não tem volta!
    // Diferente do alterarStatus (que só desativa), aqui a linha some do banco,
    // junto com TODO o histórico daquele aquário (marcações de L/TPA e logs).
    //
    // @Transactional é essencial aqui: são vários deletes em sequência.
    // Se qualquer um falhar, o Spring desfaz todos (rollback) e nada fica
    // apagado pela metade (ex.: logs apagados mas o aquário ainda lá).
    @Transactional
    public void excluir(Long id) {
        // Passo 0: garante que o aquário existe. Se não existir, lança 404.
        AquarioTanque aquario = buscarEntidade(id);

        // Passo 1: apaga os LOGS de auditoria (quem marcou/desfez L e TPA).
        // Eles apontam para os registros, então precisam sumir primeiro,
        // senão o PostgreSQL recusa (erro de chave estrangeira).
        logRepository.apagarPorAquarioId(id);

        // Passo 2: apaga os ITENS da planilha (o aquário em cada semana).
        // Como ItemChecklistSemanal tem cascade = ALL nos registros, apagar o item
        // apaga automaticamente suas 5 células SEG–SEX (RegistroAtividade).
        // O Hibernate também limpa sozinho a tabela dos responsáveis do item.
        // Ex.: o "Aquário 3" tinha 8 semanas -> 8 itens -> 40 registros somem.
        List<ItemChecklistSemanal> itens = itemRepository.findByAquarioTanqueId(id);
        itemRepository.deleteAll(itens);

        // flush() = manda os deletes ao banco AGORA, para garantir que os itens
        // já sumiram antes de apagarmos o aquário (ordem importa por causa da
        // chave estrangeira item -> aquário).
        itemRepository.flush();

        // Passo 3: finalmente apaga o aquário. O Hibernate também apaga as linhas
        // da tabela de espécies dele (aquario_tanque_especie) automaticamente.
        repository.delete(aquario);
    }

    // Busca a entidade pelo id. findById devolve um "Optional" (uma caixa que
    // pode estar vazia). orElseThrow lança a exceção se estiver vazia (-> 404).
    private AquarioTanque buscarEntidade(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Aquário/tanque com id " + id + " não encontrado."));
    }

    // Copia nome, setor e espécies do DTO para a entidade, já "limpos".
    private void preencher(AquarioTanque entidade, AquarioTanqueDTO dto) {
        entidade.setNomeRecipiente(dto.getNomeRecipiente().trim());
        entidade.setSetor(dto.getSetor().trim());

        // clear() + addAll() altera a MESMA lista que o Hibernate já monitora.
        // Trocar a lista inteira por outra confundiria o rastreamento de mudanças.
        entidade.getEspecies().clear();
        entidade.getEspecies().addAll(limparEspecies(dto.getEspecies()));
    }

    // Aplica as regras de validação. Qualquer violação vira HTTP 400.
    private void validar(AquarioTanqueDTO dto) {
        if (dto.getNomeRecipiente() == null || dto.getNomeRecipiente().isBlank()) {
            throw new RequisicaoInvalidaException("O campo 'nomeRecipiente' é obrigatório.");
        }
        if (dto.getNomeRecipiente().trim().length() > MAX_NOME) {
            throw new RequisicaoInvalidaException(
                    "O campo 'nomeRecipiente' aceita no máximo " + MAX_NOME + " caracteres.");
        }
        if (dto.getSetor() == null || dto.getSetor().isBlank()) {
            throw new RequisicaoInvalidaException("O campo 'setor' é obrigatório.");
        }
        if (dto.getSetor().trim().length() > MAX_SETOR) {
            throw new RequisicaoInvalidaException(
                    "O campo 'setor' aceita no máximo " + MAX_SETOR + " caracteres.");
        }

        List<String> especies = limparEspecies(dto.getEspecies());
        // RF-01: cada recipiente tem "uma ou mais espécies".
        if (especies.isEmpty()) {
            throw new RequisicaoInvalidaException("Informe pelo menos uma espécie.");
        }
        for (String especie : especies) {
            if (especie.length() > MAX_ESPECIE) {
                throw new RequisicaoInvalidaException(
                        "Cada espécie aceita no máximo " + MAX_ESPECIE + " caracteres.");
            }
        }
    }

    // Limpa a lista de espécies: remove nulos, textos vazios e repetidas
    // (ignorando maiúsculas/minúsculas), tirando espaços das pontas.
    // Ex.: ["Kinguio", " kinguio ", "", "Oscar"] -> ["Kinguio", "Oscar"]
    private List<String> limparEspecies(List<String> especies) {
        List<String> limpas = new ArrayList<>();
        if (especies == null) {
            return limpas;
        }
        for (String especie : especies) {
            if (especie == null || especie.isBlank()) {
                continue;
            }
            String texto = especie.trim();
            boolean repetida = false;
            for (String existente : limpas) {
                if (existente.equalsIgnoreCase(texto)) {
                    repetida = true;
                    break;
                }
            }
            if (!repetida) {
                limpas.add(texto);
            }
        }
        return limpas;
    }

    // Converte ENTIDADE (formato do banco) em DTO (formato do JSON do contrato).
    // Nunca devolvemos a entidade direto ao Angular: o DTO controla o que é exposto.
    private AquarioTanqueDTO paraDTO(AquarioTanque entidade) {
        AquarioTanqueDTO dto = new AquarioTanqueDTO();
        dto.setId(entidade.getId());
        dto.setNomeRecipiente(entidade.getNomeRecipiente());
        dto.setSetor(entidade.getSetor());
        // Cópia da lista: o DTO não fica preso à lista monitorada pelo Hibernate.
        dto.setEspecies(new ArrayList<>(entidade.getEspecies()));
        dto.setAtivo(entidade.isAtivo());
        return dto;
    }
}
