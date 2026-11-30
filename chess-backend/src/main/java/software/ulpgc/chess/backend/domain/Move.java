package software.ulpgc.chess.backend.domain;

import software.ulpgc.chess.core.model.Piece;
import software.ulpgc.chess.core.model.Position;

import java.time.Instant;

/** A validated move in a room, numbered from 1 (ply). */
public record Move(int ply, Piece.Color color, Position from, Position to, Instant playedAt) {
}
