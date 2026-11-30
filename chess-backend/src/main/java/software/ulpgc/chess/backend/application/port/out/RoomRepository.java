package software.ulpgc.chess.backend.application.port.out;

import software.ulpgc.chess.backend.domain.Room;

import java.util.List;
import java.util.Optional;

/** Output port: where rooms and their moves are stored. */
public interface RoomRepository {
    void save(Room room);

    Optional<Room> findById(String id);

    Optional<Room> findByCode(String code);

    /** The most recently created rooms, newest first. */
    List<Room> findRecent(int limit);
}
