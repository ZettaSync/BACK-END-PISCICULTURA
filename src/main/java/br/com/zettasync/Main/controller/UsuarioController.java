package br.com.zettasync.Main.controller;

import br.com.zettasync.Main.dto.UsuarioDTO;
import br.com.zettasync.Main.service.UsuarioService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import br.com.zettasync.Main.dto.CadastroUsuarioRequestDTO;
import br.com.zettasync.Main.dto.UsuarioCadastroResponseDTO;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

@RestController
//define o endereço base
@RequestMapping("/usuarios")
public class UsuarioController {

    private final UsuarioService service;

    // O Spring fornece o service para o controller usar
    public UsuarioController(UsuarioService service) {
        this.service = service;
    }

    // GET /usuarios?ativo=true
    @GetMapping
    public List<UsuarioDTO> listar(
            @RequestParam(name = "ativo", required = false) Boolean ativo) {
        return service.listar(ativo);
    }

    @PostMapping
    public ResponseEntity<UsuarioCadastroResponseDTO> cadastrar(
            @RequestBody CadastroUsuarioRequestDTO dto) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(service.criar(dto));
    }
}