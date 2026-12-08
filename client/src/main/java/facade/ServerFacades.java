package facade;

import chess.ChessGame;
import chess.ChessMove;
import model.Game;
import exceptions.AlreadyTakenException;
import exceptions.UnauthorizedException;
import ui.ServerMessageObserver;

import java.util.Collection;
import java.util.List;

public interface ServerFacades {

    void setObserver(ServerMessageObserver observer);

    String register(String username, String password, String email) throws AlreadyTakenException;

    String login(String username, String password) throws UnauthorizedException;

    void logout() throws UnauthorizedException;

    void clear();

    int createGame(String gameName) throws UnauthorizedException;

    List<Game> listGames() throws UnauthorizedException;

    void joinGame(ChessGame.TeamColor color, int gameID) throws UnauthorizedException, AlreadyTakenException;

    void observe(int gameID);

    void makeMove(int gameID, ChessMove move);

    void leaveGame(int gameID);

    void resign(int gameID);

    Collection<ChessGame.TeamColor> isPlayer(int gameID) throws UnauthorizedException;
}
