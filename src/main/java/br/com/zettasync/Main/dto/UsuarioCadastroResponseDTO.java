package br.com.zettasync.Main.dto;

public class UsuarioCadastroResponseDTO {
    private Long id;
    private String nome;
    private String cargo;

    public UsuarioCadastroResponseDTO() {}

    public Long getId() {return id;}
    public void setId(Long id) {this.id = id;}
    public String getNome() {return nome;}
    public void setNome(String nome) {this.nome = nome;}
    public String getCargo() {return cargo;}
    public void setCargo(String cargo) {this.cargo = cargo;}
}