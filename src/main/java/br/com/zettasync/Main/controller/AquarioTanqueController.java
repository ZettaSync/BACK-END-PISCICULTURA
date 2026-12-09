package br.com.zettasync.Main.controller;

import br.com.zettasync.Main.dto.AquarioTanqueDTO;
import br.com.zettasync.Main.dto.AtualizarStatusDTO;
import br.com.zettasync.Main.service.AquarioTanqueService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// @RestController = esta classe recebe requisições HTTP e responde em JSON.
// O Spring converte os objetos Java (DTOs) em JSON e vice-versa automaticamente.
// O controller NÃO tem regra de negócio: só recebe o pedido, chama o service
// e devolve a resposta.
@RestController
// @RequestMapping define o endereço base. Todos os métodos abaixo começam em
@RequestMapping("/aquarios-tanques")
public class AquarioTanqueController {

    private final AquarioTanqueService service;

    // Injeção de dependência: o Spring entrega o service pronto aqui.
    public AquarioTanqueController(AquarioTanqueService service) {
        this.service = service;
    }

    // GET /aquarios-tanques
    @GetMapping
    public List<AquarioTanqueDTO> listar(
            @RequestParam(name = "ativo", required = false) Boolean ativo,
            @RequestParam(name = "setor", required = false) String setor) {
        return service.listar(ativo, setor);
    }

    // GET /aquarios-tanques/5
    @GetMapping("/{id}")
    public AquarioTanqueDTO buscarPorId(@PathVariable("id") Long id) {
        return service.buscarPorId(id);
    }

    // POST /aquarios-tanques
    // @RequestBody pega o JSON do corpo da requisição e converte em AquarioTanqueDTO.
    // Responde 201 (Created), o código HTTP correto quando algo novo é criado.
    @PostMapping
    public ResponseEntity<AquarioTanqueDTO> criar(@RequestBody AquarioTanqueDTO dto) {
        AquarioTanqueDTO criado = service.criar(dto);
        return ResponseEntity.status(HttpStatus.CREATED).body(criado);
    }

    // PUT /aquarios-tanques/5
    // PUT = substitui os dados editáveis (nome, setor, espécies) do recurso.
    @PutMapping("/{id}")
    public AquarioTanqueDTO atualizar(@PathVariable("id") Long id,
                                      @RequestBody AquarioTanqueDTO dto) {
        return service.atualizar(id, dto);
    }

    // PATCH /aquarios-tanques/5/status   corpo: { "ativo": false }
    // PATCH = altera só UMA parte do recurso (aqui, apenas o "ativo").
    @PatchMapping("/{id}/status")
    public AquarioTanqueDTO alterarStatus(@PathVariable("id") Long id,
                                          @RequestBody AtualizarStatusDTO dto) {
        return service.alterarStatus(id, dto.getAtivo());
    }

    // DELETE /aquarios-tanques/5
    // DELETE = apaga o recurso de verdade. NÃO tem corpo (body) na requisição.
    // Remove o aquário E todo o histórico dele (irreversível).
    // Responde 204 (No Content): "deu certo e não há nada para devolver",
    // o código padrão para DELETE bem-sucedido. Se o id não existir, o service
    // lança RecursoNaoEncontradoException e o ApiExceptionHandler responde 404.
    // ResponseEntity<Void> = resposta sem corpo.
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable("id") Long id) {
        service.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
