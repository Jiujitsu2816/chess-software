package software.ulpgc.chess.backend.config;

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
 * Composition root: the only class that knows every adapter. Reads the configuration,
 * plugs the adapters into the use cases and starts the server.
 * Environment: CHESS_BACKEND_PORT (7070), CHESS_DB_PATH (chess.db), CHESS_ALLOWED_ORIGIN (http://localhost:8081).
 */
public class BackendMain {
    public static void main(String[] args) {
        int port = Integer.parseInt(env("CHESS_BACKEND_PORT", "7070"));
        String databasePath = env("CHESS_DB_PATH", "chess.db");

        ObjectMapper json = new ObjectMapper();
        Database database = new Database(databasePath);
        WebSocketRoomEventPublisher realtime = new WebSocketRoomEventPublisher(json);
        RoomService rooms = new RoomService(new SqliteUserRepository(database), new SqliteRoomRepository(database),
                realtime, new SecureIdGenerator(), Clock.systemUTC());

        new HttpApi(rooms, realtime, env("CHESS_ALLOWED_ORIGIN", "http://localhost:8081")).create(json).start(port);
        System.out.println("Chess backend on http://localhost:" + port + " (database: " + databasePath + ")");
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
