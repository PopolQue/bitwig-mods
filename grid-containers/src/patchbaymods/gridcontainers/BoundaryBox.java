package patchbaymods.gridcontainers;

import java.util.List;

import bitwig.obf.YMa; // what a canvas child stands for in clicks and marquee selections
import bitwig.obf.bXi; // "a Grid module widget", as the cable layer looks it up from a jack
import bitwig.obf.dWb; // a row or column of widgets
import bitwig.obf.dnF; // a box with one child
import bitwig.obf.dut; // a text label
import bitwig.obf.dyC; // a widget, as a container's child
import bitwig.obf.iok; // a colour (red, green, blue, alpha)
import com.bitwig.base.geom.SYo; // a size
import com.bitwig.flt.document.core.master.device.rSf; // a Grid module
import com.bitwig.flt.widget.core.device.DyG; // Bitwig's module widget (static cfM: cells to widget units)
import com.bitwig.flt.widget.core.device.sQv; // a child of the Grid canvas (MRY/Hnt: its cell)

/**
 * The edge of a container in its window: all its inputs, or all its outputs. A connected port shows the jack of the module
 * outside, so Bitwig draws the cable from the edge to the module inside, and dragging it edits the real connection.
 */
final class BoundaryBox extends dnF implements bXi, sQv {
    static final int COLUMNS = 3;

    private final rSf container;
    private final BoxPlacer.Cells cells;
    final boolean inputs;

    BoundaryBox(rSf container, boolean inputs, BoxPlacer.Cells cells, List<GridAccess.Port> ports) {
        super();
        this.container = container;
        this.inputs = inputs;
        this.cells = cells;
        PlX(); // initialize, as dnF.FXc does
        G_();
        dWb column = dWb.UNj(3);
        column.HL(dut.TMF(inputs ? "Inputs" : "Outputs"));
        for (GridAccess.Port port : ports) {
            dWb row = new ContainerFace.FillRow();
            if (!inputs) row.cfM(port.outside() != null ? ContainerFace.jack(port.outside()) : ContainerFace.stub(port.inside(), container), 0f);
            if (inputs) row.cfM(ContainerFace.button("\u00d7", "Remove this input", port.remove()), 0f);
            if (!inputs) row.cfM(new ContainerFace.FillRow(), 1f);
            row.cfM(dut.TMF(port.label()), 0f);
            if (inputs) row.cfM(new ContainerFace.FillRow(), 1f);
            if (!inputs) row.cfM(ContainerFace.button("\u00d7", "Remove this output", port.remove()), 0f);
            if (inputs && port.outside() != null) row.cfM(ContainerFace.jack(port.outside()), 0f);
            column.HL(row);
        }
        column.HL(dut.TMF("+ drop a cable here"));
        cfM((dyC) dnF.cfM(column, 4, 4, 5, 0)); // left, right, top, bottom
    }

    /** Height in cells: the title, the ports, and the line to drop on. */
    static int rows(int ports) {
        return Math.max(2, 1 + (ports + 1 + 2) / 3);
    }

    BoxPlacer.Cells cells() {
        return cells;
    }

    @Override public void cfM(com.bitwig.graphics.SYo g) { // paint: darker than a module, so it reads as the edge
        g.cfM(0.0, 0.0, (double) Sxo(), (double) yiX(), new iok(0.11f, 0.11f, 0.11f, 1f));
        super.cfM(g);
    }

    private SYo size() {
        return new SYo(DyG.cfM(cells.columns(), this), DyG.cfM(cells.rows(), this));
    }

    @Override public SYo iG_() { return size(); } // preferred, minimum and maximum size
    @Override public SYo mK_() { return size(); }
    @Override public SYo ni_() { return size(); }

    @Override public boolean MJs() { return false; }  // not a temporary (drag) module
    @Override public int MRY() { return cells.x(); }  // the cell column
    @Override public int Hnt() { return cells.y(); }  // the cell row
    @Override public YMa FzB() { return container; }  // canvas code expects every child to stand for a module
    @Override public void cfM(boolean selected) {}    // not selectable
}
