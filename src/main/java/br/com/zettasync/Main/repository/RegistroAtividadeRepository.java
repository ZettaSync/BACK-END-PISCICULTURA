package br.com.zettasync.Main.repository;

import br.com.zettasync.Main.entity.RegistroAtividade;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RegistroAtividadeRepository extends JpaRepository<RegistroAtividade, Long> {
}