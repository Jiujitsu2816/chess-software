package software.ulpgc.chess.frontend.ui.console;

import org.junit.jupiter.api.Test;
import software.ulpgc.chess.core.model.Board;
import software.ulpgc.chess.core.model.ChessGame;
import software.ulpgc.chess.core.model.Piece;
import software.ulpgc.chess.core.model.Position;
import software.ulpgc.chess.frontend.application.port.GameService;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.*;

/** Shows that the UI works against a test double of the GameService port, without any real adapter. */
class ConsoleGameTest {

    static class FakeGameService implements GameService {
        final List<String> moves = new ArrayList<>();
        int newGames;

        @Override public void newGame() { newGames++; }
        @Override public void loadFen(String fen) { throw new IllegalArgumentException("Invalid FEN: test"); }
        @Override public void move(Position from, Position to) { moves.add(from + "-" + to); }
        @Override public Board board() { return new Board(); }
        @Override public Piece.Color activeColor() { return Piece.Color.WHITE; }
        @Override public ChessGame.Status status() { return ChessGame.Status.ONGOING; }
        @Override public boolean inCheck() { return false; }
    }

    @Test
    void delegatesCommandsToTheServicePort() {
        FakeGameService service = new FakeGameService();
        String output = run(service, "move e2 e4\ne7 e5\nnew\nfen bad\nquit\n");

        assertEquals(List.of("e2-e4", "e7-e5"), service.moves);
        assertEquals(1, service.newGames);
        assertTrue(output.contains("Error: Invalid FEN: test"));
        assertTrue(output.contains("Goodbye!"));
    }

    @Test
    void reportsMalformedMoveWithoutCallingTheService() {
        FakeGameService service = new FakeGameService();
        String output = run(service, "move e2\nquit\n");

        assertTrue(service.moves.isEmpty());
        assertTrue(output.contains("Error: Use: move e2 e4"));
    }

    private static String run(GameService service, String commands) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        new ConsoleGame(new Scanner(commands), new PrintStream(bytes, true), service).run();
        return bytes.toString();
    }

    @Test
    void localAdapterReportsCheckmate() {
        GameService local = new software.ulpgc.chess.frontend.adapter.local.LocalGameService(
                new software.ulpgc.chess.core.notation.FenDeserializer());
        String output = run(local, "f2 f3\ne7 e5\ng2 g4\nd8 h4\na2 a3\nquit\n");
        assertTrue(output.contains("Checkmate! BLACK wins."));
        assertTrue(output.contains("Error: The game is over"));
    }
}
