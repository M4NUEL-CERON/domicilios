package com.manuelceron.pedidos.infrastructure.adapter.out.outbox;

/**
 * Sends one serialized event to the broker and returns only once the broker confirmed it.
 * Kafka implements it today; another broker would be one more implementation, nothing else changes.
 */
public interface PublicadorEventos {
    void publicar(String clave, String json);
}
