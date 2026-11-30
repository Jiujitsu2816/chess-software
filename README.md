# Chess rooms

Sistema de salas para jugar al ajedrez entre dos personas. Un frontend web y un backend Java
independientes se comunican por HTTP y WebSocket; las partidas se guardan en SQLite.
Proyecto de *Ingeniería de Software 2* (ULPGC).

**Qué permite:** registrarse con un nombre, crear una sala y compartir su código, unirse por código
o desde la lista de salas abiertas, jugar con todas las reglas del ajedrez, chatear en la sala y
consultar el histórico de cualquier partida, también después de reiniciar el backend.

## Capturas

| Unirse a una sala | Partida en curso (enroque y chat) | Partida terminada e histórico |
|---|---|---|
| ![Unirse a una sala](docs/screenshots/1-unirse-a-sala.png) | ![Partida en curso](docs/screenshots/2-partida-en-curso.png) | ![Partida terminada](docs/screenshots/3-partida-terminada.png) |

## Compilar y ejecutar

Requisitos: **JDK 21** o superior y **Maven 3.9** o superior. Node.js 18+ solo para los tests del frontend.

```bash
mvn clean install
```

```bash
mvn -pl chess-backend exec:java
```

```bash
mvn -pl chess-frontend exec:java
```

Abre http://localhost:8081 en dos navegadores (o una ventana normal y otra privada) para simular dos usuarios.

| Variable de entorno | Por defecto | Para qué |
|---|---|---|
| `CHESS_BACKEND_PORT` | `7070` | Puerto HTTP y WebSocket del backend |
| `CHESS_DB_PATH` | `chess.db` | Fichero SQLite (se crea solo, relativo al directorio de arranque) |
| `CHESS_ALLOWED_ORIGIN` | `http://localhost:8081` | Único origen aceptado por CORS |
| `CHESS_FRONTEND_PORT` | `8081` | Puerto del servidor de la página web |

Dependencias (las descarga Maven): Javalin 6 (HTTP y WebSocket), Jackson (JSON), sqlite-jdbc, JUnit 5.

## Arquitectura de sistemas

```mermaid
flowchart LR
    Browser["Frontend web<br/>(HTML + JS, puerto 8081)"]
    subgraph Backend ["Backend (Java, puerto 7070)"]
      Api["Adaptador HTTP / WebSocket"] --> Service["Casos de uso"] --> Domain["Dominio + reglas (chess-core)"]
      Service --> Repo["Adaptador SQLite"]
    end
    Browser -- "REST JSON /api/..." --> Api
    Api -- "eventos WebSocket /ws" --> Browser
    Repo --> DB[("chess.db")]
```

| Módulo Maven | Responsabilidad |
|---|---|
| `chess-core` | Reglas del ajedrez, sin dependencias: tablero, piezas, `MoveRules`, `ChessGame`, FEN |
| `chess-backend` | Salas, usuarios, persistencia y API. Es el único que valida y guarda partidas |
| `chess-frontend` | Página web (`src/main/resources/web`) y un servidor mínimo que la entrega |

El navegador nunca toca la base de datos: todo pasa por la API del backend.

## Contrato de comunicación

Errores: `{"error": "<código>", "message": "<texto>"}`. Las rutas marcadas con 🔒 necesitan la cabecera
`Authorization: Bearer <token>`, que se obtiene al registrarse.

| Petición | Cuerpo | Respuesta |
|---|---|---|
| `POST /api/users` | `{"name": "Alice"}` | `201 {id, name, token}` |
| `GET /api/rooms` | — | `200 [{id, code, hostName}]` salas esperando rival |
| 🔒 `POST /api/rooms` | — | `201 RoomView` |
| 🔒 `POST /api/rooms/join` | `{"code": "ABC123"}` | `200 RoomView` |
| `GET /api/rooms/{id}` | — | `200 RoomView` |
| 🔒 `POST /api/rooms/{id}/moves` | `{"from": "e2", "to": "e4", "promotion": "QUEEN"}` (`promotion` opcional) | `200 RoomView` |
| `GET /api/rooms/{id}/moves` | — | `200 [{ply, color, from, to, promotion, playedAt}]` |
| 🔒 `POST /api/rooms/{id}/messages` | `{"text": "hola"}` | `201 {author, text, sentAt}` |
| `WS /ws?roomId={id}` | — | eventos `{type, room, message}` |

