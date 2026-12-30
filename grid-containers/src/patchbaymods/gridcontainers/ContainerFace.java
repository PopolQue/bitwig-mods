package patchbaymods.gridcontainers;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import bitwig.obf.AlY; // a module or port colour
import bitwig.obf.MN1; // a Grid port: an input (goy) or an output (led)
import bitwig.obf.goy; // a Grid input port
import bitwig.obf.led; // a Grid output port
import bitwig.obf.aoA; // Bitwig's knob for a decimal parameter (Hnt: set it; E1b: the knob itself)
import bitwig.obf.apU; // the same for a whole-number parameter (MIO: the knob itself)
import bitwig.obf.hSh; // a decimal parameter
import bitwig.obf.aQG; // panel helpers (cfM(AlY, eff): a colour as the theme shows it)
import bitwig.obf.dAa; // a push button (hbP: with a label; Hnt: its click; tp2: its tooltip)
import bitwig.obf.dWb; // a row or column of widgets
import bitwig.obf.dnF; // a box with one child
import bitwig.obf.dut; // a text label (MRY(LJt): follows a text value)
import bitwig.obf.dve; // a widget
import bitwig.obf.dyC; // a widget, as a container's child
import bitwig.obf.iok; // a colour (red, green, blue, alpha)
import com.bitwig.base.geom.LWw; // an orientation (cfM: horizontal, MRY: vertical)
import com.bitwig.base.geom.SYo; // a size (MRY(): unlimited)
import com.bitwig.flt.document.core.master.device.rSf; // a Grid module (Hnt: its name as shown)
import com.bitwig.flt.widget.core.device.Ar; // the canvas's cable layer (MRY: register a jack)
import com.bitwig.flt.widget.core.device.DyG; // Bitwig's module widget (static cfM: cells to widget units)
import com.bitwig.flt.widget.core.device.LCG; // a jack: registers itself with the cable layer when attached

/**
 * What a Container module shows inside Bitwig's own module frame: its name, Open and Unpack buttons, and jacks. Each jack belongs
 * to a hidden module's real port, so Bitwig itself draws the cables to it (docs/findings.md, E5).
 */
final class ContainerFace extends dnF {
    /** A jack: its label and the hidden module's port. */
    record Jack(String label, MN1 port) {}

    private final rSf module;
    private String shown; // what the content was built from
    private dWb column; // the face's content, for measuring overflow
    private final java.util.List<dve> knobCells = new java.util.ArrayList<>(); // for measuring, once attached
    private final java.util.List<dut> knobLabels = new java.util.ArrayList<>(); // the labels under the knobs, in knob order

    private final List<LCG> jacks = new ArrayList<>(); // the jacks shown now

    ContainerFace(rSf module) {
        super();
        this.module = module;
        PlX(); // initialize, as dnF.FXc does
        G_();
    }

    /** Builds the content again if it changed. {@code state}: text that changes whenever the content does. */
    void show(String state, List<Jack> inputs, List<Jack> outputs, List<GridAccess.Knob> knobs, Runnable open, Runnable choose, Runnable unpack) {
        if (state.equals(shown)) return;
        shown = state;
        long cellW = cellWidth();
        column = build(inputs, outputs, knobs, cellW, open, choose, unpack);
        cfM((dyC) dnF.cfM(column, 0, 0, 5, 0)); // left, right, top, bottom: room for the colour strip
        this.column = column;
        oQi(); // lay out again
        if (cellW <= 0) cellW = cellWidth(); // it could not be measured before the face was attached
        List<GridAccess.Knob> fit = fitLabels(knobs, cellW);
        if (fit != knobs || cellW > 0) { // shortened names, or fixed-width columns just became possible: rebuild once
            column = build(inputs, outputs, fit, cellW, open, choose, unpack);
            cfM((dyC) dnF.cfM(column, 0, 0, 5, 0));
            this.column = column;
            oQi();
        }
        for (dve cell : knobCells) if (cell instanceof FixedCell fc) fc.measure(); // real heights, now that it is attached
    }

