package br.com.zettasync.Main.config;

import br.com.zettasync.Main.service.AutenticacaoService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

// Roda antes de cada rota protegida. Se o token não for válido, lança 401 e a rota não executa.
@Component
public class SessaoInterceptor implements HandlerInterceptor {

    private final AutenticacaoService service;

    public SessaoInterceptor(AutenticacaoService service) {
        this.service = service;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // Pré-verificação do navegador (CORS) não carrega token.
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        service.validar(request.getHeader("Authorization"));
        return true;
    }
}