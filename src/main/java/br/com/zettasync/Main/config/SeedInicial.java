package br.com.zettasync.Main.config;

import br.com.zettasync.Main.entity.RotinaDia;
import br.com.zettasync.Main.entity.Usuario;
import br.com.zettasync.Main.enums.DiaSemana;
import br.com.zettasync.Main.repository.RotinaDiaRepository;
import br.com.zettasync.Main.repository.UsuarioRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Component
public class SeedInicial implements CommandLineRunner {

    private final RotinaDiaRepository rotinaRepo;
    private final UsuarioRepository usuarioRepo;

    public SeedInicial(RotinaDiaRepository rotinaRepo, UsuarioRepository usuarioRepo) {
        this.rotinaRepo = rotinaRepo;
        this.usuarioRepo = usuarioRepo;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (rotinaRepo.count() == 0) {
            rotinaRepo.saveAll(List.of(
                    rotina(DiaSemana.SEG, "Aquários"),
                    rotina(DiaSemana.TER, "Plantas"),
                    rotina(DiaSemana.QUA, "Alvenaria"),
                    rotina(DiaSemana.QUI, "Caixas"),
                    rotina(DiaSemana.SEX, "Limpeza")
            ));
        }
        if (usuarioRepo.count() == 0) {
            usuarioRepo.saveAll(List.of(
                    new Usuario("Débora")
            ));
        }
    }

    private RotinaDia rotina(DiaSemana dia, String atividade) {
        RotinaDia r = new RotinaDia();
        r.setDiaSemana(dia);
        r.setAtividades(new ArrayList<>(List.of(atividade)));
        r.setAtivo(true);
        return r;
    }


}

