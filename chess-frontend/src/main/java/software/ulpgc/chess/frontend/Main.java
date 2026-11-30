package software.ulpgc.chess.frontend;

import io.javalin.Javalin;
import io.javalin.http.staticfiles.Location;

/**
 * Serves the browser frontend (src/main/resources/web). The page talks to the backend directly
 * through its HTTP and WebSocket adapters, so this server only delivers static files.
 *
 * <p>Environment variable (optional): CHESS_FRONTEND_PORT (8081).
 */
public class Main {
    public static void main(String[] args) {
        int port = Integer.parseInt(env("CHESS_FRONTEND_PORT", "8081"));
        Javalin.create(config -> config.staticFiles.add(files -> {
            files.hostedPath = "/";
            files.directory = "/web";
            files.location = Location.CLASSPATH;
        })).start(port);
        System.out.println("Chess frontend on http://localhost:" + port);
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
