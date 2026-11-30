package software.ulpgc.chess.frontend;

import software.ulpgc.chess.core.notation.FenDeserializer;
import software.ulpgc.chess.frontend.adapter.local.LocalGameService;
import software.ulpgc.chess.frontend.ui.console.ConsoleGame;

import java.util.Scanner;

/** Text frontend for local play without a backend. Same UI port, local adapter. */
public class ConsoleMain {
    public static void main(String[] args) {
        new ConsoleGame(new Scanner(System.in), System.out, new LocalGameService(new FenDeserializer())).run();
    }
}
