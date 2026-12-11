import { Controller, Get, Req, UseGuards } from '@nestjs/common';
import { JwtGuard, type RequestConUsuario } from './jwt.guard.js';
import { NotificacionesService } from './notificaciones.service.js';

@Controller('notificaciones')
@UseGuards(JwtGuard)
export class NotificacionesController {
  constructor(private readonly notificaciones: NotificacionesService) {}

  /** Only the caller's own history: the user comes from the token, never from the URL. */
  @Get()
  historial(@Req() req: RequestConUsuario) {
    return this.notificaciones.historial(req.usuarioId!);
  }
}
