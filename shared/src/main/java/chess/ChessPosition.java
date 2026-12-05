package chess;

import java.util.Objects;

/**
 * Represents a single square position on a chess board
 * <p>
 * Note: You can add to this class, but you may not alter
 * signature of the existing methods.
 */
public class ChessPosition {

    private final int row;
    private final int col;

    public ChessPosition(int row, int col) {
        this.row = row;
        this.col = col;
    }

    public ChessPosition(ChessPosition other) {
        this.row = other.row;
        this.col = other.col;
    }

    public ChessPosition(String position) {
        if (position == null || !position.matches("[a-h][1-8]")) {
            throw new IllegalArgumentException("Invalid chess position: " + position);
        }

        this.col = position.charAt(0) - 'a' + 1;
        this.row = Character.getNumericValue(position.charAt(1));
    }

    /**
     * @return which row this position is in
     * 1 codes for the bottom row
     */
    public int getRow() {
        return row;
    }

    /**
     * @return which column this position is in
     * 1 codes for the left column
     */
    public int getColumn() {
        return col;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        ChessPosition that = (ChessPosition) o;
        return row == that.row && col == that.col;
    }

    @Override
    public int hashCode() {
        return Objects.hash(row, col);
    }

    public boolean isValid() {
        return row < 9 && col < 9 && row > 0 && col > 0;
    }

    public ChessPosition addOffset(int[] offset) {
        return new ChessPosition(row + offset[0], col + offset[1]);
    }

    @Override
    public String toString() {
        String letter = switch (col) {
            case 1 -> "a";
            case 2 -> "b";
            case 3 -> "c";
            case 4 -> "d";
            case 5 -> "e";
            case 6 -> "f";
            case 7 -> "g";
            case 8 -> "h";
            default -> throw new IllegalStateException("Unexpected value: " + col);
        };

        return letter + row;
    }
}
