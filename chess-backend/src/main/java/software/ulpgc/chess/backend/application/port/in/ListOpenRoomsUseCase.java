package software.ulpgc.chess.backend.application.port.in;

import software.ulpgc.chess.backend.application.dto.RoomSummary;

import java.util.List;

public interface ListOpenRoomsUseCase {
    List<RoomSummary> listOpenRooms();
}
