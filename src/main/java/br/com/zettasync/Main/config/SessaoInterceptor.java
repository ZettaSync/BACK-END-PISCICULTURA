package br.com.zettasync.Main.config;

import br.com.zettasync.Main.service.AutenticacaoService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * INTERCEPTOR = um "porteiro" que roda ANTES de cada rota protegida.
 * Se o token (a "pulseira" que o operador recebeu no login) não for válido,
 * a exceção devolve 401 e a rota nem chega a executar.
 *
 * BE-14: além de barrar quem não está logado, o porteiro agora também ANOTA
 * quem é o operador logado (o id dele) na própria requisição. Assim, o
 * Controller e o Service sabem "quem está agindo" sem confiar em nenhum nome
 * que venha escrito no corpo do JSON.
 *
 * Exemplo no LAO: a Débora faz login, recebe um token e marca a Limpeza do
 * aquário do Oscar. O porteiro lê o token, descobre que é a Débora (id 1) e
 * anota "operadorId = 1". Mesmo que alguém envie no JSON "usuarioId": 2, o
 * sistema usa o 1, porque é o que o servidor descobriu pela sessão.
 */
// @Component = o Spring cria UMA instância desta classe sozinho (um "bean")
// e a deixa disponível para ser ligada às rotas (ver WebConfig).
@Component
public class SessaoInterceptor implements HandlerInterceptor {

    /**
     * Nome da "etiqueta" onde o id do operador fica guardado na requisição.
     * É uma constante (static final): o valor nunca muda e é compartilhado.
     * Os Controllers usam este mesmo nome para ler o id, evitando erro de digitação.
     *
     * Por que é seguro? Atributos de requisição vivem só dentro do servidor:
     * o cliente (Angular/Insomnia) NÃO consegue criá-los por headers ou JSON.
     */
    public static final String ATRIBUTO_OPERADOR_ID = "operadorId";

    // O service que sabe validar tokens (BE-13). "final" = não troca depois de criado.
    private final AutenticacaoService service;

    // Injeção de dependência: o Spring entrega o AutenticacaoService pronto.
    public SessaoInterceptor(AutenticacaoService service) {
        this.service = service;
    }

    // preHandle = método chamado antes da rota. Devolver true = "pode seguir".
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // Pré-verificação do navegador (CORS, método OPTIONS) não carrega token.
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        // Valida o header "Authorization: Bearer <token>". Se for inválido ou
        // expirado, o service lança 401 e o código abaixo nem executa.
        Long operadorId = service.validarEObterOperadorId(request.getHeader("Authorization"));

        // BE-14: guarda o id do operador logado na requisição, para o Controller ler.
        request.setAttribute(ATRIBUTO_OPERADOR_ID, operadorId);
        return true;
    }
}
