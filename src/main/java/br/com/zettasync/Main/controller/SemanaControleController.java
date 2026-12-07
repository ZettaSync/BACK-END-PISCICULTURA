package br.com.zettasync.Main.controller;

import br.com.zettasync.Main.dto.AtualizarObservacaoDTO;
import br.com.zettasync.Main.dto.AtualizarResponsaveisDTO;
import br.com.zettasync.Main.dto.ItemChecklistSemanalDTO;
import br.com.zettasync.Main.dto.SemanaControleDTO;
import br.com.zettasync.Main.service.SemanaControleService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.ResponseEntity;
import java.util.List;

/**
 * Controller = a "porta de entrada" da API. Ele recebe as requisições HTTP do
 * Angular, entrega o trabalho para o Service e devolve a resposta em JSON.
 * Ele NÃO tem regras de negócio: quem decide e valida é o Service.
 *
 * @RestController diz ao Spring: "esta classe atende requisições web e o que
 * os métodos devolverem deve ser convertido em JSON automaticamente".
 */
@RestController
public class SemanaControleController {

    // O Service que faz o trabalho de verdade. "final" = não troca depois de criado.
    private final SemanaControleService service;

    // Injeção de dependência: o Spring enxerga este construtor, cria o Service
    // sozinho e o entrega aqui. Você nunca precisa escrever "new SemanaControleService()".
    public SemanaControleController(SemanaControleService service) {
        this.service = service;
    }

    // @GetMapping = "responda requisições HTTP GET neste endereço".
    @GetMapping("/semanas/atual")
    public SemanaControleDTO semanaAtual() {
        try {
            return service.obterOuCriarSemanaAtual();
        } catch (DataIntegrityViolationException e) {
            // Outra requisição criou a semana ao mesmo tempo (constraint unique em dataInicio).
            // A transação anterior já foi desfeita, então a nova tentativa encontra a semana criada.
            return service.obterOuCriarSemanaAtual();
        }
    }

    @GetMapping("/semanas")
    public ResponseEntity<List<SemanaControleDTO>> listarSemanas() {
        return ResponseEntity.ok(service.listarSemanas());
    }

    // ---------------- BE-08: Observações e Responsáveis ----------------

    /**
     * Atualiza a observação de UM aquário/tanque dentro de UMA semana.
     * Exemplo no LAO: PATCH /semanas/1/itens/3/observacao
     *                 corpo: { "observacao": "Água turva, trocar filtro" }
     *
     * @PatchMapping = responde ao método HTTP PATCH, usado para alterar só PARTE
     * de um recurso (aqui, apenas a observação; o resto da linha fica intacto).
     *
     * @PathVariable = pega um pedaço da URL (o que está entre chaves) e entrega
     * como parâmetro do método. Em "/semanas/1/...", semanaId vale 1.
     * Escrevemos o nome entre parênteses para não depender de configuração do compilador.
     */
    @PatchMapping("/semanas/{semanaId}/itens/{aquarioTanqueId}/observacao")
    public ItemChecklistSemanalDTO atualizarObservacao(
            @PathVariable("semanaId") Long semanaId,
            @PathVariable("aquarioTanqueId") Long aquarioTanqueId,
            @RequestBody AtualizarObservacaoDTO corpo) {
        return service.atualizarObservacao(semanaId, aquarioTanqueId, corpo);
    }

    @PutMapping("/semanas/{semanaId}/responsaveis")
    public SemanaControleDTO definirResponsaveis(
            @PathVariable("semanaId") Long semanaId,
            @RequestBody AtualizarResponsaveisDTO corpo) {
        return service.definirResponsaveis(semanaId, corpo);
    }
}
