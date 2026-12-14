import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { mensajeDeError } from '../core/problema';
import { Pedido, SIGUIENTE } from './pedido';
import { PedidosService } from './pedidos.service';

@Component({
  selector: 'app-pedidos-page',
  imports: [CurrencyPipe, DatePipe],
  templateUrl: './pedidos-page.html',
  styleUrl: './pedidos-page.css',
})
export class PedidosPage implements OnInit {
  private readonly api = inject(PedidosService);

  protected readonly pedidos = signal<Pedido[]>([]);
  protected readonly cargando = signal(false);
  protected readonly error = signal<string | null>(null);
  /** Id of the order being moved, to disable its button meanwhile. */
  protected readonly moviendo = signal<string | null>(null);

  // derived state: recomputed only when "pedidos" changes, like useMemo but without a dependency list
  protected readonly activos = computed(() => this.pedidos().filter((p) => SIGUIENTE[p.estado]));
  protected readonly cerrados = computed(() => this.pedidos().filter((p) => !SIGUIENTE[p.estado]));
  protected readonly siguiente = SIGUIENTE;

  ngOnInit(): void {
    this.cargar();
  }

  // shortcut: no live updates, the restaurant presses "Actualizar"; server-sent events from notificaciones-service would push them
  cargar(): void {
    this.cargando.set(true);
    this.error.set(null);
    this.api.listar().subscribe({
      next: (pedidos) => {
        this.pedidos.set(pedidos);
        this.cargando.set(false);
      },
      error: (e: unknown) => {
        this.error.set(mensajeDeError(e));
        this.cargando.set(false);
      },
    });
  }

  avanzar(pedido: Pedido): void {
    const paso = SIGUIENTE[pedido.estado];
    if (!paso) return;
    this.moviendo.set(pedido.id);
    this.error.set(null);
    this.api.cambiarEstado(pedido.id, paso.estado).subscribe({
      next: (actualizado) => {
        // immutable update: a new array, so the signal notices the change
        this.pedidos.update((lista) =>
          lista.map((p) => (p.id === actualizado.id ? actualizado : p)),
        );
        this.moviendo.set(null);
      },
      error: (e: unknown) => {
        // the order probably changed elsewhere (e.g. the client cancelled it): reload so the card shows the truth
        this.moviendo.set(null);
        this.cargar();
        this.error.set(mensajeDeError(e));
      },
    });
  }
}
