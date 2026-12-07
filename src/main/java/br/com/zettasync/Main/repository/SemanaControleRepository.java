package br.com.zettasync.Main.repository;

import br.com.zettasync.Main.entity.SemanaControle;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;
import java.util.List;

public interface SemanaControleRepository extends JpaRepository<SemanaControle, Long> {

    // Busca a semana que começa em determinada segunda-feira.
    Optional<SemanaControle> findByDataInicio(LocalDate dataInicio);

    //busca todas as semanas ordenadas pela data de início
    List<SemanaControle> findAllByOrderByDataInicioDesc();
}