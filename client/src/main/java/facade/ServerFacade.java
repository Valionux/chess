package facade;

import chess.ChessGame;
import chess.ChessMove;
import facade.communicators.WebSocketCommunicator;
import facade.model.request.CreateRequest;
import facade.model.request.JoinRequest;
import facade.model.request.LoginRequest;
import facade.model.request.RegisterRequest;
import facade.model.response.CreateResponse;
import facade.model.response.ListGameResponse;
import facade.model.response.LoginResponse;
import com.google.gson.Gson;
import exceptions.ServerException;
import model.Game;
import exceptions.AlreadyTakenException;
import exceptions.UnauthorizedException;
import ui.ServerMessageObserver;
import websocket.commands.MakeMoveCommand;
import websocket.commands.UserGameCommand;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class ServerFacade implements ServerFacades {

    private final HttpClient httpClient;
    private final WebSocketCommunicator wsCommunicator;
    private final String serverUrl;
    private final Gson gson = new Gson();
    private String authToken = "";
    private String username;

    public ServerFacade(String serverUrl) {
        this.wsCommunicator = new WebSocketCommunicator();
        this.httpClient = HttpClient.newHttpClient();
        this.serverUrl = serverUrl;
    }

    @Override
    public void setObserver(ServerMessageObserver observer) {
        wsCommunicator.setObserver(observer);
    }

    @Override
    public String register(String username, String password, String email) throws AlreadyTakenException {
        try {
            String body = gson.toJson(new RegisterRequest(username, password, email));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(serverUrl + "/user"))
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() == 200) {
                LoginResponse result = gson.fromJson(
                        response.body(),
                        LoginResponse.class
                );

                this.authToken = result.authToken();
                this.username = result.username();
                return username;
            } else if (response.statusCode() == 400) {
                throw new IllegalArgumentException("Wrong arguments");
            } else if (response.statusCode() == 403) {
                throw new AlreadyTakenException("Username already taken");
            } else {
                throw new ServerException("Could not communicate with server");
            }
        } catch (IOException | InterruptedException e) {
            throw new ServerException("Could not communicate with server");
        }
    }

    @Override
    public String login(String username, String password) throws UnauthorizedException {
        try {
            String body = gson.toJson(new LoginRequest(username, password));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(serverUrl + "/session"))
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() == 200) {
                LoginResponse result = gson.fromJson(
                        response.body(),
                        LoginResponse.class
                );

                this.authToken = result.authToken();
                this.username = result.username();
                return username;
            } else if (response.statusCode() == 401) {
                throw new UnauthorizedException("Username or password is incorrect");
            } else if (response.statusCode() == 400) {
                throw new IllegalArgumentException("Wrong arguments");
            } else {
                throw new ServerException("Could not communicate with server");
            }
        } catch (IOException | InterruptedException e) {
            throw new ServerException("Could not communicate with server");
        }
    }

    @Override
    public void logout() throws UnauthorizedException {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(serverUrl + "/session"))
                    .header("Authorization", authToken)
                    .DELETE()
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            authToken = "";
            username = "";

            if (response.statusCode() != 200) {
                if (response.statusCode() == 401) {
                    throw new UnauthorizedException("Username or password is incorrect");
                } else if (response.statusCode() == 400) {
                    throw new IllegalArgumentException("Wrong arguments");
                } else {
                    throw new ServerException("Could not communicate with server");
                }
            }
        } catch (IOException | InterruptedException e) {
            throw new ServerException("Could not communicate with the server");
        }
    }

    @Override
    public void clear() {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(serverUrl + "/db"))
                    .DELETE()
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() != 200) {
                throw new ServerException("Could not communicate with server");
            }

        } catch (IOException | InterruptedException e) {
            throw new ServerException("Could not communicate with server");
        }
    }

    @Override
    public int createGame(String gameName) throws UnauthorizedException {
        try {
            String body = gson.toJson(new CreateRequest(gameName));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(serverUrl + "/game"))
                    .header("Authorization", authToken)
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() == 200) {
                CreateResponse result = gson.fromJson(
                        response.body(),
                        CreateResponse.class
                );

                return result.gameID();
            } else if (response.statusCode() == 401) {
                throw new UnauthorizedException("Username or password is incorrect");
            } else if (response.statusCode() == 400) {
                throw new IllegalArgumentException("Wrong arguments");
            } else {
                throw new ServerException("Could not communicate with server");
            }
        } catch (IOException | InterruptedException e) {
            throw new ServerException("Could not communicate with server");
        }
    }

    @Override
    public List<Game> listGames() throws UnauthorizedException {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(serverUrl + "/game"))
                    .header("Authorization", authToken)
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() == 200) {
                ListGameResponse result = gson.fromJson(
                        response.body(),
                        ListGameResponse.class
                );

                return result.games();
            } else if (response.statusCode() == 401) {
                throw new UnauthorizedException("Username or password is incorrect");
            } else if (response.statusCode() == 400) {
                throw new IllegalArgumentException("Wrong arguments");
            } else {
                throw new ServerException("Could not communicate with server");
            }

        } catch (IOException | InterruptedException e) {
            throw new ServerException("Could not communicate with server");
        }
    }

    @Override
    public void joinGame(ChessGame.TeamColor color, int gameID) throws UnauthorizedException, AlreadyTakenException {
        try {
            String body = gson.toJson(new JoinRequest(color, gameID));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(serverUrl + "/game"))
                    .header("Authorization", authToken)
                    .PUT(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() != 200) {
                if (response.statusCode() == 400) {
                    throw new IllegalArgumentException("Wrong arguments");
                } else if (response.statusCode() == 401) {
                    throw new UnauthorizedException("Username or password is incorrect");
                } else if (response.statusCode() == 403) {
                    throw new AlreadyTakenException("Username already taken");
                } else {
                    throw new ServerException("Could not communicate with server");
                }
            }
        } catch (IOException | InterruptedException e) {
            throw new ServerException("Could not communicate with server");
        }
    }

    @Override
    public void observe(int gameID) {
        UserGameCommand command =
                new UserGameCommand(
                        UserGameCommand.CommandType.CONNECT,
                        authToken,
                        gameID);
        wsCommunicator.connect(serverUrl + "/ws", command);
    }

    @Override
    public void makeMove(int gameID, ChessMove move) {
        MakeMoveCommand command =
                new MakeMoveCommand(
                        UserGameCommand.CommandType.MAKE_MOVE,
                        authToken,
                        gameID,
                        move
                );
        wsCommunicator.send(command);
    }

    @Override
    public void leaveGame(int gameID) {
        UserGameCommand command =
                new UserGameCommand(
                        UserGameCommand.CommandType.LEAVE,
                        authToken,
                        gameID
                );
        wsCommunicator.send(command);
    }

    @Override
    public void resign(int gameID) {
        UserGameCommand command =
                new UserGameCommand(
                        UserGameCommand.CommandType.RESIGN,
                        authToken,
                        gameID
                );
        wsCommunicator.send(command);
    }

    @Override
    public Collection<ChessGame.TeamColor> isPlayer(int gameID) throws UnauthorizedException {
        Game game = getGame(gameID);

        var teams = new ArrayList<ChessGame.TeamColor>();

        if (game.whiteUsername() != null && game.whiteUsername().equals(username)) {
            teams.add(ChessGame.TeamColor.WHITE);
        } else if (game.blackUsername() != null && game.blackUsername().equals(username)) {
            teams.add(ChessGame.TeamColor.BLACK);
        }

        return teams;
    }

    private Game getGame(int gameID) throws UnauthorizedException {
        return listGames().stream()
                .filter(game -> game.gameID() == gameID)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Game not found"));
    }
}
