package server;

import chess.ChessGame;
import chess.ChessMove;
import chess.InvalidMoveException;
import com.google.gson.JsonSyntaxException;
import dataaccess.*;
import dataaccess.sql.SQLAuthDAO;
import dataaccess.sql.SQLGameDAO;
import dataaccess.sql.SQLUserDAO;
import exceptions.AlreadyTakenException;
import exceptions.DataAccessException;
import exceptions.UnauthorizedException;
import io.javalin.*;
import io.javalin.http.Context;
import io.javalin.json.JavalinGson;
import io.javalin.websocket.WsContext;
import io.javalin.websocket.WsMessageContext;
import model.Game;
import org.jetbrains.annotations.NotNull;
import request.CreateGameRequest;
import request.JoinGameRequest;
import request.LoginRequest;
import request.RegisterRequest;
import service.*;
import utils.GameParticipants;
import websocket.commands.ConnectCommand;
import websocket.commands.MakeMoveCommand;
import websocket.commands.UserGameCommand;
import websocket.messages.ErrorMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class Server {

    private final Javalin javalin;

    private final ClearService clearService;
    private final UserService userService;
    private final GameService gameService;

    private final Map<String, WsContext> wsClients = new ConcurrentHashMap<>();
    private final Map<Integer, GameParticipants> gameParticipants = new ConcurrentHashMap<>();

    public Server() {
        javalin = Javalin.create(config -> {
            config.staticFiles.add("web");
            config.jsonMapper(new JavalinGson());
        });

        AuthDAO authDAO;
        UserDAO userDAO;
        GameDAO gameDAO;
        try {
            authDAO = new SQLAuthDAO();
            userDAO = new SQLUserDAO();
            gameDAO = new SQLGameDAO();
        } catch (DataAccessException e) {
            throw new RuntimeException(e);
        }

        clearService = new ClearService(authDAO, userDAO, gameDAO);
        userService = new UserService(userDAO, authDAO);
        gameService = new GameService(gameDAO, authDAO);

        javalin.exception(Exception.class, this::exceptionHandler);

        javalin.delete("/db", this::clear);

        javalin.post("/user", this::register);

        javalin.post("/session", this::login);

        javalin.delete("/session", this::logout);

        javalin.get("/game", this::listGames);

        javalin.post("/game", this::createGame);

        javalin.put("/game", this::joinGame);

        javalin.ws("/ws", ws -> {
                    ws.onConnect(WsContext::enableAutomaticPings);
                    ws.onMessage(ctx ->
                    {
                        try {
                            var command = ctx.messageAsClass(UserGameCommand.class);
                            var type = command.getCommandType();
                            var gameID = command.getGameID();

                            if (gameParticipants.get(gameID).isFinished()) {
                                ctx.send(new ErrorMessage(ServerMessage.ServerMessageType.ERROR,
                                        "Error: This game is already over, please join another game"));
                            }

                            switch (type) {
                                case CONNECT -> connect(ctx);
                                case MAKE_MOVE -> makeMove(ctx);
                                case LEAVE -> leave(ctx);
                                case RESIGN -> resign(ctx);
                            }
                        } catch (Exception e) {
                            wsExceptionHandler(e, ctx);
                        }
                    });
                    ws.onClose(_ -> System.out.println("WebSocket closed"));
                })
                .start(8080);
    }

    public int run(int desiredPort) {
        javalin.start(desiredPort);
        return javalin.port();
    }

    public void stop() {
        javalin.stop();
    }

    private void exceptionHandler(Exception e, Context c) {
        switch (e) {
            case IllegalArgumentException _, JsonSyntaxException _ ->
                    c.status(400).json(Map.of("message", "Error: bad request"));
            case AlreadyTakenException _ -> c.status(403).json(Map.of("message", "Error: already taken"));
            case UnauthorizedException _ -> c.status(401).json(Map.of("message", "Error: unauthorized"));
            default -> c.status(500).json(Map.of("message", "Error: " + e.getMessage()));
        }
    }

    private void wsExceptionHandler(Exception e, WsMessageContext ctx) {
        var errorType = ServerMessage.ServerMessageType.ERROR;
        switch (e) {
            case IllegalArgumentException _, JsonSyntaxException _ ->
                    ctx.send(new ErrorMessage(errorType, "Error: Bad request"));

            case AlreadyTakenException _ -> ctx.send(new ErrorMessage(errorType, "Error: already taken"));

            case UnauthorizedException _ -> ctx.send(new ErrorMessage(errorType, "Error: unauthorized"));

            default -> ctx.send(new ErrorMessage(errorType, "Error: " + e.getMessage()));
        }
    }

    private void clear(@NotNull Context c) throws DataAccessException {
        clearService.clearDB();

        c.status(200);
    }

    private void register(@NotNull Context c)
            throws IllegalArgumentException,
            DataAccessException,
            AlreadyTakenException {
        var res = userService.register(c.bodyAsClass(RegisterRequest.class));
        c.status(200).json(res);
    }

    private void login(@NotNull Context c)
            throws DataAccessException,
            UnauthorizedException {
        var res = userService.login(c.bodyAsClass(LoginRequest.class));
        c.status(200).json(res);
    }

    private void logout(@NotNull Context c)
            throws UnauthorizedException,
            DataAccessException {
        String authToken = c.header("Authorization");
        userService.logout(authToken);
        c.status(200);
    }

    private void listGames(@NotNull Context c) throws UnauthorizedException, DataAccessException {
        String authToken = c.header("Authorization");
        var list = gameService.listGame(authToken);
        c.status(200).json(Map.of("games", list));
    }

    private void createGame(@NotNull Context c) throws UnauthorizedException, DataAccessException {
        String authToken = c.header("Authorization");
        var res = gameService.createGame(authToken, c.bodyAsClass(CreateGameRequest.class));
        c.status(200).json(Map.of("gameID", res));
    }

    private void joinGame(@NotNull Context c) throws UnauthorizedException, DataAccessException, AlreadyTakenException {
        String authToken = c.header("Authorization");
        gameService.joinGame(authToken, c.bodyAsClass(JoinGameRequest.class));
        c.status(200);
    }

    private void resign(WsMessageContext ctx) throws UnauthorizedException, DataAccessException {
        var command = ctx.messageAsClass(UserGameCommand.class);

        String authToken = command.getAuthToken();
        int gameID = command.getGameID();

        gameParticipants.get(gameID).setFinished(true);

        String username = userService.getUser(authToken).username();

        NotificationMessage notification = new NotificationMessage(
                ServerMessage.ServerMessageType.NOTIFICATION,
                username + " has resigned"
        );

        var participants = gameParticipants.get(gameID);

        for (String user : participants.getPlayers().keySet()) {
            var client = wsClients.get(user);

            if (client != null) {
                client.send(notification);
            }
        }
    }

    private void makeMove(WsMessageContext ctx) throws UnauthorizedException, DataAccessException, InvalidMoveException {
        var command = ctx.messageAsClass(MakeMoveCommand.class);

        String authToken = command.getAuthToken();
        int gameID = command.getGameID();
        ChessMove move = command.getMove();

        gameService.makeMove(authToken, gameID, move);

        Game newGame = gameService.getGame(authToken, gameID);

        String username = userService.getUser(authToken).username();
        ChessGame.TeamColor team = gameParticipants.get(gameID).getPlayers().get(username);
        if (team == null) {
            throw new UnauthorizedException("the user is an observer");
        }
        ChessGame.TeamColor oppTeam =
                team == ChessGame.TeamColor.WHITE ? ChessGame.TeamColor.BLACK : ChessGame.TeamColor.WHITE;

        boolean checkmate = newGame.game().isInCheckmate(oppTeam);
        boolean stalemate = newGame.game().isInStalemate(oppTeam);
        boolean check = newGame.game().isInCheck(oppTeam);

        if (checkmate || stalemate) {
            gameParticipants.get(gameID).setFinished(true);
        }

        NotificationMessage notification = new NotificationMessage(
                ServerMessage.ServerMessageType.NOTIFICATION,
                "User " +
                        username +
                        " has played the move " +
                        move
        );

        LoadGameMessage gameMessage = new LoadGameMessage(
                ServerMessage.ServerMessageType.LOAD_GAME,
                newGame);

        var participants = gameParticipants.get(gameID);

        for (String user : participants.getPlayers().keySet()) {
            var client = wsClients.get(user);

            if (client != null) {
                client.send(gameMessage);
                if (!user.equals(username)) {
                    client.send(notification);
                }

                if (check ||
                        checkmate ||
                        stalemate) {
                    String oppPlayer = gameParticipants.get(gameID).getPlayers().entrySet().stream()
                            .filter(entry -> entry.getValue() == oppTeam)
                            .map(Map.Entry::getKey)
                            .findFirst()
                            .orElse(null);

                    NotificationMessage specialNotification = new NotificationMessage(
                            ServerMessage.ServerMessageType.NOTIFICATION,
                            "User " +
                                    oppPlayer +
                                    " is in " +
                                    (checkmate ? "checkmate." :
                                            check ? "check." :
                                                    "stalemate.")
                    );
                    client.send(specialNotification);
                }
            }
        }
    }

    private void connect(WsMessageContext ctx) throws UnauthorizedException, DataAccessException {
        var command = ctx.messageAsClass(ConnectCommand.class);

        String authToken = command.getAuthToken();
        int gameID = command.getGameID();
        Game game = gameService.getGame(authToken, gameID);
        String username = userService.getUser(authToken).username();
        ChessGame.TeamColor team = command.getTeam();

        wsClients.put(username, ctx);

        if (gameParticipants.containsKey(gameID)) {
            gameParticipants.get(gameID).getPlayers().
                    put(username, team);
        } else {
            var players = new HashMap<String, ChessGame.TeamColor>();
            players.put(username, team);
            gameParticipants.put(gameID,
                    new GameParticipants(players));
        }

        LoadGameMessage gameMessage = new LoadGameMessage(
                ServerMessage.ServerMessageType.LOAD_GAME,
                game);

        ctx.send(gameMessage);

        NotificationMessage notification = new NotificationMessage(
                ServerMessage.ServerMessageType.NOTIFICATION,
                "User " +
                        username +
                        " has joined the game as " +
                        (team == null ? "an observer" : team.name())
        );

        for (String user : gameParticipants.get(gameID).getPlayers().keySet()) {
            if (!user.equals(username)) {
                var client = wsClients.get(user);
                if (client != null) {
                    client.send(notification);
                }
            }
        }
    }

    private void leave(WsMessageContext ctx)
            throws UnauthorizedException, DataAccessException {

        var command = ctx.messageAsClass(UserGameCommand.class);

        String authToken = command.getAuthToken();
        int gameID = command.getGameID();

        gameService.getGame(authToken, gameID);
        String username = userService.getUser(authToken).username();

        var participants = gameParticipants.get(gameID);

        if (participants == null ||
                !participants.getPlayers().containsKey(username)) {
            throw new IllegalArgumentException("User is not in this game");
        }

        ChessGame.TeamColor team =
                participants.getPlayers().get(username);

        if (team != null) {
            gameService.leaveGame(authToken, gameID, team);
        }

        participants.getPlayers().remove(username);

        NotificationMessage notification = new NotificationMessage(
                ServerMessage.ServerMessageType.NOTIFICATION,
                username + " has left the game"
        );

        for (String user : participants.getPlayers().keySet()) {
            var client = wsClients.get(user);

            if (client != null) {
                client.send(notification);
            }
        }

        wsClients.remove(username);

        ctx.closeSession();
    }
}
