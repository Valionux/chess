package ui;

import chess.*;
import exceptions.AlreadyTakenException;
import exceptions.UnauthorizedException;
import facade.ServerFacades;
import model.Game;
import websocket.messages.ErrorMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Scanner;

import static ui.EscapeSequences.*;

public class ConsoleUI implements ServerMessageObserver {
    STATE state = STATE.START;
    List<Integer> gameIDs;
    Game currentGame;
    ChessGame.TeamColor currentPerspective;

    final ServerFacades facade;

    @Override
    public void notify(ServerMessage message) {
        ServerMessage.ServerMessageType type = message.getServerMessageType();
        switch (type) {
            case LOAD_GAME -> {
                LoadGameMessage loadMessage = (LoadGameMessage) message;

                currentGame = loadMessage.getGame();
                printBoard();
            }
            case NOTIFICATION -> System.out.println(((NotificationMessage) message).getMessage());
            case ERROR -> System.out.println(((ErrorMessage) message).getMessage());
        }
    }

    public enum STATE {
        START,
        LOGGED_IN,
        LOGGED_OUT,
        IN_GAME,
        OBSERVING
    }

    public ConsoleUI(ServerFacades facade) {
        this.facade = facade;
    }

    public void run() {
        Scanner scanner = new Scanner(System.in);

        System.out.print(ERASE_SCREEN);
        Menus.printMenu(STATE.START);
        state = STATE.LOGGED_OUT;
        Menus.printMenu(state);

        while (true) {
            printState();

            if (!scanner.hasNextLine()) {
                break;
            }
            String line = scanner.nextLine();

            if (line.equalsIgnoreCase("quit")) {
                System.out.println("Have a good day!");
                break;
            }

            var args = line.split(" ");

            switch (args[0]) {
                case "help" -> Menus.printMenu(state);
                case "register" -> register(args);
                case "login" -> login(args);
                case "clear" -> clear();
                case "logout" -> logout();
                case "create" -> create(args);
                case "list" -> list();
                case "play" -> play(args);
                case "observe" -> observe(args);
                case "redraw" -> printBoard();
                case "leave" -> leave();
                case "move" -> makeMove(args);
                case "resign" -> resign();
                case "highlight" -> highlight(args);
                default -> System.out.println("Please provide a valid command");
            }
        }
    }

    private void highlight(String[] args) {
        try {
            if (args.length != 2) {
                throw new IllegalArgumentException();
            }

            ChessPosition startPosition = new ChessPosition(args[1]);

            Collection<ChessMove> moves = currentGame.game().validMoves(startPosition);

            Collection<ChessPosition> endPositions = new ArrayList<>(moves.stream()
                    .map(ChessMove::getEndPosition)
                    .toList());

            endPositions.add(startPosition);

            printBoard(endPositions);
        } catch (IllegalArgumentException e) {
            System.out.println("Please provide a valid position");
        }
    }

    private void resign() {
        System.out.println("Are you ready to resign? [y/n]");
        Scanner scanner = new Scanner(System.in);
        String line = scanner.nextLine();
        if (line.equalsIgnoreCase("y")) {
            System.out.println("You have resigned");
            facade.resign(currentGame.gameID());
        }
    }

    private void makeMove(String[] args) {
        try {
            if (args.length != 3 && args.length != 4) {
                throw new IllegalArgumentException();
            }

            ChessMove move = new ChessMove(
                    new ChessPosition(args[1]),
                    new ChessPosition(args[2]),
                    (args.length == 3 ? null : ChessPiece.PieceType.valueOf(args[3]))
            );

            facade.makeMove(currentGame.gameID(), move);
        } catch (IllegalArgumentException e) {
            System.out.println("Please provide a valid move");
        }
    }

    private void leave() {
        facade.leaveGame(currentGame.gameID());
    }

