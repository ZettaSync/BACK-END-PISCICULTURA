package br.com.zettasync.Main.controller;

import br.com.zettasync.Main.dto.LoginRequestDTO;
import br.com.zettasync.Main.dto.SessaoDTO;
import br.com.zettasync.Main.service.AutenticacaoService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

// Endpoints de autenticação: login, consulta da sessão atual e logout.
@RestController
@RequestMapping("/auth")
public class AutenticacaoController {

    private final AutenticacaoService service;

    public AutenticacaoController(AutenticacaoService service) {
        this.service = service;
    }

    // POST /auth/login: devolve o token que o front deve guardar e enviar nas próximas chamadas.
    @PostMapping("/login")
    public SessaoDTO login(@RequestBody LoginRequestDTO dto) {
        return service.login(dto);
    }

    // GET /auth/sessao: quem está logado agora.
    // required = false: sem header, o service lança 401 em vez de 400.
    @GetMapping("/sessao")
    public SessaoDTO sessao(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return service.sessaoAtual(authorization);
    }

    // POST /auth/logout: encerra a sessão. Devolve 204 No Content.
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        service.logout(authorization);
    }
}