**RoomView:** `{id, code, status, white, black, activeColor, check, result, endReason, placement, moves}`.

- `status` es `WAITING_FOR_OPPONENT`, `IN_PROGRESS` o `FINISHED`.
- `result` (`WHITE_WINS`, `BLACK_WINS`, `DRAW`) y `endReason` (`CHECKMATE`, `STALEMATE`) valen `null` mientras se juega.
- `placement` es la disposición FEN de las piezas, con la que el cliente dibuja el tablero.

**Eventos WebSocket:** `player_joined`, `move_played` y `game_over` llevan `room`; `chat` lleva `message`.
Si la sala no existe, la conexión se cierra con el código 4404.

**Errores:**

| Código | Estado HTTP |
|---|---|
| `invalid_request` | 400 |
| `unauthorized` | 401 |
| `not_participant` | 403 |
| `room_not_found` | 404 |
| `room_full`, `same_player`, `game_not_started`, `game_over`, `not_your_turn` | 409 |
| `illegal_move` | 422 |

## Arquitectura hexagonal del backend

```text
chess-backend/src/main/java/software/ulpgc/chess/backend/
├── domain/                     Room, Move, User, GameStatus, BackendException
├── application/
│   ├── port/in/RoomUseCases    puerto de entrada: lo que un cliente puede pedir
│   ├── port/out/               UserRepository, RoomRepository, RoomEventPublisher, IdGenerator
│   ├── service/RoomService     implementa los casos de uso usando solo puertos
│   └── dto/                    RoomView, MoveView, ChatMessage... (lo que viaja al cliente)
├── adapter/
│   ├── in/web/HttpApi          rutas HTTP y WebSocket → casos de uso; errores → códigos HTTP
│   └── out/                    persistence/ (SQLite), realtime/ (WebSocket), random/ (IDs y tokens)
└── config/BackendMain          raíz de composición: conecta adaptadores y casos de uso
```

Las dependencias apuntan hacia dentro: `domain` no importa nada del backend, y `RoomService` no
conoce Javalin, SQL ni JSON. Así se cumplen los principios SOLID:

- **S (responsabilidad única):** cada adaptador traduce una sola tecnología.
- **D (inversión de dependencias):** el servicio depende de las interfaces `port/out`, no de las clases que las implementan.
- **O (abierto/cerrado):** para cambiar SQLite por otra base de datos basta con escribir otro `RoomRepository`; no hay que tocar el caso de uso.

**Sustitución por dobles:** `RoomServiceTest` ejecuta todos los casos de uso con repositorios en memoria
y un publicador que solo registra eventos (`src/test/.../fake`). `HttpApiTest` levanta el servidor real
con esos mismos dobles.

## Arquitectura hexagonal ligera del frontend

```text
chess-frontend/src/main/resources/web/js/
├── domain/board.js                  lee la disposición FEN y nombra casillas (sin DOM ni red)
├── application/port.js              contratos GameService y RoomEvents
├── application/game-controller.js   casos de uso: registrarse, crear/unirse, mover, chatear, refrescar
├── adapter/http-game-service.js     GameService con fetch
├── adapter/room-events.js           RoomEvents con WebSocket
└── ui/board-view.js, ui/app.js      UI: dibuja y reenvía clics; app.js elige los adaptadores
```

La UI nunca construye peticiones: llama al controlador, y el controlador solo usa los puertos.
Los tests (`chess-frontend/src/test/js`) sustituyen ambos adaptadores por dobles.

## Modelo de datos

```text
users(id, name, token UNIQUE, created_at)
rooms(id, code UNIQUE, white_id → users, black_id → users | NULL, created_at)
moves(room_id → rooms, ply, color, from_square, to_square, promotion | NULL, played_at)   PK(room_id, ply)
```

El tablero no se guarda. Al cargar una sala se reconstruye la partida aplicando los movimientos guardados
con las mismas reglas, así que la posición, el jaque o el mate nunca pueden contradecir al histórico.

## Conectar usuarios

1. Alice crea una sala y recibe un código de 6 caracteres (sin `0/O` ni `1/I`, para poder dictarlo).
2. Bob escribe el código o pulsa *Join* en la lista de salas abiertas.
3. La partida empieza: Alice juega con blancas, Bob con negras, y ambos reciben `player_joined`.

