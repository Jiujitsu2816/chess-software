/** Implements the RoomEvents port with a WebSocket to the backend. */
export class RoomEventsAdapter {
  constructor(baseUrl, WebSocketImpl = globalThis.WebSocket) {
    this.wsUrl = baseUrl.replace(/\/+$/, "").replace(/^http/, "ws") + "/ws";
    this.WebSocketImpl = WebSocketImpl;
  }

  connect(roomId, onEvent, onClose = () => {}) {
    const socket = new this.WebSocketImpl(`${this.wsUrl}?roomId=${encodeURIComponent(roomId)}`);
    let closedByUs = false;
    socket.onmessage = (message) => {
      try {
        onEvent(JSON.parse(message.data));
      } catch {
        // Ignore malformed frames; Refresh resynchronises the room.
      }
    };
    socket.onclose = () => { if (!closedByUs) onClose(); };
    return () => { closedByUs = true; socket.close(); };
  }
}
