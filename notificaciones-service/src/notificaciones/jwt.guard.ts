import { CanActivate, ExecutionContext, Injectable, UnauthorizedException } from '@nestjs/common';
import type { Request } from 'express';
import { jwtVerify } from 'jose';

export type RequestConUsuario = Request & { usuarioId?: string };

/**
 * Accepts the tokens pedidos-service issues (HS256, same JWT_SECRET) and puts the user id ("sub") on the request.
 * Sharing one symmetric key between services means either could forge tokens; RS256 with a public key avoids it.
 */
@Injectable()
export class JwtGuard implements CanActivate {
  private readonly clave: Uint8Array;

  constructor() {
    this.clave = Buffer.from(process.env.JWT_SECRET ?? '', 'base64');
    if (this.clave.length < 32) throw new Error('JWT_SECRET debe tener al menos 32 bytes en base64');
  }

  async canActivate(contexto: ExecutionContext): Promise<boolean> {
    const req = contexto.switchToHttp().getRequest<RequestConUsuario>();
    const [tipo, token] = (req.headers.authorization ?? '').split(' ');
    if (tipo !== 'Bearer' || !token) throw new UnauthorizedException('Falta el token');
    try {
      // the algorithm list is fixed: a token cannot pick its own algorithm (e.g. "none")
      const { payload } = await jwtVerify(token, this.clave, { algorithms: ['HS256'] });
      if (!payload.sub) throw new Error('sin sub');
      req.usuarioId = payload.sub;
      return true;
    } catch {
      throw new UnauthorizedException('El token no es válido');
    }
  }
}
