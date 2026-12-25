package patchbaymods.gridcontainers;

import java.util.Collection;
import java.util.List;

/** Finds the canvas cells for a container box: as close as possible to where its members are, covering no visible module. */
public final class BoxPlacer {
    /** A block of canvas cells. */
    public record Cells(int x, int y, int columns, int rows) {
        boolean overlaps(Cells o) {
            return x < o.x + o.columns && o.x < x + columns && y < o.y + o.rows && o.y < y + rows;
        }
    }

    private static final int MAX_DISTANCE = 200;

    private BoxPlacer() {}

    static final int KNOBS_PER_ROW = 4;

    // Heights on the container's face, in Bitwig's UI units (measured on 6.1.4, rounded up)
    private static final int CELL = 72, TITLE = 26, JACK = 18, KNOBS = 43;

    /** The container's height in cells: its title, a line for each jack on the side with more of them, and its rows of knobs. */
    public static int rows(int inputs, int outputs, int knobs) {
        int units = TITLE + JACK * Math.max(inputs, outputs) + KNOBS * ((knobs + KNOBS_PER_ROW - 1) / KNOBS_PER_ROW);
        return Math.max(2, (units + CELL - 1) / CELL);
    }

    /** Whether a box may stand there: it covers no visible module or other box. */
    public static boolean free(Cells box, Collection<Cells> visible) {
        return visible.stream().noneMatch(box::overlaps);
    }

    /** The free position nearest to the members' top-left corner; that corner itself when nothing is free nearby. */
    public static Cells place(int columns, int rows, Collection<Cells> members, Collection<Cells> visible) {
        int x0 = members.stream().mapToInt(Cells::x).min().orElse(0);
        int y0 = members.stream().mapToInt(Cells::y).min().orElse(0);
        return place(List.of(new Cells(x0, y0, columns, rows)), visible).get(0);
    }

    /** Moves a group as a whole to the nearest place where it covers no visible module; unchanged if there is none. */
    public static List<Cells> place(List<Cells> group, Collection<Cells> visible) {
        for (int d = 0; d <= MAX_DISTANCE; d++) { // rings of growing distance
            for (int dy = -d; dy <= d; dy++) {
                int step = Math.abs(dy) == d || d == 0 ? 1 : 2 * d; // the whole top and bottom row, else only both ends
                for (int dx = -d; dx <= d; dx += step) {
                    List<Cells> moved = moved(group, dx, dy);
                    if (moved.stream().allMatch(c -> free(c, visible))) return moved;
                }
            }
        }
        return group;
    }

    public static List<Cells> moved(List<Cells> group, int dx, int dy) {
        return group.stream().map(c -> new Cells(c.x + dx, c.y + dy, c.columns, c.rows)).toList();
    }
}
