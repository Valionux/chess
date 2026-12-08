package facade.communicators;

import com.google.gson.Gson;
import ui.ServerMessageObserver;
import websocket.commands.UserGameCommand;
import websocket.messages.ErrorMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.concurrent.CompletionStage;

public class WebSocketCommunicator
        implements WebSocket.Listener {

    private WebSocket webSocket;

    private UserGameCommand initialCommand;

    private final Gson gson = new Gson();

    private ServerMessageObserver observer;

    public void setObserver(ServerMessageObserver observer) {
        this.observer = observer;
    }

    public void connect(String url, UserGameCommand command) {
        url = url.replaceFirst("^http://", "ws://")
                .replaceFirst("^https://", "wss://");

        initialCommand = command;

        HttpClient.newHttpClient()
                .newWebSocketBuilder()
                .buildAsync(URI.create(url), this);
    }

    public void send(UserGameCommand command) {
        webSocket.sendText(gson.toJson(command), true);
    }

    @Override
    public void onOpen(WebSocket webSocket) {
        this.webSocket = webSocket;
        webSocket.request(1);
        send(initialCommand);
    }

    @Override
    public CompletionStage<?> onText(
            WebSocket webSocket,
            CharSequence data,
            boolean last) {

        ServerMessage basicMessage =
                gson.fromJson(data.toString(), ServerMessage.class);

        ServerMessage.ServerMessageType type = basicMessage.getServerMessageType();

        ServerMessage message = switch (type) {
            case LOAD_GAME -> gson.fromJson(data.toString(), LoadGameMessage.class);
            case NOTIFICATION -> gson.fromJson(data.toString(), NotificationMessage.class);
            case ERROR -> gson.fromJson(data.toString(), ErrorMessage.class);
        };

        observer.notify(message);

        webSocket.request(1);
        return null;
    }
}