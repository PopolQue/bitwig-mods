package patchbaymods.gridblueprints;

import bitwig.obf.dSx; // Bitwig's scroll view
import bitwig.obf.dve; // a widget
import bitwig.obf.dyC; // a widget, as a container's child
import com.bitwig.base.geom.SYo; // a size (MRY(): unlimited)

/**
 * A scroll view that can grow past its content's height, so in a {@link FillColumn} it takes all the room left over
 * (Bitwig's own scroll view stops at its content's height). Built as dSx.MRY builds one.
 */
final class FillScroll extends dSx {
    FillScroll(dve content) {
        super();
        LzO();               // set up the scroll bars (dSx.MRY does this first)
        G_();                // initialize
        cfM((dyC) content);  // the scrolled content
    }

    @Override public SYo ni_() { return SYo.MRY(); } // maximum size: unlimited
}
