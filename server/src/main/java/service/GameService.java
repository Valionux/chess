package service;

import chess.ChessGame;
import chess.ChessMove;
import chess.ChessPiece;
import chess.InvalidMoveException;
import dataaccess.AuthDAO;
import exceptions.DataAccessException;
import dataaccess.GameDAO;
import exceptions.AlreadyTakenException;
import exceptions.UnauthorizedException;
import model.Auth;
import model.Game;
import request.CreateGameRequest;
import request.JoinGameRequest;

import java.util.List;

public class GameService {

    GameDAO gameDAO;
    AuthDAO authDAO;

    public GameService(GameDAO gameDAO, AuthDAO authDAO) {
        this.gameDAO = gameDAO;
        this.authDAO = authDAO;
    }

    public List<Game> listGame(String authToken) throws UnauthorizedException, DataAccessException {
        if (authDAO.get(authToken) == null) {
            throw new UnauthorizedException("Wrong authentification token");
        }

        return gameDAO.listGames();
    }

    public int createGame(String authToken, CreateGameRequest req)
            throws DataAccessException,
            UnauthorizedException {
        String gameName = req.gameName();

        if (authDAO.get(authToken) == null) {
            throw new UnauthorizedException("Wrong authentification token");
        }

        if (gameName == null || gameName.isBlank()) {
            throw new IllegalArgumentException("A game name must be provided");
        }

        return gameDAO.add(gameName);
    }

    public void joinGame(String authToken, JoinGameRequest req)
            throws DataAccessException,
            UnauthorizedException,
            AlreadyTakenException {
        ChessGame.TeamColor playerColor = req.playerColor();
        int gameID = req.gameID();
        Auth auth = authDAO.get(authToken);

        if (auth == null) {
            throw new UnauthorizedException("Wrong authentification token");
        }

        if (playerColor == null) {
            throw new IllegalArgumentException("A color must be provided");
        }

        Game game;

        try {
            game = gameDAO.get(gameID);
            if (game == null) {
                throw new IllegalArgumentException("wrong game id");
            }
        } catch (DataAccessException e) {
            if (e.getCause() instanceof IndexOutOfBoundsException) {
                throw new IllegalArgumentException("A game Id must be provided", e);
            }
            throw e;
        }

        String colorUsername = playerColor == ChessGame.TeamColor.WHITE ? game.whiteUsername() : game.blackUsername();

        if (colorUsername != null) {
            throw new AlreadyTakenException("Color already taken");
        }

        gameDAO.addUserToGame(gameID, auth.username(), playerColor);
    }

    public Game getGame(String authToken, int gameID) throws UnauthorizedException, DataAccessException {
        if (authDAO.get(authToken) == null) {
            throw new UnauthorizedException("Wrong authentification token");
        }

        var game = gameDAO.get(gameID);

        if (game == null) {
            throw new IllegalArgumentException("wrong game id");
        }

        return game;
    }

    public void makeMove(String authToken,
                         int gameID,
                         ChessMove move, ChessGame.TeamColor team)
            throws UnauthorizedException,
            DataAccessException,
            InvalidMoveException {
        ChessGame game = getGame(authToken, gameID).game();

        ChessPiece piece = game.getBoard().getPiece(move.getStartPosition());

        if (piece == null) {
            throw new InvalidMoveException("This square is empty");
        }

        if (team != piece.getTeamColor()) {
            throw new InvalidMoveException("You cannot play for your opponent");
        }

        game.makeMove(move);

        gameDAO.updateGame(gameID, game);
    }

    public void leaveGame(String authToken,
                          int gameID,
                          ChessGame.TeamColor team) throws UnauthorizedException, DataAccessException {
        if (authDAO.get(authToken) == null) {
            throw new UnauthorizedException("Wrong authentification token");
        }

        gameDAO.removeUser(gameID, team);
    }
}
