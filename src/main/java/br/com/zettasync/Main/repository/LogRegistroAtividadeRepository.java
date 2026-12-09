package br.com.zettasync.Main.repository;

import br.com.zettasync.Main.entity.LogRegistroAtividade;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LogRegistroAtividadeRepository extends JpaRepository<LogRegistroAtividade, Long> {

    // @Query = escrevemos a consulta à mão, em JPQL (parecida com SQL, mas usa os
    // NOMES DAS CLASSES e dos ATRIBUTOS Java, não os nomes de tabelas e colunas).
    //
    // @Modifying = avisa o Spring que esta consulta ALTERA dados (aqui, apaga).
    //   Sem isso, o Spring acharia que é um SELECT e daria erro.
    // flushAutomatically = true: antes de apagar, o Spring envia ao banco qualquer
    //   mudança pendente, para o delete enxergar tudo atualizado.
    //
    // Por que precisamos disso? O log aponta para o registro (chave estrangeira).
    // Se tentarmos apagar o registro com o log ainda existindo, o PostgreSQL recusa.
    // Então o log tem que ser apagado PRIMEIRO.
    //
    // Lendo de dentro para fora (subconsultas):
    //   1) pega os itens do aquário (i.aquarioTanque.id = :aquarioId)
    //   2) pega os registros (células SEG–SEX) desses itens
    //   3) apaga os logs desses registros
    // Retorna quantos logs foram apagados.
    @Modifying(flushAutomatically = true)
    @Query("delete from LogRegistroAtividade l "
            + "where l.registro.id in ("
            + "  select r.id from RegistroAtividade r "
            + "  where r.item.id in ("
            + "    select i.id from ItemChecklistSemanal i "
            + "    where i.aquarioTanque.id = :aquarioId))")
    int apagarPorAquarioId(@Param("aquarioId") Long aquarioId);
}
