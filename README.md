# Chess rooms

Sistema de salas para jugar partidas de ajedrez entre dos usuarios, con frontend web y
backend separados por un contrato HTTP + WebSocket. Proyecto de *Ingeniería de Software 2*
(ULPGC).

**Estado:** pasos 1 a 5 del enunciado (modelo, contratos, backend hexagonal, frontend
hexagonal ligero y conexión de usuarios por código de sala). Pendiente: idea propia,
capturas definitivas para la entrega y pruebas de reconexión.

## Objetivo

Crear una sala, unirse con su código, jugar una partida desde dos navegadores y consultar
el histórico de movimientos, que se guarda en una base de datos SQLite y sobrevive a reinicios.

## Requisitos y compilación

- JDK 21 o superior, Maven 3.9 o superior, Node.js 18 o superior (solo para los tests JS).

```bash
mvn clean install                      # compila los tres módulos y ejecuta los tests Java
node --test chess-frontend/src/test/js/*.test.js   # tests del frontend web
```

## Ejecución

Backend (puerto 7070, base de datos `chess.db` en el directorio actual):

```bash
mvn -pl chess-backend exec:java -Dexec.mainClass=software.ulpgc.chess.backend.config.BackendMain
```

Frontend web (puerto 8081). En otra terminal:

```bash
mvn -pl chess-frontend exec:java -Dexec.mainClass=software.ulpgc.chess.frontend.Main
```

Abre http://localhost:8081 en dos pestañas o dos navegadores para simular dos usuarios.
Para la consola sin backend: `software.ulpgc.chess.frontend.ConsoleMain`.

Configuración (variables de entorno, todas opcionales):

| Variable | Por defecto | Uso |
|---|---|---|
| `CHESS_BACKEND_PORT` | `7070` | Puerto HTTP y WebSocket del backend |
| `CHESS_DB_PATH` | `chess.db` | Fichero SQLite; se crea solo si no existe |
| `CHESS_ALLOWED_ORIGIN` | `http://localhost:8081` | Único origen permitido por CORS |
| `CHESS_FRONTEND_PORT` | `8081` | Puerto del servidor de ficheros estáticos |

La URL del backend se puede cambiar en la propia página (campo *Backend*).

## Arquitectura de sistemas

```mermaid
flowchart LR
    subgraph Navegador
      UI[Frontend web<br/>HTML + JS]
    end
    subgraph Backend
      API[HTTP / WebSocket<br/>Javalin]
      APP[Casos de uso<br/>RoomService]
      DOM[Dominio<br/>Room, Move, User]
      DB[(SQLite<br/>chess.db)]
    end
    CORE[chess-core<br/>reglas de movimiento]
    UI -- "REST JSON /api" --> API
    UI -- "WebSocket /ws?roomId=" --> API
    API --> APP --> DOM
    APP --> DB
    DOM --> CORE
```

`chess-core` lo usan el backend (validación autoritativa) y el frontend Java de consola.
El navegador no escribe nunca en la base de datos: solo llama al backend.

## Contrato frontend / backend

Todas las respuestas de error tienen la forma `{"error": "<código>", "message": "<texto>"}`.
Las peticiones que requieren identidad llevan `Authorization: Bearer <token>`.

| Método y ruta | Autenticación | Cuerpo | Respuesta |
|---|---|---|---|
| `POST /api/users` | no | `{"name": "Alice"}` | `201 {id, name, token}` |
| `POST /api/rooms` | sí | — | `201 RoomView` (sala con código) |
| `GET /api/rooms` | no | — | `200 [{id, code, hostName}]` salas esperando rival |
| `POST /api/rooms/join` | sí | `{"code": "ABC123"}` | `200 RoomView` |
| `GET /api/rooms/{id}` | no | — | `200 RoomView` |
| `POST /api/rooms/{id}/moves` | sí | `{"from": "e2", "to": "e4", "promotion": "QUEEN"}` (`promotion` opcional) | `200 RoomView` |
| `GET /api/rooms/{id}/moves` | no | — | `200 [{ply, color, from, to, promotion, playedAt}]` |
| `WS /ws?roomId={id}` | no | — | eventos JSON (abajo) |