    private void observe(String[] args) {
        try {
            if (args.length != 2) {
                throw new IllegalArgumentException();
            }
            var games = facade.listGames();
            this.gameIDs = games.stream()
                    .map(Game::gameID)
                    .toList();
            int gameNumber = Integer.parseInt(args[1]) - 1;

            if (gameNumber < 0 || gameNumber >= games.size()) {
                throw new IllegalArgumentException();
            }

            var game = games.get(gameNumber);

            currentGame = game;
            currentPerspective = ChessGame.TeamColor.WHITE;

            facade.observe(game.gameID(), currentPerspective);

            state = STATE.OBSERVING;
        } catch (IllegalArgumentException e) {
            System.out.println("Please provide the game number");
        } catch (UnauthorizedException e) {
            System.out.println("You must be logged in to accomplish this action");
        }
    }

    private void play(String[] args) {
        try {
            if (args.length != 3) {
                throw new IllegalArgumentException();
            }
            ChessGame.TeamColor color;
            if (args[2].equalsIgnoreCase("white")) {
                color = ChessGame.TeamColor.WHITE;
            } else if (args[2].equalsIgnoreCase("black")) {
                color = ChessGame.TeamColor.BLACK;
            } else {
                throw new IllegalArgumentException();
            }
            var games = facade.listGames();
            this.gameIDs = games.stream()
                    .map(Game::gameID)
                    .toList();
            int gameNumber = Integer.parseInt(args[1]) - 1;

            if (gameNumber < 0 || gameNumber >= games.size()) {
                throw new IllegalArgumentException();
            }

            var game = games.get(gameNumber);
            facade.joinGame(color, game.gameID());

            currentGame = game;
            currentPerspective = color;

            facade.observe(game.gameID(), currentPerspective);

            state = STATE.IN_GAME;
        } catch (UnauthorizedException e) {
            System.out.println("You must be logged in to accomplish this action");
        } catch (IllegalArgumentException e) {
            System.out.println("Please provide the game number and your color");
        } catch (AlreadyTakenException e) {
            System.out.println("This team is already taken. Please join the other team or another game");
        }
    }

    private void list() {
        try {
            var games = facade.listGames();
            this.gameIDs = games.stream()
                    .map(Game::gameID)
                    .toList();
            if (!games.isEmpty()) {
                printGames(games);
            } else {
                System.out.println("There are no games in the database");
            }
        } catch (UnauthorizedException e) {
            System.out.println("You must be logged in to accomplish this action");
        }
    }

    private void create(String[] args) {
        if (args.length != 2) {
            System.out.println("Please provide a name for the game");
            return;
        }
        try {
            facade.createGame(args[1]);
            System.out.println("Game successfully created");
        } catch (UnauthorizedException e) {
            System.out.println("You must be logged in to accomplish this action");
        }
    }

    private void logout() {
        try {
            facade.logout();
            System.out.println("Successfully logged out");
            state = STATE.LOGGED_OUT;
        } catch (UnauthorizedException e) {
            System.out.println("You must be logged in to accomplish this action");
        }
    }

    private void clear() {
        facade.clear();
        System.out.println("The database was successfully deleted");
        state = STATE.LOGGED_OUT;
    }

    private void login(String[] args) {
        if (args.length != 3) {
            System.out.println("Please provide a username and a password");
            return;
        }
        try {
            var username = facade.login(args[1], args[2]);
            state = STATE.LOGGED_IN;
            System.out.printf("Logged in as %s%n", username);
        } catch (IllegalArgumentException e) {
            System.out.println("Please provide a username and a password");
        } catch (UnauthorizedException e) {
            System.out.println("Username or password incorrect");
        }
    }

    private void register(String[] args) {
        if (args.length != 4) {
            System.out.println("Please provide a username, a password and an email");
            return;
        }
        try {
            var username = facade.register(args[1], args[2], args[3]);
            state = STATE.LOGGED_IN;
            System.out.printf("Logged in as %s%n", username);
        } catch (AlreadyTakenException e) {
            System.out.println("This username is already taken, please choose another one");
        } catch (IllegalArgumentException e) {
            System.out.println("Please provide a username, a password and an email");
        }
    }

