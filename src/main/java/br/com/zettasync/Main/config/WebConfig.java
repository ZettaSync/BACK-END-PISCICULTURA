package br.com.zettasync.Main.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

// Liga o interceptor às rotas. Login e consulta de operadores ficam públicos.
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final SessaoInterceptor sessaoInterceptor;

    public WebConfig(SessaoInterceptor sessaoInterceptor) {
        this.sessaoInterceptor = sessaoInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(sessaoInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns("/auth/login", "/usuarios/**", "/error");
    }
}