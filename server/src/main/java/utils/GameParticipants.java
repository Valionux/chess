package utils;

import chess.ChessGame;

import java.util.Map;

public class GameParticipants {
    private final Map<String, ChessGame.TeamColor> players;
    private boolean finished = false;

    public GameParticipants(Map<String, ChessGame.TeamColor> players) {
        this.players = players;
    }

    public Map<String, ChessGame.TeamColor> getPlayers() {
        return players;
    }

    public boolean isFinished() {
        return finished;
    }

    public void setFinished(boolean finished) {
        this.finished = finished;
    }
}
