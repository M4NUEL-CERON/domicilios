/** The JSON pedidos-service publishes on the "pedidos.eventos" topic. */
export const ESTADOS = ['CREADO', 'CONFIRMADO', 'EN_CAMINO', 'ENTREGADO', 'CANCELADO'] as const;
export const TIPOS = ['PedidoCreado', 'EstadoPedidoCambiado'] as const;

export type EstadoPedido = (typeof ESTADOS)[number];

export interface EventoPedido {
  eventoId: string;
  tipo: (typeof TIPOS)[number];
  pedidoId: string;
  clienteId: string;
  restauranteId: string;
  estado: EstadoPedido;
  total: number;
  ocurridoEn: string;
}

const esTexto = (v: unknown): v is string => typeof v === 'string' && v.length > 0;

/** Reads a Kafka message value. Anything that is not a well-formed order event gives null instead of throwing. */
export function leerEvento(valor: Buffer | null | undefined): EventoPedido | null {
  if (!valor) return null;
  let d: Record<string, unknown>;
  try {
    d = JSON.parse(valor.toString('utf8'));
  } catch {
    return null;
  }
  const valido =
    typeof d === 'object' && d !== null &&
    [d.eventoId, d.pedidoId, d.clienteId, d.restauranteId, d.ocurridoEn].every(esTexto) &&
    TIPOS.includes(d.tipo as EventoPedido['tipo']) &&
    ESTADOS.includes(d.estado as EstadoPedido) &&
    typeof d.total === 'number' &&
    !Number.isNaN(Date.parse(d.ocurridoEn as string));
  return valido ? (d as unknown as EventoPedido) : null;
}
