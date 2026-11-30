package software.ulpgc.chess.backend.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import software.ulpgc.chess.backend.adapter.in.web.HttpApi;
import software.ulpgc.chess.backend.adapter.out.persistence.Database;
import software.ulpgc.chess.backend.adapter.out.persistence.SqliteRoomRepository;
import software.ulpgc.chess.backend.adapter.out.persistence.SqliteUserRepository;
import software.ulpgc.chess.backend.adapter.out.random.SecureIdGenerator;
import software.ulpgc.chess.backend.adapter.out.realtime.WebSocketRoomEventPublisher;
import software.ulpgc.chess.backend.application.service.RoomService;

import java.time.Clock;

/**
 * Composition root of the backend: reads the configuration, wires adapters to use cases and starts HTTP.
 *
 * <p>Environment variables (all optional):
 * CHESS_BACKEND_PORT (7070), CHESS_DB_PATH (chess.db), CHESS_ALLOWED_ORIGIN (http://localhost:8081).
 */
public class BackendMain {
    public static void main(String[] args) {
        int port = Integer.parseInt(env("CHESS_BACKEND_PORT", "7070"));
        String databasePath = env("CHESS_DB_PATH", "chess.db");
        String allowedOrigin = env("CHESS_ALLOWED_ORIGIN", "http://localhost:8081");

        ObjectMapper mapper = new ObjectMapper();
        Database database = new Database(databasePath);
        WebSocketRoomEventPublisher realtime = new WebSocketRoomEventPublisher(value -> {
            try {
                return mapper.writeValueAsString(value);
            } catch (JsonProcessingException exception) {
                throw new IllegalStateException(exception);
            }
        });
        RoomService service = new RoomService(
                new SqliteUserRepository(database),
                new SqliteRoomRepository(database),
                realtime,
                new SecureIdGenerator(),
                Clock.systemUTC());

        new HttpApi(service, service, service, service, service, service, service, realtime, allowedOrigin)
                .create(mapper)
                .start(port);
        System.out.println("Chess backend listening on http://localhost:" + port + " (database: " + databasePath + ")");
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
