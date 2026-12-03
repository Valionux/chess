package websocket.commands;

import chess.ChessGame;

public class ConnectCommand extends UserGameCommand {
    private final ChessGame.TeamColor team;

    public ConnectCommand(CommandType commandType,
                          String authToken,
                          Integer gameID,
                          ChessGame.TeamColor team) {
        super(commandType, authToken, gameID);
        this.team = team;
    }

    public ChessGame.TeamColor getTeam() {
        return team;
    }
}
