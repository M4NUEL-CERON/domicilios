/** Same shape as pedidos-service's PedidoResponse. */
export type EstadoPedido = 'CREADO' | 'CONFIRMADO' | 'EN_CAMINO' | 'ENTREGADO' | 'CANCELADO';

export interface Pedido {
  id: string;
  clienteId: string;
  restauranteId: string;
  estado: EstadoPedido;
  items: { plato: string; cantidad: number; precioUnitario: number }[];
  total: number;
  creadoEn: string;
}

/** The step a restaurant takes next from each state; the API checks the same rules again. */
export const SIGUIENTE: Partial<Record<EstadoPedido, { estado: EstadoPedido; accion: string }>> = {
  CREADO: { estado: 'CONFIRMADO', accion: 'Confirmar' },
  CONFIRMADO: { estado: 'EN_CAMINO', accion: 'Enviar' },
  EN_CAMINO: { estado: 'ENTREGADO', accion: 'Marcar entregado' },
};