    /** The width of one knob column: a quarter of the face less a little slack; -1 when it cannot be measured yet. */
    private long cellWidth() {
        try {
            return Math.max(48, Math.min(400, (size().MRY - 8) / BoxPlacer.KNOBS_PER_ROW));
        } catch (Throwable t) {
            return -1;
        }
    }

    /** The face's width in layout units, so a resize rebuilds the content. */
    long width() {
        try {
            return size().MRY;
        } catch (Throwable t) {
            return -1;
        }
    }

    /** Pixels to scale-free units, the inverse of {@code IwV}: sizes stored this way follow the canvas zoom. */
    private long units(long px) {
        try {
            int scale = bbz();
            return scale > 0 ? px * 4 / scale : px;
        } catch (Throwable t) {
            return px;
        }
    }

    private dWb build(List<Jack> inputs, List<Jack> outputs, List<GridAccess.Knob> knobs, long cellW, Runnable open, Runnable choose, Runnable unpack) {
        knobCells.clear();
        knobLabels.clear();
        jacks.clear();
        long cellWU = cellW > 0 ? units(cellW) : cellW; // the cells are sized in scale-free units
        dWb column = dWb.UNj(3);
        dWb title = new FillRow();
        title.cfM(dut.MRY(module.Hnt()), 0f); // follows the module's name
        title.cfM(new FillRow(), 1f);
        if (open != null) title.cfM(button("Open", "Edit what is inside, in a window of its own", open), 0f);
        if (choose != null) title.cfM(button("Knobs", "Choose up to " + Container.MAX_MACROS + " parameters from inside for knobs here", choose), 0f);
        if (unpack != null) title.cfM(button("Unpack", "Show this container's modules again", unpack), 0f);
        column.cfM(title, 0f);
        for (int i = 0; i < Math.max(inputs.size(), outputs.size()); i++) {
            dWb row = new FillRow();
            if (i < inputs.size()) {
                row.cfM(shown(jack(inputs.get(i).port())), 0f);
                row.cfM(dut.TMF(inputs.get(i).label()), 0f);
            }
            row.cfM(new FillRow(), 1f); // pushes the output to the right edge
            if (i < outputs.size()) {
                row.cfM(dut.TMF(outputs.get(i).label()), 0f);
                row.cfM(shown(jack(outputs.get(i).port())), 0f);
            }
            column.cfM(row, 0f);
        }
        for (int i = 0; i < knobs.size(); i += BoxPlacer.KNOBS_PER_ROW) {
            dWb row = new FillRow();
            for (int j = i; j < i + BoxPlacer.KNOBS_PER_ROW; j++) { // always four slots: the columns line up across rows
                row.cfM(new FillRow(), 1f); // spreads them evenly
                if (j < knobs.size()) {
                    dve cell = knob(knobs.get(j), cellWU);
                    knobCells.add(cell);
                    row.cfM(cell, 0f);
                } else if (cellWU > 0) {
                    row.cfM(new FixedCell(cellWU, 0), 0f); // an empty slot keeps the column
                }
            }
            row.cfM(new FillRow(), 1f);
            column.cfM(row, 0f);
        }
        column.cfM(new FillColumn(), 1f); // takes the height left over, so the rows stay together
        return column;
    }

