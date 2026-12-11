package com.manuelceron.pedidos.application.service;

import com.manuelceron.pedidos.application.PedidoNoEncontradoException;
import com.manuelceron.pedidos.application.port.out.PedidoRepositoryPort;
import com.manuelceron.pedidos.domain.exception.TransicionEstadoInvalidaException;
import com.manuelceron.pedidos.domain.model.EstadoPedido;
import com.manuelceron.pedidos.domain.model.ItemPedido;
import com.manuelceron.pedidos.domain.model.Pedido;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PedidoServiceTest {

    private static final Instant AHORA = Instant.parse("2026-12-11T15:00:00Z");
    private static final List<ItemPedido> ITEMS = List.of(new ItemPedido("Ajiaco", 1, new BigDecimal("28000")));

    @Mock
    PedidoRepositoryPort pedidos;

    PedidoService service;

    @BeforeEach
    void setUp() {
        service = new PedidoService(pedidos, Clock.fixed(AHORA, ZoneOffset.UTC));
    }

    @Test
    void crearGuardaUnPedidoCreadoConLaHoraDelReloj() {
        when(pedidos.guardar(any())).thenAnswer(inv -> inv.getArgument(0));
        UUID cliente = UUID.randomUUID();

        service.crear(cliente, UUID.randomUUID(), ITEMS);

        ArgumentCaptor<Pedido> guardado = ArgumentCaptor.forClass(Pedido.class);
        verify(pedidos).guardar(guardado.capture());
        assertThat(guardado.getValue().clienteId()).isEqualTo(cliente);
        assertThat(guardado.getValue().estado()).isEqualTo(EstadoPedido.CREADO);
        assertThat(guardado.getValue().creadoEn()).isEqualTo(AHORA);
    }

    @Test
    void cambiarEstadoValidoGuardaElNuevoEstado() {
        Pedido pedido = Pedido.crear(UUID.randomUUID(), UUID.randomUUID(), ITEMS, AHORA);
        when(pedidos.buscarPorId(pedido.id())).thenReturn(Optional.of(pedido));
        when(pedidos.guardar(pedido)).thenReturn(pedido);

        Pedido resultado = service.cambiarEstado(pedido.id(), EstadoPedido.CONFIRMADO);

        assertThat(resultado.estado()).isEqualTo(EstadoPedido.CONFIRMADO);
        verify(pedidos).guardar(pedido);
    }

    @Test
    void cambiarEstadoInvalidoNoGuardaNada() {
        Pedido pedido = Pedido.crear(UUID.randomUUID(), UUID.randomUUID(), ITEMS, AHORA);
        when(pedidos.buscarPorId(pedido.id())).thenReturn(Optional.of(pedido));

        assertThatThrownBy(() -> service.cambiarEstado(pedido.id(), EstadoPedido.ENTREGADO))
                .isInstanceOf(TransicionEstadoInvalidaException.class);
        verify(pedidos, never()).guardar(any());
    }

    @Test
    void cambiarEstadoDeUnPedidoQueNoExisteFalla() {
        UUID id = UUID.randomUUID();
        when(pedidos.buscarPorId(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.cambiarEstado(id, EstadoPedido.CONFIRMADO))
                .isInstanceOf(PedidoNoEncontradoException.class);
        verify(pedidos, never()).guardar(any());
    }
}
