package patchbaymods.gridcontainers;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import patchbaymods.gridcontainers.BoxPlacer.Cells;

/**
 * Where a container's modules are parked: each container gets a block of its own, side by side with the other containers'
 * blocks in a band below the patch. A container inside another one gets a block in the same band, so nesting costs no rows.
 *
 * <p>Bitwig 6.1.4 draws Grid modules only in a limited area: in a container's window a module at column 700 or row 900
 * shows, one at column 900 or row 1100 does not. Blocks stay within {@link #LEFT}..{@link #RIGHT} and above {@link #BOTTOM}
 * as long as there is room.
 */
public final class Parking {
    /** The band starts at least this many rows down, and {@link Membership#NEAR} rows below the patch's lowest module. */
    static final int TOP = 300;
    /** The columns and the lowest row Bitwig draws modules in, with a margin. */
    static final int LEFT = -700, RIGHT = 700, BOTTOM = 950;
    /** Free cells kept around each block: room for the Inputs and Outputs boxes and for modules added in the window. */
    static final int GAP = 24;

    private Parking() {}

    /**
     * The top-left cell of a free block of {@code columns} by {@code rows}: the highest row of the band where it fits, the
     * leftmost place in that row. Below everything when the band is full.
     *
     * @param patchBottom the row below the lowest module of the patch itself
     * @param taken parked modules and reserved areas to keep clear of
     */
    public static Cells spot(int columns, int rows, int patchBottom, Collection<Cells> taken) {
        int top = Math.max(TOP, patchBottom + Membership.NEAR);
        List<Cells> around = new ArrayList<>();
        for (Cells t : taken) around.add(new Cells(t.x() - GAP, t.y() - GAP, t.columns() + 2 * GAP, t.rows() + 2 * GAP));
        List<Integer> tops = new ArrayList<>(List.of(top)); // rows where a block can begin: the top, or just below another
        for (Cells a : around) if (a.y() + a.rows() > top) tops.add(a.y() + a.rows());
        tops.sort(null);
        for (int y : tops) {
            if (y + rows > BOTTOM) break;
            int x = LEFT;
            while (x + columns <= RIGHT) {
                Cells here = new Cells(x, y, columns, rows);
                int past = Integer.MIN_VALUE;
                for (Cells a : around) if (here.overlaps(a)) past = Math.max(past, a.x() + a.columns());
                if (past == Integer.MIN_VALUE) return here;
                x = past;
            }
        }
        int below = top;
        for (Cells a : around) below = Math.max(below, a.y() + a.rows());
        return new Cells(LEFT, below, columns, rows);
    }

    /** The smallest block holding all of them; a 1 by 1 block at 0,0 when there are none. */
    public static Cells bounds(Collection<Cells> cells) {
        if (cells.isEmpty()) return new Cells(0, 0, 1, 1);
        int left = Integer.MAX_VALUE, top = Integer.MAX_VALUE, right = Integer.MIN_VALUE, bottom = Integer.MIN_VALUE;
        for (Cells c : cells) {
            left = Math.min(left, c.x());
            top = Math.min(top, c.y());
            right = Math.max(right, c.x() + c.columns());
            bottom = Math.max(bottom, c.y() + c.rows());
        }
        return new Cells(left, top, right - left, bottom - top);
    }
}
