package software.ulpgc.chess.frontend.ui.console;

import software.ulpgc.chess.core.model.Position;
import software.ulpgc.chess.frontend.application.port.GameService;

import java.io.PrintStream;
import java.util.Locale;
import java.util.Scanner;

/** Console UI (input adapter): reads commands and displays results, delegating to the GameService port. */
public class ConsoleGame {
    private final Scanner input;
    private final PrintStream output;
    private final GameService game;

    public ConsoleGame(Scanner input, PrintStream output, GameService game) {
        this.input = input;
        this.output = output;
        this.game = game;
    }

    public void run() {
        output.println("Chess console prototype. Type help for commands.");
        output.println("Full rules: castling (move the king two squares), en passant, promotion to queen.");
        showBoard();
        while (true) {
            output.print(game.activeColor() + "> ");
            output.flush();
            if (!input.hasNextLine()) return;
            String line = input.nextLine().strip();
            if (line.isEmpty()) continue;
            String[] command = line.split("\\s+", 2);
            String name = command[0].toLowerCase(Locale.ROOT);
            String argument = command.length == 2 ? command[1] : "";
            try {
                switch (name) {
                    case "quit", "exit" -> {
                        requireNoArgument(argument);
                        output.println("Goodbye!");
                        return;
                    }
                    case "help" -> {
                        requireNoArgument(argument);
                        output.println("move e2 e4  - move a piece (or type e2 e4)");
                        output.println("board       - display the board");
                        output.println("fen <FEN>   - load a position and its active color");
                        output.println("new         - start again");
                        output.println("quit        - exit");
                    }
                    case "board" -> {
                        requireNoArgument(argument);
                        showBoard();
                    }
                    case "new" -> {
                        requireNoArgument(argument);
                        game.newGame();
                        showBoard();
                    }
                    case "fen" -> {
                        game.loadFen(argument);
                        output.println("Position loaded with its castling rights and en passant square.");
                        showBoard();
                    }
                    case "move" -> move(argument);
                    default -> {
                        if (name.matches("[a-h][1-8]")) move(line);
                        else throw new IllegalArgumentException("Unknown command. Type help.");
                    }
                }
            } catch (IllegalArgumentException exception) {
                output.println("Error: " + exception.getMessage());
            }
        }
    }

    private void move(String argument) {
        String[] coordinates = argument.toLowerCase(Locale.ROOT).split("\\s+");
        if (coordinates.length != 2) throw new IllegalArgumentException("Use: move e2 e4");
        game.move(Position.fromNotation(coordinates[0]), Position.fromNotation(coordinates[1]));
        showBoard();
    }

    private void showBoard() {
        output.print(game.board());
        switch (game.status()) {
            case CHECKMATE -> output.println("Checkmate! " + game.activeColor().opposite() + " wins. Type new to play again.");
            case STALEMATE -> output.println("Stalemate: draw. Type new to play again.");
            case ONGOING -> { if (game.inCheck()) output.println("Check!"); }
        }
    }

    private void requireNoArgument(String argument) {
        if (!argument.isEmpty()) throw new IllegalArgumentException("This command takes no arguments");
    }
}
