package patchbaymods.gridblueprints;

import bitwig.obf.dWb; // a row or column of widgets
import com.bitwig.base.geom.LWw; // an orientation (MRY: vertical)
import com.bitwig.base.geom.SYo; // a size (MRY(): unlimited)

/**
 * A column that takes the whole height its panel offers, so a child added with weight 1 (the scrolling result list)
 * gets the room left over and the widgets after it sit at the panel's bottom. Bitwig's column reports its content's
 * height as its maximum, and the panel never makes it taller.
 */
final class FillColumn extends dWb {
    FillColumn(int gap) {
        super();
        FzB(LWw.MRY); // vertical, as dWb.UNj makes it
        G_();         // initialize (dWb.Hnt does this)
        TMF(gap);     // the gap between children
    }

    @Override public SYo ni_() { return SYo.MRY(); } // maximum size: unlimited
}
