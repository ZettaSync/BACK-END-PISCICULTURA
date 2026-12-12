package br.com.zettasync.Main.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * DTO (Data Transfer Object) = o "formato do JSON" que trafega entre o Angular
 * e a API. Ele é separado da entidade para controlarmos exatamente o que é
 * enviado e recebido. Aqui o operador aparece como NOME (texto), e não como
 * objeto Usuario inteiro.
 *
 * BE-11: ganhou o campo "ativo" (contrato compartilhado com o front-end).
 * BE-14: "criadoPor" e "concluidaPor" são SOMENTE de resposta. Na criação e na
 * conclusão o servidor usa o operador da sessão e ignora esses campos se vierem no JSON.
 * Exemplo de JSON de uma tarefa do LAO:
 * {
 *   "id": 7, "titulo": "Trocar filtro do Oscar", "descricao": "Filtro externo",
 *   "dataPrevista": "2026-12-08", "criadoPor": "Débora", "responsavel": "Bolsista 1",
 *   "concluida": false, "concluidaPor": null, "horarioConclusao": null,
 *   "ativo": true
 * }
 */
public class TarefaAvulsaDTO {
    private Long id;
    private String titulo;
    private String descricao;
    private LocalDate dataPrevista;
    private String criadoPor;
    private String responsavel;
    private boolean concluida;
    private String concluidaPor;
    private LocalDateTime horarioConclusao;
    // BE-11: false = tarefa "excluída" (desativada). Começa como true.
    private boolean ativo = true;

    // Construtor vazio: o Spring (biblioteca Jackson) usa para montar o objeto a partir do JSON.
    public TarefaAvulsaDTO() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }
    public String getDescricao() { return descricao; }
    public void setDescricao(String descricao) { this.descricao = descricao; }
    public LocalDate getDataPrevista() { return dataPrevista; }
    public void setDataPrevista(LocalDate dataPrevista) { this.dataPrevista = dataPrevista; }
    public String getCriadoPor() { return criadoPor; }
    public void setCriadoPor(String criadoPor) { this.criadoPor = criadoPor; }
    public String getResponsavel() { return responsavel; }
    public void setResponsavel(String responsavel) { this.responsavel = responsavel; }
    public boolean isConcluida() { return concluida; }
    public void setConcluida(boolean concluida) { this.concluida = concluida; }
    public String getConcluidaPor() { return concluidaPor; }
    public void setConcluidaPor(String concluidaPor) { this.concluidaPor = concluidaPor; }
    public LocalDateTime getHorarioConclusao() { return horarioConclusao; }
    public void setHorarioConclusao(LocalDateTime horarioConclusao) { this.horarioConclusao = horarioConclusao; }
    public boolean isAtivo() { return ativo; }
    public void setAtivo(boolean ativo) { this.ativo = ativo; }
}
