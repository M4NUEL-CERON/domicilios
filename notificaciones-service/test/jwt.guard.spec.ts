import { UnauthorizedException, type ExecutionContext } from '@nestjs/common';
import { SignJWT } from 'jose';
import { JwtGuard, type RequestConUsuario } from '../src/notificaciones/jwt.guard.js';

const SECRETO = Buffer.alloc(32, 7).toString('base64');

const contexto = (req: Partial<RequestConUsuario>) =>
  ({ switchToHttp: () => ({ getRequest: () => req }) }) as unknown as ExecutionContext;

const token = (clave: Uint8Array, sub = 'usuario-1') =>
  new SignJWT({ rol: 'CLIENTE' }).setProtectedHeader({ alg: 'HS256' }).setSubject(sub).setExpirationTime('1h').sign(clave);

describe('JwtGuard', () => {
  beforeAll(() => (process.env.JWT_SECRET = SECRETO));

  it('acepta un token de pedidos-service y deja el usuario en la petición', async () => {
    const req: Partial<RequestConUsuario> = { headers: { authorization: `Bearer ${await token(Buffer.from(SECRETO, 'base64'))}` } };
    await expect(new JwtGuard().canActivate(contexto(req))).resolves.toBe(true);
    expect(req.usuarioId).toBe('usuario-1');
  });

  it('rechaza un token firmado con otra clave', async () => {
    const req = { headers: { authorization: `Bearer ${await token(Buffer.alloc(32, 9))}` } };
    await expect(new JwtGuard().canActivate(contexto(req))).rejects.toBeInstanceOf(UnauthorizedException);
  });

  it('rechaza un token con alg "none"', async () => {
    const sinFirma = `${Buffer.from('{"alg":"none"}').toString('base64url')}.${Buffer.from('{"sub":"x"}').toString('base64url')}.`;
    await expect(new JwtGuard().canActivate(contexto({ headers: { authorization: `Bearer ${sinFirma}` } })))
      .rejects.toBeInstanceOf(UnauthorizedException);
  });

  it('rechaza una petición sin token', async () => {
    await expect(new JwtGuard().canActivate(contexto({ headers: {} }))).rejects.toBeInstanceOf(UnauthorizedException);
  });
});
