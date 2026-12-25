package patchbaymods.gridblueprints;

import bitwig.obf.TIq; // a Grid graph, as Bitwig's Grid widgets take it
import bitwig.obf.dIT; // a drop target
import bitwig.obf.dJP; // a scroll-wheel event
import bitwig.obf.doW; // a mouse-press handler
import bitwig.obf.drX; // a click handler
import bitwig.obf.duU; // a drag handler
import bitwig.obf.eoK; // a mouse press
import bitwig.obf.eoW; // modifier keys
import bitwig.obf.eoX; // a mouse button
import bitwig.obf.eoc; // the clipboard / dragged data
import com.bitwig.base.geom.DoubleRectangle;
import com.bitwig.base.geom.SYo; // a size (width, height)
import com.bitwig.flt.widget.core.device.zbI; // Bitwig's Grid overview ("module grid navigator"), as in the device panel

/**
 * The blueprint preview: Bitwig's own Grid overview widget, showing a detached graph, made display-only. Its mouse
 * handlers would scroll a Grid editor this preview doesn't have, so every one of them does nothing here. Its size is
 * fixed to the device panel's Grid overview: minimum, preferred and maximum are the same, so no layout stretches it.
 * Measured on screen (Dec 17): the device panel's overview is 449 x 246 pixels where one UI unit is 1.75 pixels
 * (Bitwig at 175% on a Retina display), so 256 x 140 units.
 */
final class PreviewGrid extends zbI {
    /** The device panel's Grid overview size, in Bitwig's UI units (IwV scales them to pixels). */
    static final long WIDTH = 256;
    static final long HEIGHT = 140;

    PreviewGrid(TIq graph) {
        super();
        MRY(graph); // show this graph
    }

    // Bitwig's overview asks for 68 x 68 and may grow without limit; here all three sizes are the device panel's.
    @Override public SYo iG_() { return IwV(WIDTH, HEIGHT); } // preferred size (IwV: in UI units, scaled)
    @Override public SYo mK_() { return IwV(WIDTH, HEIGHT); } // minimum size
    @Override public SYo ni_() { return IwV(WIDTH, HEIGHT); } // maximum size

    @Override public doW cfM(double x, double y, eoW keys, eoK press) { return null; } // no mouse press
    @Override public boolean MRY(double x, double y, eoW keys, DoubleRectangle area) { return false; } // no hover action
    @Override public void cfM(dJP wheel) {} // no scrolling
    @Override public dIT cfM(double x, double y, eoc data) { return null; } // no drops
    @Override public drX MRY(eoX button, double x, double y, eoW keys, int clicks) { return null; } // no clicks
    @Override public duU cfM(double x, double y, eoW keys, DoubleRectangle area, int n) { return null; } // no drags
    @Override public boolean IwV(double x, double y) { return false; } // not a hit target
}
