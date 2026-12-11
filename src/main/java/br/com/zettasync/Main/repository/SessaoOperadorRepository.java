package br.com.zettasync.Main.repository;

import br.com.zettasync.Main.entity.SessaoOperador;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SessaoOperadorRepository extends JpaRepository<SessaoOperador, Long> {

    // Busca a sessão pelo token enviado no header.
    Optional<SessaoOperador> findByToken(String token);
}