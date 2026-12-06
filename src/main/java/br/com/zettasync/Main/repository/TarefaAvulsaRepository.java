package br.com.zettasync.Main.repository;

import br.com.zettasync.Main.entity.TarefaAvulsa;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface TarefaAvulsaRepository extends JpaRepository<TarefaAvulsa, Long> {

    // Busca as tarefas de um dia específico, já ordenadas.
    // "WHERE data_prevista = ? ORDER BY concluida, id"
    List<TarefaAvulsa> findByDataPrevista(LocalDate dataPrevista, Sort ordenacao);
}