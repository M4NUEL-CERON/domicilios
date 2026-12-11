import type { EventoPedido } from '../src/notificaciones/evento-pedido.js';

/** A valid order event, as pedidos-service publishes it; tests override what they need. */
export const evento = (cambios: Partial<EventoPedido> = {}): EventoPedido => ({
  eventoId: 'e-1',
  tipo: 'PedidoCreado',
  pedidoId: 'aaaaaaaa-1111-2222-3333-444444444444',
  clienteId: 'cliente-1',
  restauranteId: 'restaurante-1',
  estado: 'CREADO',
  total: 56000,
  ocurridoEn: '2026-12-11T15:00:00.123456Z',
  ...cambios,
});
