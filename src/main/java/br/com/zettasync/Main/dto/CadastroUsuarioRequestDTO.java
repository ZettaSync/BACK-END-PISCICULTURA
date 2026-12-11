package br.com.zettasync.Main.dto;

public class CadastroUsuarioRequestDTO {
    private String nome;
    private String cargo;
    private String senhaEquipe;

    public CadastroUsuarioRequestDTO() {}

    public String getNome() {return nome;}
    public void setNome(String nome) {this.nome = nome;}
    public String getCargo() {return cargo;}
    public void setCargo(String cargo) {this.cargo = cargo;}
    public String getSenhaEquipe() {return senhaEquipe;}
    public void setSenhaEquipe(String senhaEquipe) {this.senhaEquipe = senhaEquipe;}
}