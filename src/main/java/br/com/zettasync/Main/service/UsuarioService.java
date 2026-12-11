package br.com.zettasync.Main.service;

import br.com.zettasync.Main.dto.UsuarioDTO;
import br.com.zettasync.Main.entity.Usuario;
import br.com.zettasync.Main.repository.UsuarioRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import br.com.zettasync.Main.dto.CadastroUsuarioRequestDTO;
import br.com.zettasync.Main.dto.UsuarioCadastroResponseDTO;
import br.com.zettasync.Main.exception.RequisicaoInvalidaException;
import org.springframework.beans.factory.annotation.Value;
import java.util.Locale;

import java.util.ArrayList;
import java.util.List;

@Service
public class UsuarioService {

    private final UsuarioRepository repository;
    private final String senhaEquipe;

    // O repository é responsável pelas consultas ao banco.
    public UsuarioService(
            UsuarioRepository repository,
            @Value("${app.equipe.senha}") String senhaEquipe) {
        this.repository = repository;
        this.senhaEquipe = senhaEquipe;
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

    @Transactional
    public UsuarioCadastroResponseDTO criar(CadastroUsuarioRequestDTO dto) {
        if (dto == null) {
            throw new RequisicaoInvalidaException("Os dados do cadastro são obrigatórios.");
        }
        if (dto.getNome() == null || dto.getNome().isBlank()) {
            throw new RequisicaoInvalidaException("O nome é obrigatório.");
        }
        if (dto.getCargo() == null || dto.getCargo().isBlank()) {
            throw new RequisicaoInvalidaException("O cargo é obrigatório.");
        }
        if (!senhaEquipe.equals(dto.getSenhaEquipe())) {
            throw new RequisicaoInvalidaException("Senha da equipe inválida.");
        }

        String nome = normalizarNome(dto.getNome());
        String chaveNome = nome.toLowerCase(Locale.ROOT);

        boolean nomeDuplicado = repository.findAll().stream()
                .anyMatch(usuario ->
                        normalizarNome(usuario.getNome())
                                .toLowerCase(Locale.ROOT)
                                .equals(chaveNome));

        if (nomeDuplicado) {
            throw new RequisicaoInvalidaException("Já existe um operador com esse nome.");
        }

        Usuario novo = new Usuario(nome);
        novo.setCargo(dto.getCargo().trim());

        Usuario salvo = repository.save(novo);

        UsuarioCadastroResponseDTO resposta = new UsuarioCadastroResponseDTO();
        resposta.setId(salvo.getId());
        resposta.setNome(salvo.getNome());
        resposta.setCargo(salvo.getCargo());
        return resposta;
    }

    private String normalizarNome(String nome) {
        return nome.trim().replaceAll("\\s+", " ");
    }

    private UsuarioDTO paraDTO(Usuario usuario) {
        UsuarioDTO dto = new UsuarioDTO();
        dto.setId(usuario.getId());
        dto.setNome(usuario.getNome());
        dto.setAtivo(usuario.isAtivo());
        return dto;
    }
}