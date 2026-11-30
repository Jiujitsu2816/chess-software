package software.ulpgc.chess.frontend;

import io.javalin.Javalin;
import io.javalin.http.staticfiles.Location;

/**
 * Serves the web frontend (src/main/resources/web) and /config.js, which tells the page where the
 * backend is. The page then talks to the backend directly; this server has no game logic.
 * Environment: CHESS_FRONTEND_PORT (8081), CHESS_BACKEND_URL (http://localhost:7070).
 */
public class Main {
    public static void main(String[] args) {
        int port = Integer.parseInt(env("CHESS_FRONTEND_PORT", "8081"));
        String backendUrl = env("CHESS_BACKEND_URL", "http://localhost:7070");
        String config = "export const BACKEND_URL = \"" + backendUrl.replace("\\", "").replace("\"", "") + "\";\n";

        Javalin.create(server -> server.staticFiles.add(files -> {
                    files.hostedPath = "/";
                    files.directory = "/web";
                    files.location = Location.CLASSPATH;
                }))
                .get("/config.js", ctx -> ctx.contentType("text/javascript").result(config))
                .start(port);
        System.out.println("Chess frontend on http://localhost:" + port + " (backend: " + backendUrl + ")");
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
