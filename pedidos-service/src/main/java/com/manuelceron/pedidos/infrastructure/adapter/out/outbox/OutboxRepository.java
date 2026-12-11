package com.manuelceron.pedidos.infrastructure.adapter.out.outbox;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

interface OutboxRepository extends JpaRepository<OutboxEvento, UUID> {

    // FOR UPDATE SKIP LOCKED: with several instances running, each takes different rows and none waits for another
    @Query(value = """
            SELECT * FROM outbox_eventos
            WHERE publicado_en IS NULL
            ORDER BY creado_en
            LIMIT :limite
            FOR UPDATE SKIP LOCKED""", nativeQuery = true)
    List<OutboxEvento> bloquearPendientes(int limite);
}
