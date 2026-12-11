import type { EventoPedido } from './evento-pedido.js';

export interface NuevaNotificacion {
  usuarioId: string;
  mensaje: string;
}

const pesos = new Intl.NumberFormat('es-CO', { style: 'currency', currency: 'COP', maximumFractionDigits: 0 });

/** Who hears about an event and what they read. Pure function: no database, no Kafka. */
export function notificacionesPara(e: EventoPedido): NuevaNotificacion[] {
  const pedido = e.pedidoId.slice(0, 8);
  const alCliente = (mensaje: string) => ({ usuarioId: e.clienteId, mensaje });
  const alRestaurante = (mensaje: string) => ({ usuarioId: e.restauranteId, mensaje });

  if (e.tipo === 'PedidoCreado') {
    return [
      alRestaurante(`Nuevo pedido ${pedido} por ${pesos.format(e.total)}`),
      alCliente(`Recibimos tu pedido ${pedido}`),
    ];
  }
  switch (e.estado) {
    case 'CONFIRMADO':
      return [alCliente(`El restaurante confirmó tu pedido ${pedido}`)];
    case 'EN_CAMINO':
      return [alCliente(`Tu pedido ${pedido} va en camino`)];
    case 'ENTREGADO':
      return [alCliente(`Tu pedido ${pedido} fue entregado`)];
    case 'CANCELADO':
      return [alCliente(`Tu pedido ${pedido} fue cancelado`), alRestaurante(`El pedido ${pedido} fue cancelado`)];
    default:
      return [];
  }
}
