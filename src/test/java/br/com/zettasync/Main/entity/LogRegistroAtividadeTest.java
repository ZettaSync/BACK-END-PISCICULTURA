package br.com.zettasync.Main.entity;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class LogRegistroAtividadeTest {

    @Test
    void antesDePersistir_preencheDataHoraQuandoEstaVazia() {
        LogRegistroAtividade log = new LogRegistroAtividade();
        LocalDateTime antes = LocalDateTime.now();

        log.antesDePersistir();

        LocalDateTime depois = LocalDateTime.now();

        assertNotNull(log.getDataHora());
        assertFalse(log.getDataHora().isBefore(antes));
        assertFalse(log.getDataHora().isAfter(depois));
    }
}
