import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, map } from 'rxjs';

interface TokenResponse {
  token: string;
  tipo: string;
  expiraEnSegundos: number;
}

interface Claims {
  sub: string;
  rol: string;
  exp: number;
}

const CLAVE = 'panel.token';

/** The JWT payload is base64url JSON. Reading it is fine here: the API, not the browser, verifies the signature. */
function leerClaims(token: string): Claims | null {
  try {
    const base64 = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
    return JSON.parse(atob(base64)) as Claims;
  } catch {
    return null;
  }
}

function vigente(token: string | null): token is string {
  const claims = token ? leerClaims(token) : null;
  return claims !== null && claims.exp * 1000 > Date.now();
}

/** Holds the session as a signal: components and the guard read it, only login/logout write it. */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);

  // shortcut: sessionStorage is readable by any script on the page (XSS); an httpOnly cookie would not be, but the API speaks bearer tokens
  private readonly _token = signal<string | null>(
    vigente(sessionStorage.getItem(CLAVE)) ? sessionStorage.getItem(CLAVE) : null,
  );

  readonly token = this._token.asReadonly();
  readonly autenticado = computed(() => vigente(this._token()));

  /** Fails with an Error if the account is not a restaurant: this panel is only for them. */
  login(email: string, password: string): Observable<void> {
    return this.http.post<TokenResponse>('/auth/login', { email, password }).pipe(
      map(({ token }) => {
        if (leerClaims(token)?.rol !== 'RESTAURANTE') {
          throw new Error('Este panel es solo para restaurantes');
        }
        sessionStorage.setItem(CLAVE, token);
        this._token.set(token);
      }),
    );
  }

  logout(): void {
    sessionStorage.removeItem(CLAVE);
    this._token.set(null);
  }
}
