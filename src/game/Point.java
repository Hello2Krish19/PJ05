package game;

import java.util.Objects;

/**
 * Immutable tile-grid coordinate (column, row).
 * Used for all position tracking in the game (spec §11.2).
 */
public final class Point {
    public final int col;
    public final int row;

    public Point(int col, int row) {
        this.col = col;
        this.row = row;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Point)) return false;
        Point p = (Point) o;
        return col == p.col && row == p.row;
    }

    @Override
    public int hashCode() {
        return Objects.hash(col, row);
    }

    @Override
    public String toString() {
        return "(" + col + "," + row + ")";
    }
}
