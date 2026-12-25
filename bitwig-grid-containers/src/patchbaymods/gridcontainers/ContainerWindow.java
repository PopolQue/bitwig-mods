package patchbaymods.gridcontainers;

import java.util.Map;
import java.util.WeakHashMap;

import bitwig.obf.aDn; // what Bitwig can show as a separate window
import bitwig.obf.aDr; // shows one in a separate window (cfM: the instance)
import bitwig.obf.doH; // a dialog or window (cfM(dve, doF): show; Hnt: close; Pfd: is shown)
import bitwig.obf.dve; // a widget
import bitwig.obf.dyC; // a widget, as a container's child
import com.bitwig.base.geom.SYo; // a size (MRY(): unlimited)
import com.bitwig.flt.document.core.iface.pHd; // a device
import com.bitwig.flt.document.core.master.device.IcG; // a Grid's module graph
import com.bitwig.flt.document.core.master.device.rSf; // a Grid module
import com.bitwig.flt.widget.core.device.kHn; // Bitwig's Grid editor (cfM: make one for a graph)

/** A separate window with Bitwig's own Grid editor, showing only what is inside one container. */
final class ContainerWindow extends doH implements aDn {
    private static final Map<rSf, ContainerWindow> OPEN = new WeakHashMap<>();

    private final IcG graph;

    private ContainerWindow(rSf container, IcG graph) {
        super();
        this.graph = graph;
        SVQ(); // initialize, as doH.LGf does
        G_();
        vpw(false); // not modal: the patch stays usable next to it
        Object name = container.Hnt().getValue();
        MJ(name == null ? ContainerModule.NAME : name.toString()); // the title
        cfM((dyC) Canvases.scoped(container, () -> kHn.cfM(graph)));
    }

    /** Opens the container's window, or brings back the one that is open. */
    static void open(rSf container, dve anchor) {
        IcG graph = container.sut();
        if (graph == null) return;
        ContainerWindow window = OPEN.get(container);
        if (window != null && window.Pfd()) return;
        window = new ContainerWindow(container, graph);
        OPEN.put(container, window);
        window.cfM(anchor, aDr.cfM);
    }

    static void close(rSf container) {
        ContainerWindow window = OPEN.remove(container);
        if (window != null && window.Pfd()) window.Hnt();
    }

    @Override public pHd hUR() { // the device the window belongs to
        return graph.IwV(pHd.class) instanceof pHd device ? device : null;
    }

    @Override public SYo iG_() { return IwV(1000L, 480L); } // preferred size, in UI units
    @Override public SYo ni_() { return SYo.MRY(); }       // may be made as large as the screen
}
