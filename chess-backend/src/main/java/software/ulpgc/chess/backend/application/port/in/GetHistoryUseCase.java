package software.ulpgc.chess.backend.application.port.in;

import software.ulpgc.chess.backend.application.dto.MoveView;

import java.util.List;

public interface GetHistoryUseCase {
    List<MoveView> history(String roomId);
}
