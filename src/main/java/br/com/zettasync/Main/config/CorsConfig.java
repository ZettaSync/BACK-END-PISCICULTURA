
package br.com.zettasync.Main.config;


import org.springframework.context.annotation.Configuration;

import org.springframework.web.servlet.config.annotation.CorsRegistry;

import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

// Indica ao Spring que esta classe contém configurações da aplicação.
@Configuration

// Implementa WebMvcConfigurer para permitir personalizar as configurações do Spring
public class CorsConfig implements WebMvcConfigurer {



    @Override
    public void addCorsMappings(CorsRegistry registry) {

        // Aplica as regras de CORS a todas as rotas do backend.
        // O /** representa todas as rotas da API.
        registry.addMapping("/**")

                // Define quais origens podem se comunicar com o backend.
                .allowedOriginPatterns("http://localhost:*", "https://*.vercel.app")

                // Define quais métodos HTTP são permitidos nas requisições.
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")

                // Permite o envio de qualquer cabeçalho HTTP,
                .allowedHeaders("*");
    }
}
