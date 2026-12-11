import { jest } from '@jest/globals';
import { ConsumidorPedidos } from '../src/notificaciones/consumidor-pedidos.js';
import type { NotificacionesService } from '../src/notificaciones/notificaciones.service.js';
import { evento } from './evento.fixture.js';

describe('ConsumidorPedidos.procesar', () => {
  const registrar = jest.fn<NotificacionesService['registrar']>();
  const consumidor = new ConsumidorPedidos({ registrar } as unknown as NotificacionesService);

  beforeEach(() => registrar.mockReset().mockResolvedValue(2));

  it('pasa un evento válido al servicio', async () => {
    await consumidor.procesar(Buffer.from(JSON.stringify(evento())));
    expect(registrar).toHaveBeenCalledWith(evento());
  });

  it('ignora un mensaje mal formado sin lanzar, para no bloquear la partición', async () => {
    await expect(consumidor.procesar(Buffer.from('{roto'))).resolves.toBeUndefined();
    expect(registrar).not.toHaveBeenCalled();
  });

  it('si Mongo falla, el error sube para que Kafka vuelva a entregar el mensaje', async () => {
    registrar.mockRejectedValue(new Error('Mongo caído'));
    await expect(consumidor.procesar(Buffer.from(JSON.stringify(evento())))).rejects.toThrow('Mongo caído');
  });
});