    /** Shortened knob names when a label would be wider than its column; the same knobs when everything fits. */
    private List<GridAccess.Knob> fitLabels(List<GridAccess.Knob> knobs, long cellW) {
        if (knobs.isEmpty() || cellW <= 0) return knobs;
        try {
            long budget = cellW - 4;
            List<GridAccess.Knob> fit = new ArrayList<>();
            boolean changed = false;
            for (int i = 0; i < knobs.size(); i++) {
                GridAccess.Knob k = knobs.get(i);
                long w = i < knobLabels.size() ? knobLabels.get(i).iG_().MRY : 0;
                String text = k.label();
                if (w > budget && text != null && text.length() > 3) {
                    double charW = (double) w / text.length();
                    int keep = Math.max(3, (int) ((budget - 2) / Math.max(1.0, charW)));
                    if (keep < text.length()) {
                        text = text.substring(0, keep).stripTrailing() + "…";
                        changed = true;
                    }
                }
                fit.add(text != null && !text.equals(k.label()) ? new GridAccess.Knob(text, k.parameter(), k.key(), k.name()) : k);
            }
            return changed ? fit : knobs;
        } catch (Throwable t) {
            return knobs;
        }
    }

    /** Whole cells the container has to grow so every knob stays inside its panel. */
    int missingRows() {
        if (column == null) return 0;
        try {
            SYo content = column.iG_(), avail = size();
            long deficit = content.Hnt - avail.Hnt, cell = DyG.cfM(1, this);
            return deficit <= 0 || cell <= 0 ? 0 : (int) Math.min(10, (deficit + cell - 1) / cell);
        } catch (Throwable t) {
            return 0;
        }
    }

    /** Bitwig's own knob for the parameter, with its name below: turning it turns the one inside. */
    private dve knob(GridAccess.Knob k, long cellW) {
        dve knob;
        if (k.parameter() instanceof hSh) {
            aoA decimal = aoA.tp2();
            decimal.Hnt(k.parameter());
            decimal.E1b().MRY("small");
            knob = decimal;
        } else {
            apU whole = apU.wGc();
            whole.Hnt(k.parameter());
            whole.MIO().MRY("small");
            knob = whole;
        }
        dut label = dut.TMF(k.label());
        knobLabels.add(label);
        FillRow labelRow = new FillRow(); // centered under the knob between two equal spacers
        labelRow.cfM(new FillRow(), 1f);
        labelRow.cfM(label, 0f);
        labelRow.cfM(new FillRow(), 1f);
        return cellW > 0 ? new FixedCell(cellW, 0, knob, labelRow) : dWb.MRY(1, new dve[] { knob, labelRow });
    }

    static dve button(String label, String tooltip, Runnable onClick) {
        dAa button = dAa.hbP(label);
        button.tp2(tooltip);
        button.Hnt(onClick);
        return button;
    }

    private LCG shown(LCG jack) {
        jacks.add(jack);
        return jack;
    }

    /**
     * Another jack left the cable layer. An output's cables go to the one jack registered for its port, and in some Bitwig
     * versions (6.0, 6.1.1) a hidden module's own jack takes that entry with it: registers ours for the same port again.
     */
    void jackLeft(Ar cables, LCG gone) {
        for (LCG jack : jacks) {
            if (jack != gone && jack.LEd() == gone.LEd() && jack.TMF(Ar.class) == cables) cables.MRY(jack);
        }
    }

    static LCG jack(MN1 port) {
        LCG jack = LCG.dEI();
        jack.Hnt(port);
        if (port.QNk().getValue() instanceof AlY own) { // QNk: the port's colour; the cable takes the jack's
            boolean inherits = own.name().equals("INHERIT") || own.name().equals("DEFAULT");
            AlY color = inherits && port.IwV(rSf.class) instanceof rSf m ? m.QOl().qoU() : own; // qoU: the module's colour
            jack.cfM(aQG.cfM(color, jack.PEn()));
        }
        return jack;
    }

