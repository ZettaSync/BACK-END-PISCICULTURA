package br.com.zettasync.Main.repository;

import br.com.zettasync.Main.entity.RotinaDia;
import br.com.zettasync.Main.enums.DiaSemana;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RotinaDiaRepository extends JpaRepository<RotinaDia, Long> {

    // Cada dia tem uma única rotina.
    Optional<RotinaDia> findByDiaSemana(DiaSemana diaSemana);
}