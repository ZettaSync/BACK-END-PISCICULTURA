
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

// Indica ao Spring que esta classe será gerenciada automaticamente pela aplicação.
@Component

// Implementa CommandLineRunner para executar o método run automaticamente
// quando a aplicação Spring Boot termina de iniciar.
public class SeedInicial implements CommandLineRunner {

    // Declara os repositórios que serão utilizados para salvar e consultar dados.
    private final RotinaDiaRepository rotinaRepo;
    private final UsuarioRepository usuarioRepo;

    //  injeção de dependência.
    public SeedInicial(RotinaDiaRepository rotinaRepo, UsuarioRepository usuarioRepo) {
        this.rotinaRepo = rotinaRepo;
        this.usuarioRepo = usuarioRepo;
    }


    @Override
    // Garante que as operações realizadas neste método participem
    // de uma transação no banco de dados.
    @Transactional
    public void run(String... args) {


        if (rotinaRepo.count() == 0) {

            // Salva todas as rotinas iniciais de uma só vez.
            rotinaRepo.saveAll(List.of(

                    // Cria uma rotina para cada dia da semana,
                    // associando o dia a uma atividade inicial.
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

    // Método auxiliar responsável por criar e configurar uma rotina de determinado dia.
    // Recebe o dia da semana e a atividade que será realizada.
    private RotinaDia rotina(DiaSemana dia, String atividade) {

        // Cria um novo objeto da entidade RotinaDia.
        RotinaDia r = new RotinaDia();

        // Define o dia da semana da rotina.
        r.setDiaSemana(dia);

        // Define a lista de atividades, começando com uma única atividade.
        // ArrayList permite que essa lista seja modificada posteriormente.
        r.setAtividades(new ArrayList<>(List.of(atividade)));

        // Define a rotina como ativa.
        r.setAtivo(true);

        // Retorna a rotina criada e configurada.
        return r;
    }
}


}

