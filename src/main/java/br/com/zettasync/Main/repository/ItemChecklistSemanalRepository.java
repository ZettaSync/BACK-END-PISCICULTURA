package br.com.zettasync.Main.repository;

import br.com.zettasync.Main.entity.ItemChecklistSemanal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

// Repository = classe que conversa com o banco de dados.
// ItemChecklistSemanal = uma "linha da planilha": um aquário dentro de uma semana.
// Ex.: "Aquário 3 na semana de 07/12". Cada aquário aparece em várias semanas,
// então ele pode ter vários itens (um por semana).
public interface ItemChecklistSemanalRepository extends JpaRepository<ItemChecklistSemanal, Long> {

    // "Derived query" (consulta derivada): o Spring lê o NOME do método e monta o SQL sozinho.
    //   findBy              -> busque
    //   AquarioTanque + Id  -> onde o campo aquarioTanque (da entidade) tem este id
    // Resultado: todos os itens (de todas as semanas) de um aquário.
    List<ItemChecklistSemanal> findByAquarioTanqueId(Long aquarioTanqueId);
}
