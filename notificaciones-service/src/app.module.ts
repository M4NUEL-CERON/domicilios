import { Module } from '@nestjs/common';
import { MongooseModule } from '@nestjs/mongoose';
import { ConsumidorPedidos } from './notificaciones/consumidor-pedidos.js';
import { JwtGuard } from './notificaciones/jwt.guard.js';
import { Notificacion, NotificacionSchema } from './notificaciones/notificacion.schema.js';
import { NotificacionesController } from './notificaciones/notificaciones.controller.js';
import { NotificacionesService } from './notificaciones/notificaciones.service.js';

@Module({
  imports: [
    MongooseModule.forRoot(process.env.MONGODB_URI ?? 'mongodb://localhost:27017/notificaciones'),
    MongooseModule.forFeature([{ name: Notificacion.name, schema: NotificacionSchema }]),
  ],
  controllers: [NotificacionesController],
  providers: [NotificacionesService, ConsumidorPedidos, JwtGuard],
})
export class AppModule {}