`RoomView`: `{id, code, status, white, black, activeColor, check, result, endReason, placement, moves}`.
- `status`: `WAITING_FOR_OPPONENT`, `IN_PROGRESS` o `FINISHED`.
- `check`: `true` si el bando al que le toca mover está en jaque.
- `result` (`WHITE_WINS`, `BLACK_WINS`, `DRAW`) y `endReason` (`CHECKMATE`, `STALEMATE`): `null` mientras se juega.
- `placement`: campo de disposición de FEN (ej. `rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR`).

Para enrocar se mueve el rey dos casillas (`e1`→`g1`); la torre se mueve sola. Para promocionar,
`promotion` elige la pieza; si falta, se promociona a dama.

Eventos WebSocket (`/ws?roomId=…`): `{"type": "player_joined" | "move_played" | "game_over", "room": RoomView}`.
Una conexión a una sala inexistente se cierra con el código 4404.

Códigos de error y estado HTTP: `invalid_request` 400, `unauthorized` 401, `not_participant` 403,
`room_not_found` 404, `room_full` / `same_player` / `game_not_started` / `game_over` / `not_your_turn` 409,
`illegal_move` 422.

## Arquitectura hexagonal del backend (`chess-backend`)

| Capa | Paquete | Contenido |
|---|---|---|
| Dominio | `backend.domain` | `Room` (se reconstruye reproduciendo sus movimientos), `Move`, `User`, `GameStatus`, `BackendException` |
| Puertos de entrada | `backend.application.port.in` | `RegisterUserUseCase`, `CreateRoomUseCase`, `JoinRoomUseCase`, `MakeMoveUseCase`, `GetRoomUseCase`, `ListOpenRoomsUseCase`, `GetHistoryUseCase` |
| Puertos de salida | `backend.application.port.out` | `UserRepository`, `RoomRepository`, `RoomEventPublisher`, `IdGenerator` |
| Casos de uso | `backend.application.service` | `RoomService`: implementa todos los puertos de entrada usando solo puertos de salida |
| Adaptador de entrada | `backend.adapter.in.web` | `HttpApi`: rutas Javalin, WebSocket y traducción de errores a HTTP |
| Adaptadores de salida | `backend.adapter.out.persistence` | `SqliteRoomRepository`, `SqliteUserRepository`, `Database` (esquema) |
| | `backend.adapter.out.realtime` | `WebSocketRoomEventPublisher`: conexiones suscritas por sala |
| | `backend.adapter.out.random` | `SecureIdGenerator`: IDs, códigos sin caracteres ambiguos y tokens |
| Composición | `backend.config` | `BackendMain`: lee la configuración y conecta adaptadores con casos de uso |

Reglas de la arquitectura: el dominio y `RoomService` no importan Javalin, SQLite ni JSON.
Las reglas de movimiento viven en `chess-core`, no en el adaptador.

Sustitución por dobles de prueba: `RoomServiceTest` ejecuta todos los casos de uso con
`InMemoryRoomRepository`, `InMemoryUserRepository` y `RecordingEventPublisher` (carpeta
`src/test/.../backend/fake`), sin tocar HTTP ni la base de datos.

## Arquitectura hexagonal ligera del frontend (`chess-frontend`, web)

| Capa | Fichero | Responsabilidad |
|---|---|---|
| Dominio del tablero | `js/domain/board.js` | Parsea la disposición FEN y convierte casillas (sin DOM ni red) |
| Puerto de servicio | `js/application/port.js` | Contrato `GameService` y `RoomEvents` que necesita la aplicación |
| Casos de uso | `js/application/game-controller.js` | Registrarse, crear/unirse a sala, seleccionar y mover, recibir eventos |
| Adaptador HTTP | `js/adapter/http-game-service.js` | Implementa `GameService` con `fetch`; convierte errores en `GameServiceError` |
| Adaptador WebSocket | `js/adapter/room-events.js` | Implementa `RoomEvents`; mantiene el tablero sincronizado |
| Adaptador de entrada (UI) | `js/ui/board-view.js`, `js/ui/app.js` | Dibuja el tablero y los formularios; `app.js` es el punto de composición |
| Servidor de ficheros | `software.ulpgc.chess.frontend.Main` | Sirve `src/main/resources/web`; no participa en la lógica |

