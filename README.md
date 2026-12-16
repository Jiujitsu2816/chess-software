git # Chess rooms

Sistema de salas para jugar al ajedrez entre dos personas. Un frontend web y un backend Java
independientes se comunican por HTTP y WebSocket; las partidas se guardan en SQLite.
Proyecto de *Ingeniería de Software 2* (ULPGC).

**Qué permite:** registrarse con un nombre, crear una sala y compartir su código, unirse por código
o desde la lista de salas, jugar con todas las reglas del ajedrez, chatear, ver si el rival está
conectado, y abrir cualquier partida (en curso o terminada) para verla o revisar su histórico,
también después de reiniciar el backend o recargar la página.

## Capturas

| Unirse a una sala | Partida en curso: enroque, última jugada, presencia y chat |
|---|---|
| ![Unirse a una sala](docs/screenshots/1-unirse-a-sala.png) | ![Partida en curso](docs/screenshots/2-partida-en-curso.png) |

| Lista de partidas registradas | Histórico de una partida terminada (como espectador) |
|---|---|
| ![Lista de partidas](docs/screenshots/3-lista-de-partidas.png) | ![Histórico](docs/screenshots/4-historico-partida.png) |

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
| `CHESS_BACKEND_URL` | `http://localhost:7070` | Dónde busca la página al backend (se sirve en `/config.js`) |

Si cambias un puerto, cambia también la variable que lo referencia en la otra aplicación
(`CHESS_ALLOWED_ORIGIN` en el backend, `CHESS_BACKEND_URL` en el frontend).
Para empezar con la base de datos vacía, borra `chess.db` con el backend parado.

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
| `chess-frontend` | Página web (`src/main/resources/web`) y un servidor mínimo que la entrega junto a `/config.js` |

El navegador nunca toca la base de datos: todo pasa por la API del backend.

## Contrato de comunicación

Errores: `{"error": "<código>", "message": "<texto>"}`. Las rutas marcadas con 🔒 necesitan la cabecera
`Authorization: Bearer <token>`, que se obtiene al registrarse.

| Petición | Cuerpo | Respuesta |
|---|---|---|
| `POST /api/users` | `{"name": "Alice"}` | `201 {id, name, token}` |
| `GET /api/rooms` | — | `200 [{id, code, status, white, black, moves}]` las 20 salas más recientes; `white` y `black` son `{id, name}` |
| 🔒 `POST /api/rooms` | — | `201 RoomView` |
| 🔒 `POST /api/rooms/join` | `{"code": "ABC123"}` | `200 RoomView` |
| `GET /api/rooms/{id}` | — | `200 RoomView` |
| 🔒 `POST /api/rooms/{id}/moves` | `{"from": "e2", "to": "e4", "promotion": "QUEEN"}` (`promotion` opcional) | `200 RoomView` |
| `GET /api/rooms/{id}/moves` | — | `200 [{ply, color, from, to, promotion, playedAt}]` |
| 🔒 `POST /api/rooms/{id}/messages` | `{"text": "hola"}` | `201 {author, text, sentAt}` |
| `WS /ws?roomId={id}&token={token}` | — | eventos `{type, room, message, online}` (sin token, o con uno inválido: espectador) |

**RoomView:** `{id, code, status, white, black, activeColor, check, result, endReason, placement, moves}`.

- `status` es `WAITING_FOR_OPPONENT`, `IN_PROGRESS` o `FINISHED`.
- `result` (`WHITE_WINS`, `BLACK_WINS`, `DRAW`) y `endReason` (`CHECKMATE`, `STALEMATE`) valen `null` mientras se juega.
- `placement` es la disposición FEN de las piezas, con la que el cliente dibuja el tablero.

**Eventos WebSocket:** `player_joined`, `move_played` y `game_over` llevan `room`; `chat` lleva `message`;
`presence` lleva `online`, los ids de los usuarios conectados, y se envía cada vez que alguien entra o se va.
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
| `internal_error` (fallo inesperado, por ejemplo de la base de datos) | 500 |

Un cuerpo que no es JSON válido, o al que le faltan campos, responde `400 invalid_request`.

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
│   └── out/                    persistence/ (SQLite), realtime/ (WebSocket y presencia), random/ (IDs y tokens)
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
├── application/game-controller.js   casos de uso: registrarse, crear/unirse/abrir sala, mover, chatear, refrescar
├── adapter/http-game-service.js     GameService con fetch
├── adapter/room-events.js           RoomEvents con WebSocket
└── ui/board-view.js, ui/app.js      UI: dibuja y reenvía clics; app.js elige los adaptadores y guarda la sesión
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
2. Bob escribe el código o pulsa *Join* en la lista de salas recientes.
3. La partida empieza: Alice juega con blancas, Bob con negras (su tablero se muestra girado), y ambos reciben `player_joined`.
4. Cualquiera puede pulsar *Open* en una sala ocupada o terminada para verla en directo o revisar su histórico, sin poder mover ni escribir.

## Idea propia: chat de sala, presencia y reconexión

- **Chat** entre los dos jugadores, enviado por REST y repartido por el mismo WebSocket que los movimientos.
  Encaja con el objetivo de "poner en contacto a usuarios": sin él, quedar para jugar o felicitar al rival
  requiere otra herramienta. Reutiliza la infraestructura existente (un caso de uso y un tipo de evento).
- **Presencia:** un punto verde junto a cada jugador indica si está conectado; si el rival cierra la página,
  aparece *(offline)*.
