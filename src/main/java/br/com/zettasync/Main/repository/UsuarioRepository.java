package br.com.zettasync.Main.repository;

import br.com.zettasync.Main.entity.Usuario;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    List<Usuario> findByAtivo(boolean ativo, Sort ordenacao);
}