La UI nunca construye peticiones: llama al controlador, y el controlador usa solo el puerto.
Cambiar el backend (por ejemplo, a otro host) requiere solo otro adaptador o la URL configurable.
Los tests (`chess-frontend/src/test/js`) usan dobles de `GameService` y `RoomEvents`, y `fetch`
falso para el adaptador HTTP.

## Modelo de datos

```text
users(id PK, name, token UNIQUE, created_at)
rooms(id PK, code UNIQUE, white_id -> users, black_id -> users NULL, created_at)
moves(room_id -> rooms, ply, color, from_square, to_square, promotion NULL, played_at, PK(room_id, ply))
```

El tablero no se guarda: se reconstruye desde la posición inicial aplicando los movimientos
guardados con las mismas reglas. Así el histórico y la posición no pueden contradecirse, y el
estado (jaque, mate, derechos de enroque, captura al paso) se recalcula al cargar.
Las bases de datos creadas antes de la columna `promotion` se migran solas al arrancar.

## Conexión de usuarios

1. Un usuario crea una sala y recibe un código de 6 caracteres (sin 0/O ni 1/I).
2. Otro usuario lo introduce en *Join*, o pulsa *Join* en la lista de salas abiertas.
3. La partida empieza cuando entra el segundo jugador; ambos reciben `player_joined` por WebSocket.

## Verificación realizada

- `mvn clean install`: 48 tests en `chess-core` (reglas, enroque, al paso, promoción, jaque, mate, ahogado, FEN),
  23 en `chess-backend` y 3 en `chess-frontend`
  (dominio, casos de uso con dobles, persistencia y migración, API HTTP completa, CORS y códigos
  de error). Todos pasan.
- `node --test`: 22 tests del frontend (dominio del tablero, controlador, adaptadores HTTP y WebSocket).
- Prueba de extremo a extremo con dos navegadores (Playwright, Chromium): Alice crea sala,
  Bob se une con el código, juegan 4 movimientos por clics y ambos tableros se sincronizan.
  Un movimiento de peón inválido (e4→e6) muestra el mensaje y no cambia el tablero; una pulsación
  fuera de turno se rechaza en la interfaz.
- Segunda prueba con dos navegadores: enroque corto con clics (rey a g1, torre a f1 en ambos tableros)
  y mate del loco; los dos ven "Checkmate: Black wins" y no se puede seguir moviendo.
- Reinicio del backend: la partida y sus movimientos siguen disponibles en `GET /api/rooms/{id}/moves`.

## Reglas de ajedrez: qué se valida y qué no

Implementado en `chess-core` (`MoveRules` y `ChessGame`), y aplicado por el backend:

- Movimiento de todas las piezas, caminos bloqueados, capturas y turnos.
- **No se puede dejar el propio rey en jaque**: se rechazan los movimientos de piezas clavadas
  y los que ignoran un jaque. Por eso el rey nunca puede ser capturado.
- **Enroque** corto y largo: rey y torre sin mover, casillas intermedias vacías, y el rey no puede
  estar en jaque ni pasar o caer en una casilla atacada.
- **Captura al paso**, solo inmediatamente después del avance doble.
- **Promoción** a dama, torre, alfil o caballo (dama por defecto).
- **Fin de partida**: jaque mate (gana el que da mate) y ahogado (tablas). Después no se aceptan movimientos.

No implementado: tablas por regla de 50 movimientos, triple repetición o material insuficiente,
abandono y oferta de tablas.

## Límites conocidos

- Sin autenticación real: el token es secreto solo por ser aleatorio; no hay cuentas ni contraseñas.
- El token se guarda en memoria del navegador; al recargar la página hay que volver a entrar.
- La conexión WebSocket no se reintenta automáticamente si se cae.
- Sin concurrencia distribuida: un único proceso de backend y SQLite local.
- Errores de conexión mostrados en la interfaz, pero sin reconexión automática del tablero.

## Estructura del repositorio

```text
pom.xml                     POM padre: módulos, versiones, JUnit
chess-core/                 reglas y modelo de ajedrez, sin dependencias de runtime
chess-backend/              backend hexagonal (Javalin, SQLite)
chess-frontend/             frontend web (src/main/resources/web) y consola Java
  └ package.json            configuración para ejecutar los tests JS con node --test
```
