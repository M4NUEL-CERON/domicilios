import { Prop, Schema, SchemaFactory } from '@nestjs/mongoose';

@Schema({ collection: 'notificaciones', versionKey: false })
export class Notificacion {
  @Prop({ required: true })
  eventoId!: string;

  @Prop({ required: true })
  usuarioId!: string;

  @Prop({ required: true })
  pedidoId!: string;

  @Prop({ required: true })
  tipo!: string;

  @Prop({ required: true })
  mensaje!: string;

  @Prop({ required: true })
  creadaEn!: Date;
}

export const NotificacionSchema = SchemaFactory.createForClass(Notificacion);

// idempotency: at most one notification per (event, user), whatever the number of deliveries
NotificacionSchema.index({ eventoId: 1, usuarioId: 1 }, { unique: true });
// serves GET /notificaciones: one user's history, newest first
NotificacionSchema.index({ usuarioId: 1, creadaEn: -1 });
