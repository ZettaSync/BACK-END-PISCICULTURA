package br.com.zettasync.Main.controller;

import br.com.zettasync.Main.dto.AcaoRegistroDTO;
import br.com.zettasync.Main.dto.RegistroDiaDTO;
import br.com.zettasync.Main.service.RegistroAtividadeService;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/registros")
public class RegistroAtividadeController {

    private final RegistroAtividadeService service;

    // O Spring fornece o service para o controller
    public RegistroAtividadeController(RegistroAtividadeService service) {
        this.service = service;
    }

    // PATCH /registros/123/marcar
    // O ID vem da URL; tipo e usuarioId vêm no corpo JSON
    @PatchMapping("/{id}/marcar")
    public RegistroDiaDTO marcar(
            @PathVariable("id") Long id,
            @RequestBody AcaoRegistroDTO dto) {
        return service.marcar(id, dto);
    }

    // PATCH /registros/123/desfazer
    // Delega ao service a validação, alteração do estado e gravação do log
    @PatchMapping("/{id}/desfazer")
    public RegistroDiaDTO desfazer(
            @PathVariable("id") Long id,
            @RequestBody AcaoRegistroDTO dto) {
        return service.desfazer(id, dto);
    }
}