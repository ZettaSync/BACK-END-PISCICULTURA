package br.com.zettasync.Main.service;

import br.com.zettasync.Main.dto.RotinaDiaDTO;
import br.com.zettasync.Main.entity.RotinaDia;
import br.com.zettasync.Main.enums.DiaSemana;
import br.com.zettasync.Main.exception.RecursoNaoEncontradoException;
import br.com.zettasync.Main.repository.RotinaDiaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RotinaDiaServiceTest {

    @Mock
    private RotinaDiaRepository rotinaRepository;

    @InjectMocks
    private RotinaDiaService service;

    // Cenário 1: a lista sai em ordem SEG -> SEX, mesmo que o banco devolva embaralhada.
    @Test
    void listar_devolveDiasEmOrdemSemanal() {
        when(rotinaRepository.findAll()).thenReturn(List.of(
                rotina(DiaSemana.SEX, "Limpeza"),
                rotina(DiaSemana.QUA, "Alvenaria"),
                rotina(DiaSemana.SEG, "Aquários")));

        List<RotinaDiaDTO> lista = service.listar();

        assertEquals(DiaSemana.SEG, lista.get(0).getDiaSemana());
        assertEquals(DiaSemana.QUA, lista.get(1).getDiaSemana());
        assertEquals(DiaSemana.SEX, lista.get(2).getDiaSemana());
    }

    // Cenário 2: atualizar troca as atividades e descarta vazias e espaços.
    @Test
    void atualizar_substituiAtividadesELimpaEntrada() {
        RotinaDia segunda = rotina(DiaSemana.SEG, "Aquários");
        when(rotinaRepository.findByDiaSemana(DiaSemana.SEG)).thenReturn(Optional.of(segunda));
        when(rotinaRepository.save(any(RotinaDia.class))).thenAnswer(inv -> inv.getArgument(0));

        RotinaDiaDTO entrada = new RotinaDiaDTO();
        List<String> atividades = new ArrayList<>(List.of("  Organizar garagem ", "", "Aquários"));
        atividades.add(null);
        entrada.setAtividades(atividades);

        RotinaDiaDTO saida = service.atualizar(DiaSemana.SEG, entrada);

        assertEquals(List.of("Organizar garagem", "Aquários"), saida.getAtividades());
    }

    // Cenário 3: dia inexistente no quadro dá 404.
    @Test
    void atualizar_diaInexistente_lancaNaoEncontrado() {
        when(rotinaRepository.findByDiaSemana(DiaSemana.SEG)).thenReturn(Optional.empty());

        RotinaDiaDTO entrada = new RotinaDiaDTO();
        entrada.setAtividades(List.of("Algo"));

        assertThrows(RecursoNaoEncontradoException.class,
                () -> service.atualizar(DiaSemana.SEG, entrada));
        verify(rotinaRepository, never()).save(any());
    }

    private RotinaDia rotina(DiaSemana dia, String atividade) {
        RotinaDia r = new RotinaDia();
        r.setDiaSemana(dia);
        r.setAtividades(new ArrayList<>(List.of(atividade)));
        r.setAtivo(true);
        return r;
    }
}