    /**
     * A stand-in input jack for an output port that is not routed outside yet: its driver is the member's real output,
     * so the cable layer draws the cable from the member to the edge. Drops on it change nothing.
     */
    static dve stub(MN1 port, rSf container) {
        MN1 delegate = null; // a real input port, for the observables an input jack subscribes to
        if (container.sut() != null) {
            for (Object m : container.sut().cg_().toList()) {
                if (!(m instanceof rSf mod)) continue;
                for (Object o : mod.BBT().toList()) if (o instanceof MN1 p && p instanceof goy) { delegate = p; break; }
                if (delegate != null) break;
            }
        }
        final MN1 fallback = delegate;
        MN1 fake = (MN1) Proxy.newProxyInstance(ContainerFace.class.getClassLoader(), new Class<?>[] { goy.class }, (p, m, a) -> {
            if (m.getName().equals("IwV") && a != null && a.length == 1 && a[0] == rSf.class) return container; // the jack belongs to the container's canvas child
            if (m.getReturnType() == led.class) return port instanceof led l ? l : null; // TMF(): driven by the member's output
            if (m.getName().equals("cfM") && m.getParameterCount() == 1) return null; // cfM(led): a new driver; ignored
            if (m.getReturnType() == void.class) return null; // jhH/jFL and friends: no side effects on real ports
            for (MN1 t : new MN1[] { port, fallback }) {
                if (t == null) continue;
                try {
                    return m.invoke(t, a);
                } catch (Throwable ignored) {
                }
            }
            return defaults(m.getReturnType());
        });
        return jack(fake);
    }

    private static Object defaults(Class<?> type) {
        if (!type.isPrimitive()) return null;
        if (type == boolean.class) return false;
        if (type == char.class) return '\0';
        return 0;
    }

    /** A row that may grow without limit (Bitwig's stops at its content's width). */
    static final class FillRow extends dWb {
        FillRow() {
            super();
            FzB(LWw.cfM); // horizontal, as dWb.cfM(int, dve...) makes it
            G_();
        }

        @Override public SYo ni_() { return SYo.MRY(); } // maximum size: unlimited
    }

    /** A knob column forced to exactly {@code w} units wide and {@code h} units high, so the four columns line up across rows. Sizes are in scale-free units: they follow the canvas zoom. */
    private static final class FixedCell extends dWb {
        private final long w, h0;
        private long h;

        FixedCell(long wUnits, long hUnits, dve... kids) {
            this.w = wUnits;
            this.h0 = hUnits;
            this.h = hUnits > 0 ? hUnits : 76;
            FzB(LWw.MRY); // vertical, as dWb.MRY makes it
            G_();
            for (dve kid : kids) cfM(kid, 0f);
        }

        /** Learns the content's real height; only safe once attached to a window. */
        void measure() {
            try {
                SYo s = super.iG_();
                int scale = bbz();
                if (s != null && s.Hnt > 0 && scale > 0) h = s.Hnt * 4 / scale;
            } catch (Throwable ignored) {
            }
        }

        @Override public SYo iG_() { return IwV(w, h); } // preferred: exactly w wide
        @Override public SYo mK_() { return IwV(w, h); } // minimum: exactly w wide
        @Override public SYo ni_() { return IwV(w, h); } // maximum: exactly w wide
    }

    /** An empty column that may grow without limit. */
    private static final class FillColumn extends dWb {
        FillColumn() {
            super();
            FzB(LWw.MRY); // vertical
            G_();
        }

        @Override public SYo ni_() { return SYo.MRY(); } // maximum size: unlimited
    }

    @Override public void cfM(com.bitwig.graphics.SYo g) { // paint: a plain background, as Bitwig's modules have
        g.cfM(0.0, 0.0, (double) Sxo(), (double) yiX(), new iok(0.17f, 0.17f, 0.17f, 1f));
        g.cfM(0.0, 0.0, (double) Sxo(), (double) eLY(3L), aQG.cfM(module.QOl().qoU(), PEn()).cfM(this)); // a strip in its own colour
        super.cfM(g);
    }

    private SYo size() { // the module's cells, less the frame around the face (2 units on each side)
        long frame = eLY(4L);
        return new SYo(DyG.cfM(module.HL(), this) - frame, DyG.cfM(module.E1b(), this) - frame);
    }

    @Override public SYo iG_() { return size(); } // preferred, minimum and maximum size
    @Override public SYo mK_() { return size(); }
    @Override public SYo ni_() { return size(); }
}
