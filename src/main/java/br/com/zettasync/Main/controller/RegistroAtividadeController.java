package br.com.zettasync.Main.controller;

import br.com.zettasync.Main.config.SessaoInterceptor;
import br.com.zettasync.Main.dto.AcaoRegistroDTO;
import br.com.zettasync.Main.dto.RegistroDiaDTO;
import br.com.zettasync.Main.service.RegistroAtividadeService;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller = a "porta de entrada" da API para marcar/desfazer L e TPA.
 * Só recebe o pedido HTTP, chama o Service e devolve o JSON. Sem regra de negócio.
 *
 * @RestController = "esta classe atende requisições web e o que os métodos
 * devolverem é convertido em JSON automaticamente".
 * @RequestMapping("/registros") = todas as rotas abaixo começam em /registros.
 */
@RestController
@RequestMapping("/registros")
public class RegistroAtividadeController {

    private final RegistroAtividadeService service;

    // Injeção de dependência: o Spring fornece o service para o controller.
    public RegistroAtividadeController(RegistroAtividadeService service) {
        this.service = service;
    }

    // PATCH /registros/123/marcar   corpo: { "tipo": "LIMPEZA" }
    // @PathVariable pega o 123 da URL.
    // @RequestAttribute (BE-14) pega o id do operador LOGADO, anotado pelo
    // SessaoInterceptor depois de validar o token. Não vem do JSON, então o
    // cliente não consegue escolher "em nome de quem" a ação será registrada.
    // @RequestBody pega o JSON do corpo e converte em AcaoRegistroDTO.
    @PatchMapping("/{id}/marcar")
    public RegistroDiaDTO marcar(
            @PathVariable("id") Long id,
            @RequestAttribute(SessaoInterceptor.ATRIBUTO_OPERADOR_ID) Long operadorId,
            @RequestBody AcaoRegistroDTO dto) {
        return service.marcar(id, operadorId, dto);
    }

    // PATCH /registros/123/desfazer   corpo: { "tipo": "LIMPEZA" }
    // Delega ao service a validação, a alteração do estado e a gravação do log.
    @PatchMapping("/{id}/desfazer")
    public RegistroDiaDTO desfazer(
            @PathVariable("id") Long id,
            @RequestAttribute(SessaoInterceptor.ATRIBUTO_OPERADOR_ID) Long operadorId,
            @RequestBody AcaoRegistroDTO dto) {
        return service.desfazer(id, operadorId, dto);
    }
}
