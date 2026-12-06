package br.com.zettasync.Main.dto;

/**
 * Um DTO é uma classe simples que serve só para carregar dados entre o Angular
 * e o back-end. Aqui ele representa o corpo (body) JSON do PATCH de observação:
 *     { "observacao": "Água turva no Aquário 3, filtro com problema" }
 */
public class AtualizarObservacaoDTO {

    // Texto da observação. Exemplo no LAO: "Peixe doente, separar no quarentenário".
    // Fica null se o Angular não enviar o campo no JSON. O Service trata isso
    // como erro 400, porque para LIMPAR a observação o front deve enviar "" (texto vazio).
    private String observacao;

    public AtualizarObservacaoDTO() {}

    public String getObservacao() { return observacao; }
    public void setObservacao(String observacao) { this.observacao = observacao; }
}
