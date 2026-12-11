import { Injectable } from '@nestjs/common';
import { InjectModel } from '@nestjs/mongoose';
import { Model } from 'mongoose';
import type { EventoPedido } from './evento-pedido.js';
import { notificacionesPara } from './mensajes.js';
import { Notificacion } from './notificacion.schema.js';

@Injectable()
export class NotificacionesService {
  constructor(@InjectModel(Notificacion.name) private readonly modelo: Model<Notificacion>) {}

  /**
   * Idempotent: Kafka delivers at least once, so the same event may arrive twice.
   * Each notification is an upsert keyed by (eventoId, usuarioId) with $setOnInsert:
   * the first delivery inserts, any repeat finds the document and changes nothing.
   * Returns how many notifications were new.
   */
  async registrar(evento: EventoPedido): Promise<number> {
    const operaciones = notificacionesPara(evento).map((n) => ({
      updateOne: {
        filter: { eventoId: evento.eventoId, usuarioId: n.usuarioId },
        update: {
          $setOnInsert: {
            pedidoId: evento.pedidoId,
            tipo: evento.tipo,
            mensaje: n.mensaje,
            creadaEn: new Date(evento.ocurridoEn),
          },
        },
        upsert: true,
      },
    }));
    if (operaciones.length === 0) return 0;
    const resultado = await this.modelo.bulkWrite(operaciones);
    return resultado.upsertedCount;
  }

  historial(usuarioId: string, limite = 50) {
    return this.modelo
      .find({ usuarioId }, { _id: 0, pedidoId: 1, tipo: 1, mensaje: 1, creadaEn: 1 })
      .sort({ creadaEn: -1 })
      .limit(limite)
      .lean()
      .exec();
  }
}
