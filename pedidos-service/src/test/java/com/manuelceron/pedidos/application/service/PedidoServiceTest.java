package com.manuelceron.pedidos.application.service;

import com.manuelceron.pedidos.application.PedidoNoEncontradoException;
import com.manuelceron.pedidos.application.port.in.CrearPedidoUseCase;
import com.manuelceron.pedidos.application.port.out.CatalogoPort;
import com.manuelceron.pedidos.application.port.out.EventosPedidoPort;
import com.manuelceron.pedidos.application.port.out.PedidoRepositoryPort;
import com.manuelceron.pedidos.domain.event.EventoPedido;
import com.manuelceron.pedidos.domain.exception.ProductoNoDisponibleException;
import com.manuelceron.pedidos.domain.exception.TransicionEstadoInvalidaException;
import com.manuelceron.pedidos.domain.model.Actor;
import com.manuelceron.pedidos.domain.model.EstadoPedido;
import com.manuelceron.pedidos.domain.model.ItemPedido;
import com.manuelceron.pedidos.domain.model.Pedido;
import com.manuelceron.pedidos.domain.model.Producto;
import com.manuelceron.pedidos.domain.model.Rol;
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
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PedidoServiceTest {

    private static final Instant AHORA = Instant.parse("2026-12-11T15:00:00Z");
    private static final List<ItemPedido> ITEMS = List.of(new ItemPedido("Ajiaco", 1, new BigDecimal("28000")));
    private static final UUID RESTAURANTE = UUID.randomUUID();
    private static final Producto AJIACO = Producto.nuevo(RESTAURANTE, "Ajiaco", new BigDecimal("28000"));

    @Mock
    PedidoRepositoryPort pedidos;
    @Mock
    EventosPedidoPort eventos;
    @Mock
    CatalogoPort catalogo;

    PedidoService service;
    Pedido pedido;
    Actor restaurante;

    @BeforeEach
    void setUp() {
        service = new PedidoService(pedidos, eventos, catalogo, Clock.fixed(AHORA, ZoneOffset.UTC));
        pedido = Pedido.crear(UUID.randomUUID(), UUID.randomUUID(), ITEMS, AHORA);
        restaurante = new Actor(pedido.restauranteId(), Rol.RESTAURANTE);
    }

    @Test
    void crearTomaNombreYPrecioDelMenuYRegistraElEventoPedidoCreado() {
        when(catalogo.productosDe(RESTAURANTE)).thenReturn(List.of(AJIACO));
        when(pedidos.guardar(any())).thenAnswer(inv -> inv.getArgument(0));
        UUID cliente = UUID.randomUUID();

        service.crear(cliente, RESTAURANTE, List.of(new CrearPedidoUseCase.Linea(AJIACO.id(), 2)));

        ArgumentCaptor<Pedido> guardado = ArgumentCaptor.forClass(Pedido.class);
        verify(pedidos).guardar(guardado.capture());
        assertThat(guardado.getValue().clienteId()).isEqualTo(cliente);
        assertThat(guardado.getValue().items()).containsExactly(new ItemPedido("Ajiaco", 2, new BigDecimal("28000")));
        assertThat(guardado.getValue().estado()).isEqualTo(EstadoPedido.CREADO);
        assertThat(guardado.getValue().creadoEn()).isEqualTo(AHORA);

        ArgumentCaptor<EventoPedido> evento = ArgumentCaptor.forClass(EventoPedido.class);
        verify(eventos).registrar(evento.capture());
        assertThat(evento.getValue().tipo()).isEqualTo(EventoPedido.PEDIDO_CREADO);
        assertThat(evento.getValue().pedidoId()).isEqualTo(guardado.getValue().id());
    }

    @Test
    void unPlatoQueNoEstaEnElMenuDeEseRestauranteNoCreaNada() {
        when(catalogo.productosDe(RESTAURANTE)).thenReturn(List.of(AJIACO));
        UUID platoDeOtroRestaurante = UUID.randomUUID();

        assertThatThrownBy(() -> service.crear(UUID.randomUUID(), RESTAURANTE,
                List.of(new CrearPedidoUseCase.Linea(platoDeOtroRestaurante, 1))))
                .isInstanceOf(ProductoNoDisponibleException.class);
        verifyNoInteractions(pedidos, eventos);
    }

    @Test
    void cambiarEstadoValidoGuardaElNuevoEstado() {
        when(pedidos.buscarPorId(pedido.id())).thenReturn(Optional.of(pedido));
        when(pedidos.guardar(pedido)).thenReturn(pedido);

        Pedido resultado = service.cambiarEstado(pedido.id(), EstadoPedido.CONFIRMADO, restaurante);

        assertThat(resultado.estado()).isEqualTo(EstadoPedido.CONFIRMADO);
        verify(pedidos).guardar(pedido);
        ArgumentCaptor<EventoPedido> evento = ArgumentCaptor.forClass(EventoPedido.class);
        verify(eventos).registrar(evento.capture());
        assertThat(evento.getValue().tipo()).isEqualTo(EventoPedido.ESTADO_CAMBIADO);
        assertThat(evento.getValue().estado()).isEqualTo(EstadoPedido.CONFIRMADO);
    }

    @Test
    void cambiarEstadoInvalidoNoGuardaNada() {
        when(pedidos.buscarPorId(pedido.id())).thenReturn(Optional.of(pedido));

        assertThatThrownBy(() -> service.cambiarEstado(pedido.id(), EstadoPedido.ENTREGADO, restaurante))
                .isInstanceOf(TransicionEstadoInvalidaException.class);
        verify(pedidos, never()).guardar(any());
        verifyNoInteractions(eventos);
    }

    @Test
    void cambiarEstadoDeUnPedidoQueNoExisteFalla() {
        UUID id = UUID.randomUUID();
        when(pedidos.buscarPorId(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.cambiarEstado(id, EstadoPedido.CONFIRMADO, restaurante))
                .isInstanceOf(PedidoNoEncontradoException.class);
        verify(pedidos, never()).guardar(any());
    }

    @Test
    void unPedidoAjenoSeRespondeComoSiNoExistiera() {
        when(pedidos.buscarPorId(pedido.id())).thenReturn(Optional.of(pedido));
        Actor otroCliente = new Actor(UUID.randomUUID(), Rol.CLIENTE);

        assertThatThrownBy(() -> service.buscarPorId(pedido.id(), otroCliente))
                .isInstanceOf(PedidoNoEncontradoException.class);
    }

    @Test
    void unRestauranteVeLosPedidosQueRecibio() {
        when(pedidos.buscarPorRestaurante(restaurante.id())).thenReturn(List.of(pedido));

        assertThat(service.listar(restaurante)).containsExactly(pedido);
        verify(pedidos).buscarPorRestaurante(restaurante.id());
        verifyNoMoreInteractions(pedidos);
    }
}
