package br.com.zettasync.Main.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Tarefa diária criada na hora por qualquer membro (RF-05).
 *
 * ENTIDADE = uma classe Java que representa uma TABELA do banco de dados.
 * Cada objeto desta classe é uma linha da tabela "tarefa_avulsa".
 * Exemplo no LAO: "Trocar filtro do aquário do Oscar" é UMA linha da tabela.
 *
 * BE-11: ganhou o campo "ativo". Em vez de apagar a tarefa do banco, nós a
 * "desativamos" (ativo = false). Assim o registro continua existindo, só não
 * aparece mais na lista do dia. Isso segue a regra do projeto de nunca apagar.
 */
// @Entity = avisa ao Hibernate (a ferramenta que conversa com o banco):
// "esta classe vira uma tabela".
@Entity
// @Table = define o nome da tabela no banco.
@Table(name = "tarefa_avulsa")
public class TarefaAvulsa {

    // @Id = este campo é a chave primária (o número que identifica cada linha).
    @Id
    // @GeneratedValue(IDENTITY) = o próprio banco gera o número (1, 2, 3...).
    // Por isso nunca preenchemos o id na hora de criar uma tarefa.
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // @Column configura a coluna. nullable = false: o banco recusa valor vazio.
    // length = 200: no máximo 200 caracteres.
    @Column(nullable = false, length = 200)
    private String titulo;

    // Sem "nullable = false": a descrição é opcional.
    @Column(length = 1000)
    private String descricao;

    // name = "data_prevista": nome da coluna no banco (o atributo Java é dataPrevista).
    @Column(name = "data_prevista", nullable = false)
    private LocalDate dataPrevista;

    // @ManyToOne = MUITAS tarefas podem ter UM mesmo criador (relação "muitos para um").
    // fetch = LAZY: só busca o Usuario no banco quando alguém realmente lê o criador.
    // optional = false: toda tarefa PRECISA ter um criador.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    // @JoinColumn = nome da coluna que guarda o id do usuário (chave estrangeira).
    @JoinColumn(name = "criado_por_id", nullable = false)
    private Usuario criadoPor;

    // Responsável é opcional: pode ficar vazio (null).
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "responsavel_id")
    private Usuario responsavel;

    // Começa como false (pendente). Vira true quando alguém conclui.
    @Column(nullable = false)
    private boolean concluida = false;

    // Quem concluiu a tarefa (preenchido só na conclusão).
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "concluida_por_id")
    private Usuario concluidaPor;

    // Data e hora exatas em que a tarefa foi concluída.
    @Column(name = "horario_conclusao")
    private LocalDateTime horarioConclusao;

    // BE-11: true = tarefa visível; false = tarefa "excluída" (desativada).
    // columnDefinition define como o banco cria a coluna. O "default true" é
    // ESSENCIAL: como a tabela já tem tarefas gravadas, o PostgreSQL precisa de um
    // valor padrão para preencher as linhas antigas. Sem ele, o Hibernate
    // (ddl-auto=update) falharia ao tentar adicionar uma coluna "not null".
    @Column(nullable = false, columnDefinition = "boolean not null default true")
    private boolean ativo = true;

    // Construtor vazio: o Hibernate exige para conseguir criar objetos lidos do banco.
    public TarefaAvulsa() {}

    // Regra da entidade: marcar como concluída guarda quem fez e quando.
    public void concluir(Usuario usuario) {
        this.concluida = true;
        this.concluidaPor = usuario;
        this.horarioConclusao = LocalDateTime.now();
    }

    // Getters e setters escritos à mão (o projeto não usa Lombok).
    // Getter = método para LER um campo. Setter = método para ALTERAR um campo.
    // Para campos boolean, o padrão do Java é "isNome" no lugar de "getNome".
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }
    public String getDescricao() { return descricao; }
    public void setDescricao(String descricao) { this.descricao = descricao; }
    public LocalDate getDataPrevista() { return dataPrevista; }
    public void setDataPrevista(LocalDate dataPrevista) { this.dataPrevista = dataPrevista; }
    public Usuario getCriadoPor() { return criadoPor; }
    public void setCriadoPor(Usuario criadoPor) { this.criadoPor = criadoPor; }
    public Usuario getResponsavel() { return responsavel; }
    public void setResponsavel(Usuario responsavel) { this.responsavel = responsavel; }
    public boolean isConcluida() { return concluida; }
    public void setConcluida(boolean concluida) { this.concluida = concluida; }
    public Usuario getConcluidaPor() { return concluidaPor; }
    public void setConcluidaPor(Usuario concluidaPor) { this.concluidaPor = concluidaPor; }
    public LocalDateTime getHorarioConclusao() { return horarioConclusao; }
    public void setHorarioConclusao(LocalDateTime horarioConclusao) { this.horarioConclusao = horarioConclusao; }
    public boolean isAtivo() { return ativo; }
    public void setAtivo(boolean ativo) { this.ativo = ativo; }
}
