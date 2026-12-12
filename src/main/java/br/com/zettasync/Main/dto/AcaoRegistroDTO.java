package br.com.zettasync.Main.dto;

import br.com.zettasync.Main.enums.TipoAtividade;

/**
 * DTO (Data Transfer Object) = o "formato do JSON" que o Angular envia para a API.
 * Este é o corpo de PATCH /registros/{id}/marcar e PATCH /registros/{id}/desfazer.
 *
 * BE-14: o campo "usuarioId" foi REMOVIDO. Quem marcou ou desfez agora vem da
 * sessão (token do login), e não do que o front escreve no JSON. Assim ninguém
 * consegue registrar uma limpeza "em nome" de outra pessoa.
 *
 * Exemplo de JSON (só o tipo): { "tipo": "LIMPEZA" }   ou   { "tipo": "TPA" }
 *
 * Compatibilidade: se o front antigo ainda mandar "usuarioId", não dá erro.
 * O Spring Boot ignora campos desconhecidos no JSON, e o servidor nunca usa esse valor.
 */
public class AcaoRegistroDTO {

    // Qual atividade: LIMPEZA (L) ou TPA (Troca Parcial de Água).
    private TipoAtividade tipo;

    // Construtor vazio: a biblioteca Jackson usa para montar o objeto a partir do JSON.
    public AcaoRegistroDTO() {}

    // Getter = método para LER o campo. Setter = método para ALTERAR o campo.
    public TipoAtividade getTipo() { return tipo; }
    public void setTipo(TipoAtividade tipo) { this.tipo = tipo; }
}
