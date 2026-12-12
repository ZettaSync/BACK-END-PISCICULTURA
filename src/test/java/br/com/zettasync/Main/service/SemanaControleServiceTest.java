package br.com.zettasync.Main.service;

import br.com.zettasync.Main.dto.SemanaControleDTO;
import br.com.zettasync.Main.entity.AquarioTanque;
import br.com.zettasync.Main.entity.ItemChecklistSemanal;
import br.com.zettasync.Main.entity.SemanaControle;
import br.com.zettasync.Main.repository.AquarioTanqueRepository;
import br.com.zettasync.Main.repository.SemanaControleRepository;
import br.com.zettasync.Main.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SemanaControleServiceTest {

    @Mock
    private SemanaControleRepository semanaRepository;

    @Mock
    private AquarioTanqueRepository aquarioRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private SemanaControleService service;

    private final LocalDate segundaAtual = LocalDate.now()
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

    // Cenário 1: a semana já existe e não há tanques novos. Não cria semana nova.
    @Test
    void naoCriaSemana_quandoSemanaJaExiste() {
        SemanaControle existente = new SemanaControle();
        existente.setId(10L);
        existente.setDataInicio(segundaAtual);
        existente.setDataFim(segundaAtual.plusDays(4));
        when(semanaRepository.findByDataInicio(segundaAtual)).thenReturn(Optional.of(existente));
        when(aquarioRepository.findByAtivo(eq(true), any())).thenReturn(List.of());

        SemanaControleDTO dto = service.obterOuCriarSemanaAtual();

        assertEquals(10L, dto.getId());
        verify(semanaRepository, never()).save(any());
    }

    // Cenário 2: semana nova com dois tanques ativos. Cada item recebe 5 registros.
    @Test
    void criaSemana_comSomenteTanquesAtivos_e_cincoRegistrosPorItem() {
        AquarioTanque tanque1 = tanque(1L, "Aquário A");
        AquarioTanque tanque2 = tanque(2L, "Aquário B");

        when(semanaRepository.findByDataInicio(segundaAtual)).thenReturn(Optional.empty());
        when(aquarioRepository.findByAtivo(eq(true), any())).thenReturn(List.of(tanque1, tanque2));
        when(semanaRepository.save(any(SemanaControle.class))).thenAnswer(inv -> {
            SemanaControle s = inv.getArgument(0);
            s.setId(99L);
            return s;
        });

        SemanaControleDTO dto = service.obterOuCriarSemanaAtual();

        assertEquals(99L, dto.getId());
        assertEquals(segundaAtual, dto.getDataInicio());
        assertEquals(segundaAtual.plusDays(4), dto.getDataFim());
        assertEquals(2, dto.getItens().size());
        dto.getItens().forEach(item -> assertEquals(5, item.getRegistros().size()));
        verify(semanaRepository, times(1)).save(any(SemanaControle.class));
    }

    // Cenário 3: nenhum tanque ativo. A semana é criada, mas sem itens.
    @Test
    void semanaSemTanquesAtivos_criaSemanaVazia() {
        when(semanaRepository.findByDataInicio(segundaAtual)).thenReturn(Optional.empty());
        when(aquarioRepository.findByAtivo(eq(true), any())).thenReturn(List.of());
        when(semanaRepository.save(any(SemanaControle.class))).thenAnswer(inv -> inv.getArgument(0));

        SemanaControleDTO dto = service.obterOuCriarSemanaAtual();

        assertTrue(dto.getItens().isEmpty());
    }

    // Cenário 4: semana já existe e falta um tanque ativo cadastrado depois. Ele é adicionado.
    @Test
    void semanaExistente_ganhaTanqueAtivoQueFaltava() {
        AquarioTanque antigo = tanque(1L, "Aquário A");
        AquarioTanque novo = tanque(2L, "Aquário B");

        SemanaControle existente = new SemanaControle();
        existente.setId(10L);
        existente.setDataInicio(segundaAtual);
        existente.setDataFim(segundaAtual.plusDays(4));
        ItemChecklistSemanal itemAntigo = new ItemChecklistSemanal();
        itemAntigo.setAquarioTanque(antigo);
        existente.addItem(itemAntigo);

        when(semanaRepository.findByDataInicio(segundaAtual)).thenReturn(Optional.of(existente));
        when(aquarioRepository.findByAtivo(eq(true), any())).thenReturn(List.of(antigo, novo));

        SemanaControleDTO dto = service.obterOuCriarSemanaAtual();

        assertEquals(2, dto.getItens().size());
        verify(semanaRepository).flush();
    }

    private AquarioTanque tanque(Long id, String nome) {
        AquarioTanque t = new AquarioTanque();
        t.setId(id);
        t.setNomeRecipiente(nome);
        t.setSetor("Salão Principal");
        t.setAtivo(true);
        return t;
    }
}