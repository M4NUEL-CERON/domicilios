import {
  HttpClient,
  HttpErrorResponse,
  provideHttpClient,
  withInterceptors,
} from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { authInterceptor } from '../core/auth.interceptor';
import { AuthService } from '../core/auth.service';
import { pedidoDePrueba, tokenDePrueba } from '../testing';
import { PedidosService } from './pedidos.service';

describe('PedidosService (with the real interceptor)', () => {
  const token = tokenDePrueba('RESTAURANTE');
  let http: HttpTestingController;

  beforeEach(() => {
    sessionStorage.clear();
    sessionStorage.setItem('panel.token', token); // a session left by an earlier login
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        provideRouter([]),
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify()); // no unexpected or forgotten requests

  it('lists the orders sending the bearer token', () => {
    let recibidos: unknown;
    TestBed.inject(PedidosService)
      .listar()
      .subscribe((p) => (recibidos = p));

    const req = http.expectOne('/pedidos');
    expect(req.request.method).toBe('GET');
    expect(req.request.headers.get('Authorization')).toBe(`Bearer ${token}`);
    req.flush([pedidoDePrueba()]);
    expect(recibidos).toEqual([pedidoDePrueba()]);
  });

  it('moves an order with PATCH and the target state', () => {
    TestBed.inject(PedidosService).cambiarEstado('abc', 'CONFIRMADO').subscribe();

    const req = http.expectOne('/pedidos/abc/estado');
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ estado: 'CONFIRMADO' });
    req.flush(pedidoDePrueba({ estado: 'CONFIRMADO' }));
  });

  it('a 401 from the API ends the session and goes to the login', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    let error: unknown;
    TestBed.inject(PedidosService)
      .listar()
      .subscribe({ error: (e) => (error = e) });

    http
      .expectOne('/pedidos')
      .flush(
        { detail: 'Falta el token o no es válido' },
        { status: 401, statusText: 'Unauthorized' },
      );

    expect(error).toBeInstanceOf(HttpErrorResponse);
    expect(TestBed.inject(AuthService).autenticado()).toBe(false);
    expect(sessionStorage.getItem('panel.token')).toBeNull();
    expect(navigate).toHaveBeenCalledWith(['/login']);
  });

  it('never sends the token to another origin', () => {
    TestBed.inject(HttpClient).get('https://otro-sitio.com/datos').subscribe();

    const req = http.expectOne('https://otro-sitio.com/datos');
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush({});
  });

  it('refuses to log in an account that is not a restaurant', () => {
    sessionStorage.clear();
    const auth = TestBed.inject(AuthService);
    let error: unknown;
    auth.login('ana@ej.com', 'clave-segura-1').subscribe({ error: (e) => (error = e) });

    http
      .expectOne('/auth/login')
      .flush({ token: tokenDePrueba('CLIENTE'), tipo: 'Bearer', expiraEnSegundos: 3600 });

    expect((error as Error).message).toBe('Este panel es solo para restaurantes');
    expect(sessionStorage.getItem('panel.token')).toBeNull();
  });
});
