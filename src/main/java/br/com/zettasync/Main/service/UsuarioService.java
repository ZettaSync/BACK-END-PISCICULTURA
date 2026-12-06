package br.com.zettasync.Main.service;

import br.com.zettasync.Main.dto.UsuarioDTO;
import br.com.zettasync.Main.entity.Usuario;
import br.com.zettasync.Main.repository.UsuarioRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class UsuarioService {

    private final UsuarioRepository repository;

    // O repository é responsável pelas consultas ao banco.
    public UsuarioService(UsuarioRepository repository) {
        this.repository = repository;
    }

    // Consulta usuários e prepara a resposta da API sem alterar dados.
    @Transactional(readOnly = true)
    public List<UsuarioDTO> listar(Boolean ativo) {
        // Mantém a lista em ordem alfabética pelo nome.
        Sort ordenacao = Sort.by("nome");

        List<Usuario> encontrados;
        if (ativo == null) {
            // retorna usuarios ativos e inativos
            encontrados = repository.findAll(ordenacao);
        } else {
            // retorna somente usuários ativos
            encontrados = repository.findByAtivo(ativo, ordenacao);
        }

        // Converte as entidades do banco para DTOs enviados como JSON
        List<UsuarioDTO> resposta = new ArrayList<>();
        for (Usuario usuario : encontrados) {
            resposta.add(paraDTO(usuario));
        }

        return resposta;
    }

    private UsuarioDTO paraDTO(Usuario usuario) {
        UsuarioDTO dto = new UsuarioDTO();
        dto.setId(usuario.getId());
        dto.setNome(usuario.getNome());
        dto.setAtivo(usuario.isAtivo());
        return dto;
    }
}