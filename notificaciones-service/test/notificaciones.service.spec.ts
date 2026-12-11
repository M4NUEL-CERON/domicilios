import { getModelToken, MongooseModule } from '@nestjs/mongoose';
import { Test, type TestingModule } from '@nestjs/testing';
import { MongoDBContainer, type StartedMongoDBContainer } from '@testcontainers/mongodb';
import type { Model } from 'mongoose';
import { Notificacion, NotificacionSchema } from '../src/notificaciones/notificacion.schema.js';
import { NotificacionesService } from '../src/notificaciones/notificaciones.service.js';
import { evento } from './evento.fixture.js';

/** Against a real MongoDB in Docker, with the real indexes. */
describe('NotificacionesService (MongoDB real)', () => {
  let mongo: StartedMongoDBContainer;
  let modulo: TestingModule;
  let servicio: NotificacionesService;
  let modelo: Model<Notificacion>;

  beforeAll(async () => {
    mongo = await new MongoDBContainer('mongo:8').start();
    modulo = await Test.createTestingModule({
      imports: [
        MongooseModule.forRoot(`${mongo.getConnectionString()}/notificaciones?directConnection=true`),
        MongooseModule.forFeature([{ name: Notificacion.name, schema: NotificacionSchema }]),
      ],
      providers: [NotificacionesService],
    }).compile();
    servicio = modulo.get(NotificacionesService);
    modelo = modulo.get(getModelToken(Notificacion.name));
    await modelo.init(); // wait until the unique index exists
  });

  afterAll(async () => {
    await modulo?.close();
    await mongo?.stop();
  });

  beforeEach(() => modelo.deleteMany({}));

  it('guarda una notificación por destinatario', async () => {
    expect(await servicio.registrar(evento())).toBe(2);
    expect(await modelo.countDocuments()).toBe(2);
  });

  it('el mismo evento entregado dos veces no duplica nada', async () => {
    await servicio.registrar(evento());
    expect(await servicio.registrar(evento())).toBe(0);
    expect(await modelo.countDocuments()).toBe(2);
  });

  it('tampoco duplica si las dos entregas llegan al mismo tiempo', async () => {
    await Promise.all([servicio.registrar(evento()), servicio.registrar(evento()), servicio.registrar(evento())]);
    expect(await modelo.countDocuments()).toBe(2);
  });

  it('el historial es solo del usuario y va del más nuevo al más viejo', async () => {
    await servicio.registrar(evento({ eventoId: 'e-1', ocurridoEn: '2026-12-11T15:00:00Z' }));
    await servicio.registrar(evento({ eventoId: 'e-2', tipo: 'EstadoPedidoCambiado', estado: 'CONFIRMADO', ocurridoEn: '2026-12-11T15:05:00Z' }));

    const historial = await servicio.historial('cliente-1');

    expect(historial.map((n) => n.tipo)).toEqual(['EstadoPedidoCambiado', 'PedidoCreado']);
    expect(await servicio.historial('otro-usuario')).toEqual([]);
  });
});
