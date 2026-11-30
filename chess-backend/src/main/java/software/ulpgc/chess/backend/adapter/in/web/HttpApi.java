package software.ulpgc.chess.backend.adapter.in.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;
import io.javalin.http.Context;
import software.ulpgc.chess.backend.adapter.out.realtime.WebSocketRoomEventPublisher;
import software.ulpgc.chess.backend.application.dto.RoomView;
import software.ulpgc.chess.backend.application.port.in.*;
import software.ulpgc.chess.backend.domain.BackendException;

import java.util.Map;

/**
 * Inbound HTTP and WebSocket adapter. It translates requests into use-case calls and
 * business errors into HTTP status codes. Routes are documented in README.md (Contrato).
 */
public class HttpApi {
    private record RegisterRequest(String name) {}
    private record JoinRequest(String code) {}
    private record MoveRequest(String from, String to, String promotion) {}

    private final RegisterUserUseCase register;
    private final CreateRoomUseCase createRoom;
    private final JoinRoomUseCase joinRoom;
    private final MakeMoveUseCase makeMove;
    private final GetRoomUseCase getRoom;
    private final ListOpenRoomsUseCase listOpenRooms;
    private final GetHistoryUseCase history;
    private final WebSocketRoomEventPublisher realtime;
    private final String allowedOrigin;

    public HttpApi(RegisterUserUseCase register, CreateRoomUseCase createRoom, JoinRoomUseCase joinRoom,
                   MakeMoveUseCase makeMove, GetRoomUseCase getRoom, ListOpenRoomsUseCase listOpenRooms,
                   GetHistoryUseCase history, WebSocketRoomEventPublisher realtime, String allowedOrigin) {
        this.register = register;
        this.createRoom = createRoom;
        this.joinRoom = joinRoom;
        this.makeMove = makeMove;
        this.getRoom = getRoom;
        this.listOpenRooms = listOpenRooms;
        this.history = history;
        this.realtime = realtime;
        this.allowedOrigin = allowedOrigin;
    }

    public Javalin create(ObjectMapper mapper) {
        Javalin app = Javalin.create(config -> {
            config.jsonMapper(new io.javalin.json.JavalinJackson(mapper, false));
            config.bundledPlugins.enableCors(cors -> cors.addRule(rule -> rule.allowHost(allowedOrigin)));
        });

        app.exception(BackendException.class, (exception, ctx) ->
                ctx.status(statusOf(exception.code())).json(Map.of(
                        "error", exception.code().name().toLowerCase(),
                        "message", exception.getMessage())));

        app.post("/api/users", ctx -> {
            RegisterRequest body = ctx.bodyAsClass(RegisterRequest.class);
            ctx.status(201).json(register.register(body.name()));
        });
        app.post("/api/rooms", ctx -> ctx.status(201).json(createRoom.createRoom(token(ctx))));
        app.get("/api/rooms", ctx -> ctx.json(listOpenRooms.listOpenRooms()));
        app.post("/api/rooms/join", ctx -> {
            JoinRequest body = ctx.bodyAsClass(JoinRequest.class);
            ctx.json(joinRoom.joinRoom(token(ctx), body.code()));
        });
        app.get("/api/rooms/{id}", ctx -> ctx.json(getRoom.getRoom(ctx.pathParam("id"))));
        app.post("/api/rooms/{id}/moves", ctx -> {
            MoveRequest body = ctx.bodyAsClass(MoveRequest.class);
            RoomView room = makeMove.makeMove(token(ctx), ctx.pathParam("id"), body.from(), body.to(), body.promotion());
            ctx.json(room);
        });
        app.get("/api/rooms/{id}/moves", ctx -> ctx.json(history.history(ctx.pathParam("id"))));

        app.ws("/ws", ws -> {
            ws.onConnect(ctx -> {
                String roomId = ctx.queryParam("roomId");
                try {
                    getRoom.getRoom(roomId);
                    realtime.subscribe(roomId, ctx);
                } catch (BackendException exception) {
                    ctx.closeSession(4404, exception.getMessage());
                }
            });
            ws.onClose(realtime::unsubscribeAll);
        });
        return app;
    }

    private static String token(Context ctx) {
        String header = ctx.header("Authorization");
        return header != null && header.startsWith("Bearer ") ? header.substring(7).strip() : null;
    }

    private static int statusOf(BackendException.Code code) {
        return switch (code) {
            case INVALID_REQUEST -> 400;
            case UNAUTHORIZED -> 401;
            case NOT_PARTICIPANT -> 403;
            case ROOM_NOT_FOUND -> 404;
            case ROOM_FULL, SAME_PLAYER, GAME_NOT_STARTED, GAME_OVER, NOT_YOUR_TURN -> 409;
            case ILLEGAL_MOVE -> 422;
        };
    }
}
