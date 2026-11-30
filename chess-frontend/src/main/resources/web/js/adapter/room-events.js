/** Implements the RoomEvents port with a WebSocket to the backend. */
export class RoomEventsAdapter {
  constructor(baseUrl, WebSocketImpl = globalThis.WebSocket) {
    this.wsUrl = baseUrl.replace(/\/+$/, "").replace(/^http/, "ws") + "/ws";
    this.WebSocketImpl = WebSocketImpl;
  }

  connect(roomId, token, onEvent, onClose = () => {}) {
    const query = new URLSearchParams({ roomId, ...(token ? { token } : {}) });
    const socket = new this.WebSocketImpl(`${this.wsUrl}?${query}`);
    let closedByUs = false;
    socket.onmessage = (message) => {
      try {
        onEvent(JSON.parse(message.data));
      } catch {
        // Ignore malformed messages; Refresh resynchronises the room.
      }
    };
    socket.onclose = () => { if (!closedByUs) onClose(); };
    return () => { closedByUs = true; socket.close(); };
  }
}
