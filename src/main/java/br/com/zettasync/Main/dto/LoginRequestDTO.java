package br.com.zettasync.Main.dto;

// Corpo do POST /auth/login.
public record LoginRequestDTO(String nome, String senhaEquipe) {}