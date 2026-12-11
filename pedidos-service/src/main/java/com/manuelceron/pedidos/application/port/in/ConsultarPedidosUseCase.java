package com.manuelceron.pedidos.application.port.in;

import com.manuelceron.pedidos.domain.model.Pedido;

import java.util.List;
import java.util.UUID;

public interface ConsultarPedidosUseCase {
    Pedido buscarPorId(UUID pedidoId);

    List<Pedido> listarPorCliente(UUID clienteId);
}
