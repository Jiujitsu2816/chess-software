package software.ulpgc.chess.backend.adapter.in.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.json.JavalinJackson;
import software.ulpgc.chess.backend.adapter.out.realtime.WebSocketRoomEventPublisher;
import software.ulpgc.chess.backend.application.port.in.RoomUseCases;
import software.ulpgc.chess.backend.domain.BackendException;

import java.util.Map;

/**
 * Input adapter: maps the HTTP and WebSocket contract (see README) to the use cases,
 * and business errors to HTTP status codes. No game logic lives here.
 */
public class HttpApi {
    private record NameBody(String name) {}
    private record CodeBody(String code) {}
    private record MoveBody(String from, String to, String promotion) {}
    private record TextBody(String text) {}

    private final RoomUseCases rooms;
    private final WebSocketRoomEventPublisher realtime;
    private final String allowedOrigin;

    public HttpApi(RoomUseCases rooms, WebSocketRoomEventPublisher realtime, String allowedOrigin) {
        this.rooms = rooms;
        this.realtime = realtime;
        this.allowedOrigin = allowedOrigin;
    }

    public Javalin create(ObjectMapper mapper) {
        Javalin app = Javalin.create(config -> {
            config.jsonMapper(new JavalinJackson(mapper, false));
            config.bundledPlugins.enableCors(cors -> cors.addRule(rule -> rule.allowHost(allowedOrigin)));
        });
        app.exception(BackendException.class, (error, ctx) ->
                fail(ctx, status(error.code()), error.code().name().toLowerCase(), error.getMessage()));
        app.exception(JsonProcessingException.class, (error, ctx) ->
                fail(ctx, 400, "invalid_request", "The body must be valid JSON"));
        app.exception(Exception.class, (error, ctx) -> {
            error.printStackTrace();
            fail(ctx, 500, "internal_error", "Unexpected server error");
        });

        app.post("/api/users", ctx -> ctx.status(201).json(rooms.register(ctx.bodyAsClass(NameBody.class).name())));
        app.get("/api/rooms", ctx -> ctx.json(rooms.listRooms()));
        app.post("/api/rooms", ctx -> ctx.status(201).json(rooms.createRoom(token(ctx))));
        app.post("/api/rooms/join", ctx ->
                ctx.json(rooms.joinRoom(token(ctx), ctx.bodyAsClass(CodeBody.class).code())));
        app.get("/api/rooms/{id}", ctx -> ctx.json(rooms.getRoom(ctx.pathParam("id"))));
        app.get("/api/rooms/{id}/moves", ctx -> ctx.json(rooms.history(ctx.pathParam("id"))));
        app.post("/api/rooms/{id}/moves", ctx -> {
            MoveBody move = ctx.bodyAsClass(MoveBody.class);
            ctx.json(rooms.makeMove(token(ctx), ctx.pathParam("id"), move.from(), move.to(), move.promotion()));
        });
        app.post("/api/rooms/{id}/messages", ctx -> ctx.status(201)
                .json(rooms.sendMessage(token(ctx), ctx.pathParam("id"), ctx.bodyAsClass(TextBody.class).text())));

        app.ws("/ws", ws -> {
            ws.onConnect(ctx -> {
                String roomId = ctx.queryParam("roomId");
                try {
                    rooms.getRoom(roomId);
                } catch (BackendException missing) {
                    ctx.closeSession(4404, missing.getMessage());
                    return;
                }
                realtime.subscribe(roomId, userIdOrNull(ctx.queryParam("token")), ctx);
            });
            ws.onClose(realtime::unsubscribe);
        });
        return app;
    }

    private static void fail(Context ctx, int status, String code, String message) {
        ctx.status(status).json(Map.of("error", code, "message", message));
    }

    /** Who is behind a WebSocket: a player with a valid token, or null for a spectator. */
    private String userIdOrNull(String token) {
        if (token == null) return null;
        try {
            return rooms.identify(token).id();
        } catch (BackendException unknownToken) {
            return null;
        }
    }

    private static String token(Context ctx) {
        String header = ctx.header("Authorization");
        return header != null && header.startsWith("Bearer ") ? header.substring(7).strip() : null;
    }

    private static int status(BackendException.Code code) {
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
