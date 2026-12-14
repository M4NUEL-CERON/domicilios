import { HttpErrorResponse } from '@angular/common/http';

/** RFC 9457 problem details, as pedidos-service sends them (plus its "errores" list on a 400). */
interface Problema {
  title?: string;
  status?: number;
  detail?: string;
  errores?: { campo: string; mensaje: string }[];
}

/** A sentence the user can read, from whatever the HTTP call failed with. */
export function mensajeDeError(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) return 'No hay conexión con el servidor';
    const problema = (typeof error.error === 'object' ? error.error : null) as Problema | null;
    if (problema?.detail) {
      const campos = problema.errores?.map((e) => `${e.campo}: ${e.mensaje}`).join('; ');
      return campos ? `${problema.detail} (${campos})` : problema.detail;
    }
    return `Error ${error.status}`;
  }
  return error instanceof Error ? error.message : 'Error inesperado';
}
