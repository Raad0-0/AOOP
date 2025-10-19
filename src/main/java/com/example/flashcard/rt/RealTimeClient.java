package com.example.flashcard.rt;

import io.socket.client.IO;
import io.socket.client.Socket;

public final class RealTimeClient {
    private Socket socket;

    public void connect(String baseUrl) {
        try {
            // Base like http://localhost:3000; socket.io will negotiate ws automatically
            socket = IO.socket(baseUrl);
            socket.connect();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void on(String event, io.socket.emitter.Emitter.Listener listener) {
        if (socket != null) socket.on(event, listener);
    }

    // msgr: remove listeners to prevent duplicates when switching views
    public void off(String event) {
        if (socket != null) socket.off(event);
    }

    //msgr: emit client events (e.g., conv:join / conv:leave)
    public void emit(String event, Object data) {
        if (socket != null) socket.emit(event, data);
    }

    public void close() {
        if (socket != null) socket.close();
    }
}
