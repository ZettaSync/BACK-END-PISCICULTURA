package br.com.zettasync.Main.repository;

import br.com.zettasync.Main.entity.TarefaAvulsa;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

/**
 * Repository = a camada que conversa com o banco. Estendendo JpaRepository,
 * ganhamos de graça métodos prontos como save(), findById() e findAll().
 * Não escrevemos SQL: o Spring Data entende o NOME do método e monta a consulta.
 */
public interface TarefaAvulsaRepository extends JpaRepository<TarefaAvulsa, Long> {

    // BE-11: busca as tarefas de um dia que estão ATIVAS (não "excluídas").
    // Como o Spring lê o nome do método:
    //   findBy          -> "busque por..."
    //   DataPrevista    -> filtro: data_prevista = ?   (o parâmetro dataPrevista)
    //   And             -> "e também"
    //   AtivoTrue       -> filtro: ativo = true        (não precisa de parâmetro)
    // SQL equivalente: WHERE data_prevista = ? AND ativo = true ORDER BY ...
    // O parâmetro Sort define a ordenação (ex.: pendentes primeiro, depois por id).
    List<TarefaAvulsa> findByDataPrevistaAndAtivoTrue(LocalDate dataPrevista, Sort ordenacao);
}