## Idea propia: chat de sala, conexión en vivo y botón Refresh

- **Chat** entre los dos jugadores, enviado por REST y repartido por el mismo WebSocket que los movimientos.
  Encaja con el objetivo de "poner en contacto a usuarios": sin él, quedar para jugar o felicitar al rival
  requiere otra herramienta. Reutiliza la infraestructura existente (un caso de uso y un tipo de evento).
- **Estado de la conexión** (*live* / *offline*). Si se cae el WebSocket o el backend, la página lo indica.
  El botón **Refresh** recarga la sala desde el backend y reabre la conexión. Así se cubre el caso de
  "usuario desconectado" del enunciado.

## Reglas de ajedrez implementadas

`chess-core` valida todos los movimientos: patrones de cada pieza, caminos bloqueados, turnos, prohibición de
dejar el propio rey en jaque (por eso el rey nunca se captura), enroque corto y largo con todas sus condiciones,
captura al paso, promoción (dama por defecto), y fin de partida por jaque mate o ahogado.

**No implementado:** tablas por 50 movimientos, por triple repetición o por material insuficiente, abandono
y oferta de tablas.

## Verificación

**Automática:**

```bash
mvn test
```

```bash
node --test chess-frontend/src/test/js/*.test.js
```

| Suite | Tests | Qué comprueba |
|---|---|---|
| `chess-core` | 48 | Reglas (enroque y sus prohibiciones, al paso, promoción, clavadas, mates, ahogado) y FEN |
| `chess-backend` | 25 | Dominio, casos de uso con dobles, SQLite tras reabrir el fichero, API HTTP real, CORS, errores, chat |
| Frontend JS | 22 | Tablero, controlador con dobles de los puertos, adaptadores HTTP y WebSocket |

**Manual, con dos navegadores** (automatizada con Playwright durante el desarrollo; de ahí salen las capturas):

1. Alice crea la sala y Bob la ve en la lista y se une.
2. Siete jugadas con clics, incluido el enroque `e1`→`g1`. Los dos tableros y el chat se sincronizan.
3. Movimiento inválido (`e4`→`e6` de peón): aparece *"pawn cannot move from e4 to e6"* y el tablero no cambia.
4. Se para el backend: las dos páginas muestran *"Connection lost. Press Refresh."* y la etiqueta *offline*.
5. Se arranca de nuevo y se pulsa **Refresh**: vuelven las 7 jugadas desde SQLite, y la siguiente jugada llega en vivo.
6. Mate del pastor en otra sala: los dos ven *"Checkmate: White wins"* y ya no se puede mover.

## Límites conocidos

- Sin cuentas ni contraseñas: la identidad es un token aleatorio que vive en la pestaña. Si recargas la página, entras de nuevo.
- El chat no se guarda: solo lo ven quienes están en la sala en ese momento.
- Un solo proceso de backend con SQLite local. No escala horizontalmente.
- La reconexión del WebSocket es manual, con el botón Refresh.

## Recorrido de 20 minutos por el código

| Min. | Fichero | Qué contar |
|---|---|---|
| 0–3 | Este README, diagrama | Dos aplicaciones, un contrato, una base de datos |
| 3–7 | `chess-core/.../ChessGame.java`, `MoveRules.java` | Cómo se valida un movimiento: patrón → probar en copia → ¿rey en jaque? → aplicar → ¿mate o ahogado? |
| 7–9 | `backend/domain/Room.java` | La sala reconstruye la partida a partir de sus movimientos; turnos y participantes |
| 9–12 | `port/in/RoomUseCases.java`, `service/RoomService.java`, `port/out/*` | Casos de uso que solo dependen de puertos |
| 12–14 | `adapter/in/web/HttpApi.java`, `adapter/out/persistence/SqliteRoomRepository.java` | Los adaptadores traducen; `BackendMain` los conecta |
| 14–17 | `web/js/application/game-controller.js`, `adapter/*.js` | El hexágono del frontend: clics → caso de uso → puerto → HTTP/WebSocket |
| 17–20 | `RoomServiceTest.java`, `controller.test.js` | Sustituir adaptadores por dobles sin tocar los casos de uso; demo en dos navegadores |
