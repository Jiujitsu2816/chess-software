package software.ulpgc.chess.frontend;

import software.ulpgc.chess.core.notation.FenDeserializer;
import software.ulpgc.chess.frontend.adapter.local.LocalGameService;
import software.ulpgc.chess.frontend.ui.console.ConsoleGame;

import java.util.Scanner;

/** Composition root of the frontend: chooses the adapters and starts the UI. */
public class Main {
    public static void main(String[] args) {
        new ConsoleGame(new Scanner(System.in), System.out, new LocalGameService(new FenDeserializer())).run();
    }
}
