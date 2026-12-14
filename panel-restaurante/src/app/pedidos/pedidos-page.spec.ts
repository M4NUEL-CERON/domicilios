import { HttpErrorResponse } from '@angular/common/http';
import { registerLocaleData } from '@angular/common';
import localeEsCo from '@angular/common/locales/es-CO';
import { LOCALE_ID } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { pedidoDePrueba } from '../testing';
import { PedidosPage } from './pedidos-page';
import { PedidosService } from './pedidos.service';

registerLocaleData(localeEsCo);

describe('PedidosPage', () => {
  const nuevo = pedidoDePrueba();
  const entregado = pedidoDePrueba({
    id: 'ffff0000-0000-0000-0000-000000000000',
    estado: 'ENTREGADO',
  });
  // a fake of the HTTP service: the component is tested without any HTTP at all
  const api = { listar: vi.fn(), cambiarEstado: vi.fn() };

  async function mostrar() {
    TestBed.configureTestingModule({
      imports: [PedidosPage],
      // same locale as app.config.ts, so prices read "$ 56.000" as the restaurant sees them
      providers: [
        { provide: PedidosService, useValue: api },
        { provide: LOCALE_ID, useValue: 'es-CO' },
      ],
    });
    const fixture = TestBed.createComponent(PedidosPage);
    await fixture.whenStable();
    return fixture;
  }

  const texto = (el: HTMLElement) => el.textContent?.replace(/\s+/g, ' ').trim() ?? '';

  beforeEach(() => {
    vi.resetAllMocks();
    api.listar.mockReturnValue(of([nuevo, entregado]));
  });

  it('shows the orders in progress with their next step and counts the closed ones', async () => {
    const fixture = await mostrar();
    const el: HTMLElement = fixture.nativeElement;

    const tarjetas = el.querySelectorAll('article');
    expect(tarjetas.length).toBe(1);
    expect(texto(tarjetas[0])).toContain('#a1b2c3d4');
    expect(texto(tarjetas[0])).toContain('2 × Ajiaco');
    expect(texto(tarjetas[0])).toContain('$ 56.000');
    expect(texto(tarjetas[0].querySelector('button')!)).toBe('Confirmar');
    expect(texto(el)).toContain('1 pedidos entregados o cancelados');
  });

  it('moves an order to its next state and updates the card', async () => {
    api.cambiarEstado.mockReturnValue(of({ ...nuevo, estado: 'CONFIRMADO' }));
    const fixture = await mostrar();
    const el: HTMLElement = fixture.nativeElement;

    el.querySelector<HTMLButtonElement>('article button')!.click();
    await fixture.whenStable();

    expect(api.cambiarEstado).toHaveBeenCalledWith(nuevo.id, 'CONFIRMADO');
    expect(texto(el.querySelector('article .estado')!)).toBe('CONFIRMADO');
    expect(texto(el.querySelector('article button')!)).toBe('Enviar');
  });

  it('shows the RFC 9457 detail the API sends back and reloads the list', async () => {
    api.cambiarEstado.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 409,
            error: {
              type: 'about:blank',
              title: 'Conflict',
              status: 409,
              detail: 'Un pedido CANCELADO no puede pasar a CONFIRMADO',
            },
          }),
      ),
    );
    const fixture = await mostrar();
    const el: HTMLElement = fixture.nativeElement;
    api.listar.mockReturnValue(of([{ ...nuevo, estado: 'CANCELADO' }, entregado])); // what the server has now

    el.querySelector<HTMLButtonElement>('article button')!.click();
    await fixture.whenStable();

    expect(texto(el.querySelector('[role=alert]')!)).toBe(
      'Un pedido CANCELADO no puede pasar a CONFIRMADO',
    );
    expect(api.listar).toHaveBeenCalledTimes(2);
    expect(el.querySelectorAll('article').length).toBe(0);
    expect(texto(el)).toContain('2 pedidos entregados o cancelados');
  });
});
