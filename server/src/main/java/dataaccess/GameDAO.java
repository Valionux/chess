package dataaccess;

import chess.ChessGame;
import exceptions.DataAccessException;
import model.Game;

import java.util.List;

public interface GameDAO {
    void clear() throws DataAccessException;

    int add(String gameName) throws DataAccessException;

    Game get(int gameID) throws DataAccessException;

    List<Game> listGames() throws DataAccessException;

    void addUserToGame(int gameID, String username, ChessGame.TeamColor teamColor) throws DataAccessException;

    void updateGame(int gameId, ChessGame game) throws DataAccessException;

    void removeUser(int gameId, ChessGame.TeamColor teamColor) throws DataAccessException;
}