    private void printGames(List<Game> games) {
        System.out.printf("%-10s %-10s %-20s %-20s%n", "", "Name", "White player", "Black player");
        System.out.println("----------------------------------------------------------------------------");
        for (int i = 0; i < games.size(); i++) {
            var game = games.get(i);
            System.out.printf("%-10d %-10s %-20s %-20s%n",
                    gameIDs.get(i),
                    game.gameName(),
                    game.whiteUsername(),
                    game.blackUsername());
        }
    }

    void printState() {
        System.out.printf("[%s] >>> ", state);
    }

    private void printBoard() {
        printBoard(new ArrayList<>());
    }

    private void printBoard(Collection<ChessPosition> positions) {
        ChessBoard board = currentGame.game().getBoard();

        int start = (currentPerspective == ChessGame.TeamColor.WHITE) ? 8 : 1;
        int end = (currentPerspective == ChessGame.TeamColor.WHITE) ? 0 : 9;
        int step = (currentPerspective == ChessGame.TeamColor.WHITE) ? -1 : 1;

        System.out.println();

        for (int row = start; row != end; row += step) {
            System.out.print(row + " ");

            for (int col = 1; col <= 8; col++) {
                int actualCol = (currentPerspective == ChessGame.TeamColor.WHITE) ? col : 9 - col;

                ChessPosition position = new ChessPosition(row, actualCol);
                ChessPiece piece = board.getPiece(position);

                boolean highlight = positions.contains(position);

                printSquare(piece, row, actualCol, highlight);
            }

            System.out.println(EscapeSequences.RESET_BG_COLOR);
        }

        String columnPadding = "\u2003 ";
        System.out.println("\u200A\u200A   a"
                + columnPadding + "b"
                + columnPadding + "c"
                + columnPadding + "d"
                + columnPadding + "e"
                + columnPadding + "f"
                + columnPadding + "g"
                + columnPadding + "h");
    }

    private static void printSquare(ChessPiece piece, int row, int col, boolean highlight) {
        boolean lightSquare = (row + col) % 2 == 1;

        String background = lightSquare
                ? (highlight ? SET_BG_COLOR_GREEN : EscapeSequences.SET_BG_COLOR_LIGHT_GREY)
                : (highlight ? SET_BG_COLOR_DARK_GREEN : EscapeSequences.SET_BG_COLOR_DARK_GREY);

        String symbol = EscapeSequences.EMPTY;

        if (piece != null) {
            symbol = getPieceSymbol(piece);
        }

        System.out.print(background + symbol + EscapeSequences.RESET_TEXT_COLOR);
    }

    private static String getPieceSymbol(ChessPiece piece) {
        return switch (piece.getPieceType()) {
            case KING -> piece.getTeamColor() == ChessGame.TeamColor.WHITE
                    ? EscapeSequences.WHITE_KING : EscapeSequences.BLACK_KING;
            case QUEEN -> piece.getTeamColor() == ChessGame.TeamColor.WHITE
                    ? EscapeSequences.WHITE_QUEEN : EscapeSequences.BLACK_QUEEN;
            case BISHOP -> piece.getTeamColor() == ChessGame.TeamColor.WHITE
                    ? EscapeSequences.WHITE_BISHOP : EscapeSequences.BLACK_BISHOP;
            case KNIGHT -> piece.getTeamColor() == ChessGame.TeamColor.WHITE
                    ? EscapeSequences.WHITE_KNIGHT : EscapeSequences.BLACK_KNIGHT;
            case ROOK -> piece.getTeamColor() == ChessGame.TeamColor.WHITE
                    ? EscapeSequences.WHITE_ROOK : EscapeSequences.BLACK_ROOK;
            case PAWN -> piece.getTeamColor() == ChessGame.TeamColor.WHITE
                    ? EscapeSequences.WHITE_PAWN : EscapeSequences.BLACK_PAWN;
        };
    }
}
