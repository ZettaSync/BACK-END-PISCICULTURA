package br.com.zettasync.Main.dto;

import java.util.List;

/**
 * DTO de ENTRADA para definir os responsáveis escalados da semana (RF-06).
 *
 * Corpo JSON esperado no PUT:
 *
 *     { "responsaveis": ["Débora", "João"] }
 *
 * Os nomes precisam existir na tabela de usuários e estar ativos. Essa checagem
 * é feita no Service, não aqui: o DTO só transporta os dados, sem regras.
 */
public class AtualizarResponsaveisDTO {

    // Lista de nomes. De propósito NÃO inicializamos com "new ArrayList<>()":
    // se o Angular esquecer de mandar o campo, queremos receber null e responder
    // erro 400. Com uma lista vazia por padrão, um esquecimento viraria
    // "apagar todos os responsáveis" sem ninguém perceber.
    private List<String> responsaveis;

    public AtualizarResponsaveisDTO() {}

    public List<String> getResponsaveis() { return responsaveis; }
    public void setResponsaveis(List<String> responsaveis) { this.responsaveis = responsaveis; }
}