- **Reconexión:** la etiqueta *live* / *offline* muestra el estado de la propia conexión. El botón **Refresh**
  recarga la sala y reabre el WebSocket, y al recargar la página (F5) se recuperan la sesión y la sala.
  Así se cubre el caso de "usuario desconectado" del enunciado por los dos lados.

## Reglas de ajedrez implementadas

`chess-core` valida todos los movimientos: patrones de cada pieza, caminos bloqueados, turnos, prohibición de
dejar el propio rey en jaque (por eso el rey nunca se captura), enroque corto y largo con todas sus condiciones,
captura al paso, promoción (dama por defecto), y fin de partida por jaque mate o ahogado.

**No implementado:** tablas por 50 movimientos, por triple repetición o por material insuficiente, abandono
y oferta de tablas.

## Requisitos funcionales del enunciado

| # | Requisito | Dónde se cumple |
|---|---|---|
| 1 | Tablero, crear o elegir sala | `web/js/ui/board-view.js`, panel *Rooms* |
| 2 | Backend independiente | `mvn -pl chess-backend exec:java` (`BackendMain`) |
| 3 | Comunicación documentada | HTTP + WebSocket, sección *Contrato* |
| 4 | Contrato documentado | Rutas, cuerpos JSON, eventos y errores en este README |
| 5 | Backend hexagonal | `domain`, `port/in`, `port/out`, `service`, `adapter` |
| 6 | Frontend hexagonal ligero | `ui` (entrada), `port.js`, `adapter/*.js` |
| 7 | Registro persistente | SQLite: sala, jugadores, movimientos, fechas; el estado se reconstruye al cargar |
| 8 | Poner usuarios en contacto | Código de sala y lista de salas recientes |
| 9 | Consultar estado o histórico | `GET /api/rooms/{id}`, `GET /api/rooms/{id}/moves`, botón *Open* |
| 10 | Errores | Sala inexistente (404), movimiento inválido (422), datos incompletos o JSON inválido (400), usuario desconectado (presencia, *offline*, Refresh, recarga de página) |
| 11 | Configuración documentada | Tabla de variables de entorno en *Compilar y ejecutar* |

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
| `chess-backend` | 28 | Dominio, casos de uso con dobles, SQLite tras reabrir el fichero, API HTTP real, errores (JSON inválido, datos que faltan), chat, presencia con dos WebSockets reales |
| Frontend JS | 26 | Tablero, controlador con dobles de los puertos (espectador, restaurar sesión, token caducado, presencia, reconexión), adaptadores HTTP y WebSocket |

**Manual, con tres navegadores** (automatizada con Playwright durante el desarrollo; de ahí salen las capturas):

1. Código de sala inexistente: *"No room with code ZZZZZZ"*.
2. Alice crea la sala y Bob se une desde la lista. Bob ve el tablero girado, y los dos se ven conectados.
3. Siete jugadas con clics, incluido el enroque `e1`→`g1`. Un movimiento ilegal (`f6`→`f3` de caballo) muestra
   *"knight cannot move from f6 to f3"* y no cambia nada. Los dos tableros y el chat se sincronizan.
4. Bob cierra la página: Alice ve *Bob (offline)*. Bob vuelve a abrirla y recupera la sesión, la sala y las 7 jugadas.
5. Se para el backend: aparece *"Connection lost. Press Refresh."*. Se arranca de nuevo y, tras Refresh,
   las jugadas vuelven desde SQLite y la siguiente jugada llega en vivo.
6. Mate del pastor en otra sala: los dos ven *"Checkmate: White wins"*. Carol, una tercera usuaria, abre esa
   partida desde la lista y revisa su histórico como espectadora, sin poder mover ni escribir.

## Límites conocidos

- Sin cuentas ni contraseñas: la identidad es un token aleatorio guardado en `sessionStorage`. Sobrevive a recargar
  la pestaña, pero no a cerrarla: en otra pestaña eres otro usuario. Por eso dos pestañas sirven para simular dos jugadores.
- El chat no se guarda: solo lo ven quienes están en la sala en ese momento.
- Un solo proceso de backend con SQLite local. No escala horizontalmente.
- La reconexión del WebSocket es manual (botón Refresh o recargar la página).
- La lista de salas muestra solo las 20 más recientes.

## Recorrido de 20 minutos por el código

| Min. | Fichero | Qué contar |
|---|---|---|
| 0–3 | Este README, diagrama | Dos aplicaciones, un contrato, una base de datos |
| 3–7 | `chess-core/.../ChessGame.java`, `MoveRules.java` | Cómo se valida un movimiento: patrón → probar en copia → ¿rey en jaque? → aplicar → ¿mate o ahogado? |
| 7–9 | `backend/domain/Room.java` | La sala reconstruye la partida a partir de sus movimientos; turnos y participantes |
| 9–12 | `port/in/RoomUseCases.java`, `service/RoomService.java`, `port/out/*` | Casos de uso que solo dependen de puertos |
| 12–14 | `adapter/in/web/HttpApi.java`, `adapter/out/persistence/SqliteRoomRepository.java` | Los adaptadores traducen; `BackendMain` los conecta |
| 14–17 | `web/js/application/game-controller.js`, `adapter/*.js` | El hexágono del frontend: clics → caso de uso → puerto → HTTP/WebSocket; presencia y reconexión |
| 17–20 | `RoomServiceTest.java`, `controller.test.js` | Sustituir adaptadores por dobles sin tocar los casos de uso; demo en dos navegadores |
