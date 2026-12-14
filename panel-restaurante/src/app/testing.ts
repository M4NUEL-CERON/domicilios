import { Pedido } from './pedidos/pedido';

/** An unsigned JWT with the claims the panel reads; the browser never checks signatures, the API does. */
export function tokenDePrueba(rol: string, segundosDeVida = 3600): string {
  const base64url = (obj: object) =>
    btoa(JSON.stringify(obj)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
  const exp = Math.floor(Date.now() / 1000) + segundosDeVida;
  return `${base64url({ alg: 'HS256' })}.${base64url({ sub: 'r-1', rol, exp })}.firma`;
}

export function pedidoDePrueba(cambios: Partial<Pedido> = {}): Pedido {
  return {
    id: 'a1b2c3d4-0000-0000-0000-000000000000',
    clienteId: 'c-1',
    restauranteId: 'r-1',
    estado: 'CREADO',
    items: [{ plato: 'Ajiaco', cantidad: 2, precioUnitario: 28000 }],
    total: 56000,
    creadoEn: '2026-12-14T17:00:00Z',
    ...cambios,
  };
}
