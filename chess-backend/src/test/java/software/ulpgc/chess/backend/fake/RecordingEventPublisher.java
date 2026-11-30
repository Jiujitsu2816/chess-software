package software.ulpgc.chess.backend.fake;

import software.ulpgc.chess.backend.application.dto.RoomEvent;
import software.ulpgc.chess.backend.application.port.out.RoomEventPublisher;

import java.util.ArrayList;
import java.util.List;

/** Test double that records published events instead of sending them. */
public class RecordingEventPublisher implements RoomEventPublisher {
    public final List<String> types = new ArrayList<>();

    @Override public void publish(String roomId, RoomEvent event) { types.add(event.type()); }
}
