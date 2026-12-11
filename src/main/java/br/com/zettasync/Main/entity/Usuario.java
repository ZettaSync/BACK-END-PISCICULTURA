package br.com.zettasync.Main.entity;

import jakarta.persistence.*;

/** Operador do laboratório (Débora, bolsistas, docentes). Não é autenticação, apenas identificação leve (RNF-03). */
@Entity
@Table(name = "usuario")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(length = 120)
    private String cargo;

    @Column(nullable = false)
    private boolean ativo = true;

    public Usuario() {}

    public Usuario(String nome) { this.nome = nome; }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public boolean isAtivo() { return ativo; }
    public void setAtivo(boolean ativo) { this.ativo = ativo; }
    public String getCargo() {return cargo;}
    public void setCargo(String cargo) {this.cargo = cargo;}
}
