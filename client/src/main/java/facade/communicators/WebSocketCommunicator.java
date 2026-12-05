package facade.communicators;

import com.google.gson.Gson;
import ui.ServerMessageObserver;
import websocket.commands.ConnectCommand;
import websocket.commands.UserGameCommand;
import websocket.messages.ServerMessage;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.concurrent.CompletionStage;

public class WebSocketCommunicator
        implements WebSocket.Listener {

    private WebSocket webSocket;

    private final Gson gson = new Gson();

    private ServerMessageObserver observer;

    public void setObserver(ServerMessageObserver observer) {
        this.observer = observer;
    }

    public void connect(String url, ConnectCommand command) {
        HttpClient client = HttpClient.newHttpClient();

        client.newWebSocketBuilder()
                .buildAsync(URI.create(url), this)
                .thenAccept(ws -> {
                    this.webSocket = ws;
                    send(command);
                });
    }

    public void send(UserGameCommand command) {
        webSocket.sendText(gson.toJson(command), true);
    }

    @Override
    public void onOpen(WebSocket webSocket) {
        this.webSocket = webSocket;
        webSocket.request(1);
    }

    @Override
    public CompletionStage<?> onText(
            WebSocket webSocket,
            CharSequence data,
            boolean last) {

        ServerMessage message =
                gson.fromJson(data.toString(), ServerMessage.class);

        observer.notify(message);

        webSocket.request(1);
        return null;
    }
}