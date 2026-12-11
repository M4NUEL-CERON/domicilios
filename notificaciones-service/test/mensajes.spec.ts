import { leerEvento } from '../src/notificaciones/evento-pedido.js';
import { notificacionesPara } from '../src/notificaciones/mensajes.js';
import { evento } from './evento.fixture.js';

describe('notificacionesPara', () => {
  it('un pedido nuevo avisa al restaurante (con el total) y al cliente', () => {
    const notas = notificacionesPara(evento());
    expect(notas.map((n) => n.usuarioId)).toEqual(['restaurante-1', 'cliente-1']);
    expect(notas[0].mensaje).toContain('aaaaaaaa');
    expect(notas[0].mensaje).toMatch(/56\.000/);
  });

  it.each(['CONFIRMADO', 'EN_CAMINO', 'ENTREGADO'] as const)('%s solo le interesa al cliente', (estado) => {
    const notas = notificacionesPara(evento({ tipo: 'EstadoPedidoCambiado', estado }));
    expect(notas.map((n) => n.usuarioId)).toEqual(['cliente-1']);
  });

  it('una cancelación avisa a los dos', () => {
    const notas = notificacionesPara(evento({ tipo: 'EstadoPedidoCambiado', estado: 'CANCELADO' }));
    expect(notas.map((n) => n.usuarioId).sort()).toEqual(['cliente-1', 'restaurante-1']);
  });
});

describe('leerEvento', () => {
  it('lee el JSON que publica pedidos-service', () => {
    const json = Buffer.from(JSON.stringify(evento()));
    expect(leerEvento(json)).toEqual(evento());
  });

  it.each([
    ['vacío', null],
    ['no es JSON', Buffer.from('hola')],
    ['tipo desconocido', Buffer.from(JSON.stringify(evento({ tipo: 'Otro' as never })))],
    ['sin eventoId', Buffer.from(JSON.stringify({ ...evento(), eventoId: undefined }))],
    ['total como texto', Buffer.from(JSON.stringify({ ...evento(), total: '56000' }))],
  ])('devuelve null si el mensaje es %s', (_caso, valor) => {
    expect(leerEvento(valor)).toBeNull();
  });
});
