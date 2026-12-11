package com.manuelceron.pedidos.infrastructure.adapter.out.persistence;

import com.manuelceron.pedidos.PruebaDeIntegracion;
import com.manuelceron.pedidos.domain.model.Actor;
import com.manuelceron.pedidos.domain.model.EstadoPedido;
import com.manuelceron.pedidos.domain.model.ItemPedido;
import com.manuelceron.pedidos.domain.model.Pedido;
import com.manuelceron.pedidos.domain.model.Rol;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Proves two claims of the persistence adapter against real PostgreSQL: no N+1, and no lost updates. */
class PedidoPersistenceAdapterIntegrationTest extends PruebaDeIntegracion {

    @Autowired
    PedidoPersistenceAdapter adapter;
    @Autowired
    PedidoJpaRepository jpa;
    @Autowired
    EntityManagerFactory emf;
    @Autowired
    PlatformTransactionManager transacciones;

    private Statistics estadisticas() {
        return emf.unwrap(SessionFactory.class).getStatistics();
    }

    private Pedido nuevoPedido(UUID clienteId) {
        return Pedido.crear(clienteId, UUID.randomUUID(), List.of(
                new ItemPedido("Arepa", 2, new BigDecimal("5000")),
                new ItemPedido("Café", 1, new BigDecimal("3000"))), Instant.now());
    }

    private UUID clienteConTresPedidos() {
        UUID cliente = UUID.randomUUID();
        for (int i = 0; i < 3; i++) adapter.guardar(nuevoPedido(cliente));
        return cliente;
    }

    @Test
    void sinEntityGraphCadaPedidoDisparaUnaConsultaMas() {
        UUID cliente = clienteConTresPedidos();
        estadisticas().clear();

        new TransactionTemplate(transacciones).executeWithoutResult(tx -> jpa.findAll().stream()
                .filter(p -> p.clienteId.equals(cliente))
                .forEach(p -> p.items.size())); // touching the lazy collection fires one query per order

        assertThat(estadisticas().getPrepareStatementCount()).isEqualTo(1 + 3);
    }

    @Test
    void conEntityGraphLosPedidosYSusItemsLleganEnUnaSolaConsulta() {
        UUID cliente = clienteConTresPedidos();
        estadisticas().clear();

        List<Pedido> pedidos = adapter.buscarPorCliente(cliente);

        assertThat(pedidos).hasSize(3).allSatisfy(p -> assertThat(p.items()).hasSize(2));
        assertThat(estadisticas().getPrepareStatementCount()).isEqualTo(1);
    }

    @Test
    void dosCambiosAlMismoTiempoNoSePisanElSegundoFallaConConflicto() {
        Pedido guardado = adapter.guardar(nuevoPedido(UUID.randomUUID()));
        Actor cliente = new Actor(guardado.clienteId(), Rol.CLIENTE);
        Actor restaurante = new Actor(guardado.restauranteId(), Rol.RESTAURANTE);
        TransactionTemplate tx = new TransactionTemplate(transacciones);
        TransactionTemplate otraTx = new TransactionTemplate(transacciones);
        otraTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        assertThatThrownBy(() -> tx.executeWithoutResult(s -> {
            Pedido delCliente = adapter.buscarPorId(guardado.id()).orElseThrow(); // read at version 0

            otraTx.executeWithoutResult(s2 -> { // meanwhile the restaurant confirms and commits: version 1
                Pedido delRestaurante = adapter.buscarPorId(guardado.id()).orElseThrow();
                delRestaurante.cambiarEstado(EstadoPedido.CONFIRMADO, restaurante);
                adapter.guardar(delRestaurante);
            });

            delCliente.cambiarEstado(EstadoPedido.CANCELADO, cliente); // valid from what the client read...
            adapter.guardar(delCliente); // ...but UPDATE ... WHERE version = 0 matches no row at commit
        })).isInstanceOf(OptimisticLockingFailureException.class);

        assertThat(adapter.buscarPorId(guardado.id()).orElseThrow().estado()).isEqualTo(EstadoPedido.CONFIRMADO);
    }
}
