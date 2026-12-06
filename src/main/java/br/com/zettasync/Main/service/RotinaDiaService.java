package br.com.zettasync.Main.service;

import br.com.zettasync.Main.dto.RotinaDiaDTO;
import br.com.zettasync.Main.entity.RotinaDia;
import br.com.zettasync.Main.enums.DiaSemana;
import br.com.zettasync.Main.exception.RecursoNaoEncontradoException;
import br.com.zettasync.Main.exception.RequisicaoInvalidaException;
import br.com.zettasync.Main.repository.RotinaDiaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// Regras do quadro de rotina (RF-08): ler a escala e editar as atividades de cada dia.
@Service
public class RotinaDiaService {

    private static final int MAX_ATIVIDADE = 300;

    private final RotinaDiaRepository rotinaRepository;

    public RotinaDiaService(RotinaDiaRepository rotinaRepository) {
        this.rotinaRepository = rotinaRepository;
    }

    // Devolve os dias na ordem SEG -> SEX.
    // A ordenação é feita em Java, porque o banco ordenaria pelo texto (QUA, QUI, SEG...).
    @Transactional(readOnly = true)
    public List<RotinaDiaDTO> listar() {
        List<RotinaDia> rotinas = new ArrayList<>(rotinaRepository.findAll());
        rotinas.sort(Comparator.comparing(RotinaDia::getDiaSemana));

        List<RotinaDiaDTO> resposta = new ArrayList<>();
        for (RotinaDia r : rotinas) {
            resposta.add(paraDTO(r));
        }
        return resposta;
    }

    // Substitui as atividades de um dia. Não cria dias novos: o quadro tem sempre 5 linhas,
    // criadas pelo SeedInicial.
    @Transactional
    public RotinaDiaDTO atualizar(DiaSemana dia, RotinaDiaDTO dto) {
        RotinaDia rotina = rotinaRepository.findByDiaSemana(dia)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Rotina de " + dia + " não encontrada."));

        List<String> atividades = limparAtividades(dto.getAtividades());
        if (atividades.isEmpty()) {
            throw new RequisicaoInvalidaException("Informe pelo menos uma atividade para o dia.");
        }

        // clear() + addAll() altera a mesma lista que o Hibernate monitora.
        rotina.getAtividades().clear();
        rotina.getAtividades().addAll(atividades);

        return paraDTO(rotinaRepository.save(rotina));
    }

    // Remove nulos e textos vazios, tira espaços das pontas e valida o tamanho.
    private List<String> limparAtividades(List<String> entrada) {
        List<String> limpas = new ArrayList<>();
        if (entrada == null) {
            return limpas;
        }
        for (String atividade : entrada) {
            if (atividade == null || atividade.isBlank()) {
                continue;
            }
            String texto = atividade.trim();
            if (texto.length() > MAX_ATIVIDADE) {
                throw new RequisicaoInvalidaException(
                        "Cada atividade aceita no máximo " + MAX_ATIVIDADE + " caracteres.");
            }
            limpas.add(texto);
        }
        return limpas;
    }

    private RotinaDiaDTO paraDTO(RotinaDia r) {
        RotinaDiaDTO dto = new RotinaDiaDTO();
        dto.setId(r.getId());
        dto.setDiaSemana(r.getDiaSemana());
        // Cópia da lista: o DTO não fica preso à coleção do Hibernate.
        dto.setAtividades(new ArrayList<>(r.getAtividades()));
        dto.setAtivo(r.isAtivo());
        return dto;
    }
}