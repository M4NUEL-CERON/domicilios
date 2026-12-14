import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { EstadoPedido, Pedido } from './pedido';

/** pedidos-service's order API. Relative URLs: the dev proxy and the hosting send them to the API. */
@Injectable({ providedIn: 'root' })
export class PedidosService {
  private readonly http = inject(HttpClient);

  /** For a restaurant token, the orders it received, newest first. */
  listar(): Observable<Pedido[]> {
    return this.http.get<Pedido[]>('/pedidos');
  }

  cambiarEstado(id: string, estado: EstadoPedido): Observable<Pedido> {
    return this.http.patch<Pedido>(`/pedidos/${id}/estado`, { estado });
  }
}
