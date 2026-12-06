package br.com.zettasync.Main.controller;

import br.com.zettasync.Main.dto.TarefaAvulsaDTO;
import br.com.zettasync.Main.service.TarefaAvulsaService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

// Endpoints de tarefas avulsas. Só recebe e devolve; a lógica fica no service.
@RestController
@RequestMapping("/tarefas")
public class TarefaAvulsaController {

    private final TarefaAvulsaService service;

    public TarefaAvulsaController(TarefaAvulsaService service) {
        this.service = service;
    }

    // GET /tarefas?data=2026-12-04 (opcional; sem ele, usa hoje).
    @GetMapping
    public List<TarefaAvulsaDTO> listar(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return service.listarPorData(data);
    }

    // POST /tarefas: cria a tarefa e devolve 201 Created.
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TarefaAvulsaDTO criar(@RequestBody TarefaAvulsaDTO dto) {
        return service.criar(dto);
    }

    // PATCH /tarefas/{id}/concluir?usuario=Débora
    @PatchMapping("/{id}/concluir")
    public TarefaAvulsaDTO concluir(@PathVariable Long id, @RequestParam String usuario) {
        return service.concluir(id, usuario);
    }
}