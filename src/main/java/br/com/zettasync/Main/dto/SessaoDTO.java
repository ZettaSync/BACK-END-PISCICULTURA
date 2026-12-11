package br.com.zettasync.Main.dto;

import java.time.LocalDateTime;

// Resposta do login e da consulta de sessão.
public record SessaoDTO(String token, Long usuarioId, String nome, String cargo, LocalDateTime expiraEm) {}