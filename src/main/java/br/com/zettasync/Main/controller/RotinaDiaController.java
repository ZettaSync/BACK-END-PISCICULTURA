package br.com.zettasync.Main.controller;

import br.com.zettasync.Main.dto.RotinaDiaDTO;
import br.com.zettasync.Main.enums.DiaSemana;
import br.com.zettasync.Main.service.RotinaDiaService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// Endpoints do quadro de rotina.
@RestController
@RequestMapping("/rotina")
public class RotinaDiaController {

    private final RotinaDiaService service;

    public RotinaDiaController(RotinaDiaService service) {
        this.service = service;
    }

    // GET /rotina: os cinco dias, de SEG a SEX.
    @GetMapping
    public List<RotinaDiaDTO> listar() {
        return service.listar();
    }

    // PUT /rotina/SEG: troca as atividades de segunda-feira.
    // O Spring converte "SEG" no enum DiaSemana.SEG automaticamente.
    @PutMapping("/{diaSemana}")
    public RotinaDiaDTO atualizar(@PathVariable DiaSemana diaSemana,
                                  @RequestBody RotinaDiaDTO dto) {
        return service.atualizar(diaSemana, dto);
    }
}