# panel-restaurante

Angular 22 screen for restaurants: log in, see the orders received and move them
`CREADO → CONFIRMADO → EN_CAMINO → ENTREGADO`. Standalone components, signals, plain CSS, no UI library.

```bash
npm ci
npm start                       # http://localhost:4200, proxies /auth and /pedidos to localhost:8080
npx ng test --watch=false       # Vitest
npx ng build                    # dist/panel-restaurante/browser
```

Start the backend first (`docker compose up` at the repository root).

- `src/app/core/`: session (`AuthService`, a signal), the interceptor that adds the bearer token and logs out on
  401, the route guard, and `mensajeDeError` for RFC 9457 problem details.
- `src/app/pedidos/`: the HTTP service and the orders screen.
- `src/app/login/`: the reactive login form.

The API is called with relative URLs (`/pedidos`), so there is no CORS: `ng serve` proxies them in development,
and the hosting rewrites them to the API in production. Screen routes (`/tablero`, `/login`) must never start
like an API path.
