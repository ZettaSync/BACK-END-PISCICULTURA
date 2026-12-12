package br.com.zettasync.Main.controller;

import br.com.zettasync.Main.config.SessaoInterceptor;
import br.com.zettasync.Main.dto.AtualizarStatusDTO;
import br.com.zettasync.Main.dto.TarefaAvulsaDTO;
import br.com.zettasync.Main.service.TarefaAvulsaService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Controller = a "porta de entrada" da API para as tarefas avulsas.
 * Ele só recebe o pedido HTTP, chama o Service e devolve a resposta em JSON.
 * NÃO tem regra de negócio: quem valida e decide é o Service.
 *
 * @RestController = "esta classe atende requisições web e o que os métodos
 * devolverem é convertido em JSON automaticamente".
 * @RequestMapping("/tarefas") = endereço base: todas as rotas abaixo começam em /tarefas.
 */
@RestController
@RequestMapping("/tarefas")
public class TarefaAvulsaController {

    // O Service que faz o trabalho de verdade ("final" = não troca depois de criado).
    private final TarefaAvulsaService service;

    // Injeção de dependência: o Spring cria o Service e o entrega aqui.
    public TarefaAvulsaController(TarefaAvulsaService service) {
        this.service = service;
    }

    // GET /tarefas?data=2026-12-08 (opcional; sem ele, usa hoje).
    // Só devolve tarefas ATIVAS. @RequestParam pega o que vem depois do "?" na URL.
    // @DateTimeFormat diz que a data chega no formato ISO (ano-mês-dia).
    @GetMapping
    public List<TarefaAvulsaDTO> listar(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return service.listarPorData(data);
    }

    // POST /tarefas: cria a tarefa e devolve 201 Created.
    // @RequestBody pega o JSON do corpo e converte em TarefaAvulsaDTO.
    // BE-14: @RequestAttribute pega o id do operador LOGADO, anotado pelo
    // SessaoInterceptor após validar o token. É ele o "criadoPor" da tarefa;
    // o "criadoPor" do JSON é ignorado.
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TarefaAvulsaDTO criar(
            @RequestAttribute(SessaoInterceptor.ATRIBUTO_OPERADOR_ID) Long operadorId,
            @RequestBody TarefaAvulsaDTO dto) {
        return service.criar(operadorId, dto);
    }

    // BE-11: PUT /tarefas/7
    // PUT = substitui os dados editáveis (titulo, descricao, dataPrevista, responsavel).
    // @PathVariable pega o pedaço da URL entre chaves: em /tarefas/7, id vale 7.
    @PutMapping("/{id}")
    public TarefaAvulsaDTO atualizar(@PathVariable("id") Long id,
                                     @RequestBody TarefaAvulsaDTO dto) {
        return service.atualizar(id, dto);
    }

    // BE-11: PATCH /tarefas/7/status   corpo: { "ativo": false }
    // PATCH = altera só UMA parte do recurso (aqui, apenas o "ativo").
    // false = "exclui" (desativa, sem apagar do banco); true = reativa.
    // Reaproveitamos o AtualizarStatusDTO, o mesmo usado nos aquários/tanques.
    @PatchMapping("/{id}/status")
    public TarefaAvulsaDTO alterarStatus(@PathVariable("id") Long id,
                                         @RequestBody AtualizarStatusDTO dto) {
        return service.alterarStatus(id, dto.getAtivo());
    }

    // PATCH /tarefas/7/concluir   (sem corpo e sem parâmetros)
    // BE-14: quem concluiu é o operador LOGADO (vem da sessão). O antigo
    // "?usuario=Débora" não é mais necessário; se o front ainda enviar, é ignorado.
    @PatchMapping("/{id}/concluir")
    public TarefaAvulsaDTO concluir(
            @PathVariable("id") Long id,
            @RequestAttribute(SessaoInterceptor.ATRIBUTO_OPERADOR_ID) Long operadorId) {
        return service.concluir(id, operadorId);
    }
}
