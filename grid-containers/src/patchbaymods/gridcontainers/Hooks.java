package patchbaymods.gridcontainers;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import bitwig.obf.Bg1; // a selection (the objects selected in a panel)
import bitwig.obf.EE; // Bitwig's package libraries' owner
import bitwig.obf.EN; // its base (ap_: makes and attaches its libraries)
import bitwig.obf.MyV; // a stored Grid module (hUR/Hnt(String): its comment)
import bitwig.obf.TIq; // a Grid graph, as Bitwig's Grid widgets take it
import bitwig.obf.Zje; // an editor's scroll position, zoom and selection
import bitwig.obf.dpN; // the main loop (TVZ: the instance)
import bitwig.obf.dtI; // makes one child widget per list entry (cfM: get/set the list)
import bitwig.obf.pPb; // an observable list
import bitwig.obf.iJW; // finds package files by id
import bitwig.obf.pYi; // the packages Bitwig may use
import bitwig.obf.xiW; // copied Grid modules (LaE: the modules)
import bitwig.obf.yxm; // the "module" selection kind: builds the Inspector proxy for a Grid module selection
import com.bitwig.flt.document.core.master.device.IcG; // a Grid's module graph
import com.bitwig.flt.document.core.master.device.Vzt; // base of module containers (cfM(List): deletes modules)
import com.bitwig.flt.document.core.master.device.rSf; // a Grid module
import com.bitwig.flt.packaging.core.Wkj; // Bitwig's package registry
import com.bitwig.flt.widget.core.device.Ar; // the canvas's cable layer (Hnt: a jack leaves)
import com.bitwig.flt.widget.core.device.DyG; // Bitwig's module widget (cfM(Qvs): builds its face)
import com.bitwig.flt.widget.core.device.LCG; // a jack (LEd: its port; cfM(led): its input's source changed)
import com.bitwig.flt.widget.core.device.NIj; // a cable drag from one jack to another
import com.bitwig.flt.widget.core.device.pEN; // a cable drag that began at an output
import com.bitwig.flt.widget.core.device.zbI; // the Grid overview in the device panel
import com.bitwig.flt.widget.core.device.kHn; // the Grid editor
import com.bitwig.flt.widget.core.device.kUM; // the Grid editor canvas
import bml.api.Arg;
import bml.api.At;
import bml.api.Hook;
import bml.api.Return;
import bml.api.This;

/** Remembers the latest Grid module selection (for shortcuts and the Commander) and filters the Grid editors. */
public final class Hooks {
    private static volatile WeakReference<Bg1> lastModuleSelection = new WeakReference<>(null);

    private Hooks() {}

    /** Bitwig builds the Inspector for a Grid module selection. */
    @Hook(target = yxm.class, method = "Hnt(LBg1;Lcom/bitwig/flt/document/core/master/g2L;)LvNj;", at = At.ENTRY, id = "remember-module-selection")
    public static void rememberModuleSelection(@Arg(0) Bg1 selection) {
        lastModuleSelection = new WeakReference<>(selection);
    }

    // A container's window has its own Bg1 selection, which the Inspector never sees: once it settles on modules inside
    // a container, mirror them into the panel selection the Inspector watches. Members can only be selected in a window.

    private static final Map<Bg1, Object> PENDING_MIRROR = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Bg1, List<?>> MIRRORED = Collections.synchronizedMap(new WeakHashMap<>());

    private static void mirrorSoon(Bg1 selection) {
        try {
            if (PENDING_MIRROR.put(selection, Boolean.TRUE) != null) return;
            dpN.TVZ().runAsNextEvent(() -> {
                PENDING_MIRROR.remove(selection);
                mirrorSettled(selection);
            });
        } catch (Throwable t) {
            ContainerActions.MOD.log("could not watch a selection", t);
        }
    }

    private static void mirrorSettled(Bg1 selection) {
        try {
            Bg1 panel = lastModuleSelection.get();
            if (panel == null || panel == selection) return;
            List<?> contents = selection.FzB();
            List<rSf> members = new ArrayList<>();
            boolean foreign = false;
            for (Object o : contents) {
                if (o instanceof rSf m && isMember(m)) members.add(m);
                else foreign = true;
            }
            if (foreign) return; // not a plain module selection: leave the Inspector alone
            List<?> previous = MIRRORED.get(selection);
            if (members.equals(previous)) return;
            if (members.isEmpty() && (previous == null || previous.isEmpty())) return;
            panel.cfM(new ArrayList<>(members));
            MIRRORED.put(selection, members);
        } catch (Throwable t) {
            ContainerActions.MOD.log("could not mirror a container selection", t);
        }
    }

    private static boolean isMember(rSf module) {
        IcG graph = module.sut();
        return graph != null && Canvases.hidden(graph).contains(module);
    }

    @Hook(target = Bg1.class, method = "LaE(Lcom/bitwig/ramona/core/oDc;)V", at = At.ENTRY, id = "watch-selection")
    public static void watchSelectionAdd(@This Bg1 selection, @Arg(0) Object item) { mirrorSoon(selection); }

    @Hook(target = Bg1.class, method = "TMF(Lcom/bitwig/ramona/core/oDc;)V", at = At.ENTRY, id = "watch-selection-tmf")
    public static void watchSelectionTMF(@This Bg1 selection, @Arg(0) Object item) { mirrorSoon(selection); }

    @Hook(target = Bg1.class, method = "qoU(Lcom/bitwig/ramona/core/oDc;)V", at = At.ENTRY, id = "watch-selection-qou")
    public static void watchSelectionQou(@This Bg1 selection, @Arg(0) Object item) { mirrorSoon(selection); }

    @Hook(target = Bg1.class, method = "iHb(Lcom/bitwig/ramona/core/oDc;)V", at = At.ENTRY, id = "watch-selection-ihb")
    public static void watchSelectionIhb(@This Bg1 selection, @Arg(0) Object item) { mirrorSoon(selection); }

    @Hook(target = Bg1.class, method = "UNj(Lcom/bitwig/ramona/core/oDc;)V", at = At.ENTRY, id = "watch-selection-unj")
    public static void watchSelectionUnj(@This Bg1 selection, @Arg(0) Object item) { mirrorSoon(selection); }

    @Hook(target = Bg1.class, method = "cfM(Lcom/bitwig/ramona/core/oDc;I)V", at = At.ENTRY, id = "watch-selection-cfm")
    public static void watchSelectionCfm(@This Bg1 selection, @Arg(0) Object item, @Arg(1) int i) { mirrorSoon(selection); }

    @Hook(target = Bg1.class, method = "MRY(Lcom/bitwig/ramona/core/oDc;I)V", at = At.ENTRY, id = "watch-selection-mry")
    public static void watchSelectionMry(@This Bg1 selection, @Arg(0) Object item, @Arg(1) int i) { mirrorSoon(selection); }

    @Hook(target = Bg1.class, method = "cfM(Ljava/util/Collection;)V", at = At.ENTRY, id = "watch-selection-bulk")
    public static void watchSelectionBulk(@This Bg1 selection, @Arg(0) java.util.Collection<?> contents) { mirrorSoon(selection); }

    /** A Grid editor canvas binds its module widgets to its graph's module list: leave out the modules in containers. */
    @Hook(target = kUM.class, method = "MRY(LTIq;)V", at = At.REPLACE_CALL, callOwner = dtI.class, call = "cfM(LpPb;)V", occurrence = 1,
            id = "bind-canvas-modules")
    public static void bindCanvasModules(dtI widgets, pPb modules) {
        try {
            Canvases.bind(widgets, modules);
        } catch (Throwable t) { // the editor must work without the mod
            ContainerActions.MOD.log("could not filter a Grid editor", t);
            if (widgets.cfM() == null) widgets.cfM(modules);
        }
    }

    // A container's window is a Grid editor with its own scroll position, zoom, selection and scroll range

    @Hook(target = kHn.class, method = "MRY(LTIq;)V", at = At.REPLACE_CALL, callOwner = TIq.class, call = "MIO()LZje;", occurrence = 1, id = "editor-viewport")
    public static Zje editorViewport(TIq graph) {
        return Canvases.viewport(graph);
    }

    @Hook(target = kUM.class, method = "MRY(LTIq;)V", at = At.REPLACE_CALL, callOwner = TIq.class, call = "MIO()LZje;", occurrence = 1, id = "canvas-viewport")
    public static Zje canvasViewport(TIq graph) {
        return Canvases.viewport(graph);
    }

    @Hook(target = kUM.class, method = "MRY(LTIq;)V", at = At.REPLACE_CALL, callOwner = TIq.class, call = "MIO()LZje;", occurrence = 2, id = "canvas-lock")
    public static Zje canvasLock(TIq graph) {
        return Canvases.viewport(graph);
    }

    /** The editor being asked for a limit: the replaced calls below only get its graph. UI thread only. */
    private static kUM measuring;

    @Hook(target = kUM.class, method = "PD3()I", at = At.ENTRY, id = "measure-left")
    public static void measureLeft(@This kUM editor) {
        measuring = editor;
    }

    @Hook(target = kUM.class, method = "PD3()I", at = At.REPLACE_CALL, callOwner = TIq.class, call = "ODA()I", occurrence = 1, id = "scroll-left")
    public static int scrollLeft(TIq graph) {
        return scrollLimit(graph.ODA(), 0);
    }

    @Hook(target = kUM.class, method = "emh()I", at = At.ENTRY, id = "measure-top")
    public static void measureTop(@This kUM editor) {
        measuring = editor;
    }

    @Hook(target = kUM.class, method = "emh()I", at = At.REPLACE_CALL, callOwner = TIq.class, call = "Z1C()I", occurrence = 1, id = "scroll-top")
    public static int scrollTop(TIq graph) {
        return scrollLimit(graph.Z1C(), 1);
    }

    @Hook(target = kUM.class, method = "fFs()I", at = At.ENTRY, id = "measure-right")
    public static void measureRight(@This kUM editor) {
        measuring = editor;
    }

    @Hook(target = kUM.class, method = "fFs()I", at = At.REPLACE_CALL, callOwner = TIq.class, call = "vpw()I", occurrence = 1, id = "scroll-right")
    public static int scrollRight(TIq graph) {
        return scrollLimit(graph.vpw(), 2);
    }

    @Hook(target = kUM.class, method = "BDm()I", at = At.ENTRY, id = "measure-bottom")
    public static void measureBottom(@This kUM editor) {
        measuring = editor;
    }

    @Hook(target = kUM.class, method = "BDm()I", at = At.REPLACE_CALL, callOwner = TIq.class, call = "OzW()I", occurrence = 1, id = "scroll-bottom")
    public static int scrollBottom(TIq graph) {
        return scrollLimit(graph.OzW(), 3);
    }

    private static int scrollLimit(int cell, int side) {
        try {
            int[] area = Canvases.scrollArea(measuring);
            return area == null ? cell : area[side];
        } catch (Throwable t) {
            return cell; // asked on every layout: no log
        }
    }

    /** A jack's input is connected to another output now, or to none. */
    @Hook(target = LCG.class, method = "cfM(Lled;)V", at = At.ENTRY, id = "connection-changed")
    public static void connectionChanged(@This LCG jack) {
        try {
            Canvases.connectionChanged(jack.LEd());
        } catch (Throwable t) {
            ContainerActions.MOD.log("could not follow a connection", t);
        }
    }

    /** A jack is gone from a canvas; the container showing its module's port still needs the cable drawn. */
    @Hook(target = Ar.class, method = "Hnt(Lcom/bitwig/flt/widget/core/device/LCG;)V", at = At.BEFORE_RETURN, id = "jack-left")
    public static void jackLeft(@This Ar cables, @Arg(0) LCG jack) {
        try {
            Canvases.jackLeft(cables, jack);
        } catch (Throwable t) {
            ContainerActions.MOD.log("could not keep a container's cable", t);
        }
    }

    /** The end of a cable drag that began at a free input; its other end may be on a container's edge. */
    @Hook(target = NIj.class, method = "MRY(LeoW;)V", at = At.ENTRY, id = "cable-dropped")
    public static void cableDropped(@This NIj drag) {
        dropped(drag);
    }

    /** The same for a drag that began at an output. */
    @Hook(target = pEN.class, method = "MRY(LeoW;)V", at = At.ENTRY, id = "output-cable-dropped")
    public static void outputCableDropped(@This NIj drag) {
        dropped(drag);
    }

    private static void dropped(NIj drag) {
        try {
            LCG from = drag.UNj == null ? drag.hUR : drag.hUR == null ? drag.UNj : null; // UNj: the output's jack, hUR: the input's
            if (from != null) Canvases.dropped(drag.TMF, from.LEd(), drag.cfM, drag.MRY); // cfM, MRY: where the mouse is
        } catch (Throwable t) {
            ContainerActions.MOD.log("could not add a port to a container", t);
        }
    }

    /** Bitwig builds a module's widget: a Container module gets our face. */
    @Hook(target = DyG.class, method = "cfM(LQvs;)Ldve;", at = At.WRAP_RETURN, allReturns = true, id = "container-face")
    public static Object containerFace(@Return Object face, @Arg(0) Object module) {
        try {
            if (module instanceof rSf m && ContainerModule.is(m)) return Canvases.face(m);
        } catch (Throwable t) {
            ContainerActions.MOD.log("could not build a container's face", t);
        }
        return face;
    }

    /** Bitwig measures the patch (scroll range, overview): leave out the modules in containers. */
    @Hook(target = IcG.class, method = "Coi()V", at = At.REPLACE_CALL, callOwner = IcG.class, call = "Grk()Ljava/util/List;", occurrence = 1,
            id = "measure-visible-modules")
    public static List<?> measuredModules(IcG graph) {
        try {
            return Canvases.measured(graph);
        } catch (Throwable t) {
            ContainerActions.MOD.log("could not measure a patch without its containers' contents", t);
            return graph.Grk();
        }
    }

    /** Bitwig draws the overview in the device panel: leave out the modules in containers. */
    @Hook(target = zbI.class, method = "hUR(Lcom/bitwig/graphics/SYo;)V", at = At.REPLACE_CALL, callOwner = TIq.class,
            call = "Grk()Ljava/util/List;", occurrence = 1, id = "overview-visible-modules")
    public static List<?> overviewModules(TIq graph) {
        return visible(graph, graph.Grk());
    }

    /** Bitwig deletes modules, in one undo step: a container's contents go with it. */
    @Hook(target = Vzt.class, method = "cfM(Ljava/util/List;)V", at = At.REPLACE_CALL, callOwner = List.class,
            call = "iterator()Ljava/util/Iterator;", occurrence = 1, id = "delete-container-contents")
    public static Iterator<?> deletedModules(List<?> modules) {
        return withContents(modules).iterator();
    }

    /** Bitwig copies, cuts or drags modules: a container's contents go with it. */
    @Hook(target = xiW.class, method = "LaE()Ljava/util/List;", at = At.WRAP_RETURN, allReturns = true, id = "copy-container-contents")
    public static Object copiedModules(@Return Object modules) {
        return modules instanceof List<?> l ? withContents(l) : modules;
    }

    /** Bitwig stores a module (project, preset): its file format has a comment per module, which Bitwig leaves empty. */
    @Hook(target = rSf.class, method = "hUR(LaBn;)LMyV;", at = At.WRAP_RETURN, allReturns = true, id = "store-member-tag")
    public static Object storedModule(@Return Object stored, @This rSf module) {
        try {
            String tag = GridAccess.tag(module);
            if (stored instanceof MyV s && Membership.isTag(tag)) s.Hnt(tag); // Hnt: set the stored comment
        } catch (Throwable t) { // saving must never fail because of the mod
            ContainerActions.MOD.log("could not store a container member's tag", t);
        }
        return stored;
    }

    /** Bitwig reads a stored module. */
    @Hook(target = rSf.class, method = "cfM(LMyV;LpZk;)Lcom/bitwig/flt/document/core/master/device/rSf;", at = At.WRAP_RETURN, allReturns = true,
            id = "read-member-tag")
    public static Object readModule(@Return Object module, @Arg(0) Object stored) {
        try {
            if (module instanceof rSf m && stored instanceof MyV s && Membership.isTag(s.hUR())) GridAccess.setTag(m, s.hUR());
        } catch (Throwable t) {
            ContainerActions.MOD.log("could not read a container member's tag", t);
        }
        return module;
    }

    private static List<?> withContents(List<?> modules) {
        try {
            return Canvases.withContents(modules);
        } catch (Throwable t) {
            ContainerActions.MOD.log("could not add a container's contents", t);
            return modules;
        }
    }

    private static List<?> visible(Object graph, List<?> modules) {
        try {
            return Canvases.visible(graph, modules);
        } catch (Throwable t) {
            ContainerActions.MOD.log("could not filter a module list", t);
            return modules;
        }
    }

    // The Container module itself (see ContainerModule)

    @Hook(target = Wkj.class, method = "<clinit>", at = At.BEFORE_RETURN, id = "register-container-module")
    public static void registerModule() {
        guarded("register", ContainerModule::register);
    }

    @Hook(target = pYi.class, method = "<init>()V", at = At.BEFORE_RETURN, id = "allow-container-module")
    public static void allowModule(@This pYi packages) {
        guarded("allow", () -> ContainerModule.allow(packages));
    }

    /** The libraries' owner has made and attached Bitwig's own libraries: add ours next to its module library. */
    @Hook(target = EN.class, method = "ap_()V", at = At.BEFORE_RETURN, id = "add-container-library")
    public static void addLibrary(@This EN owner) {
        if (owner instanceof EE e) guarded("library", () -> ContainerModule.addLibrary(e));
    }

    /** Bitwig looks up a package's file by id, e.g. when it opens a project with a container in it. */
    @Hook(target = iJW.class, method = "cfM(Ljava/util/UUID;)Ljava/io/File;", at = At.WRAP_RETURN, allReturns = true, id = "container-module-file")
    public static Object moduleFile(@Return Object file, @Arg(0) Object id) {
        return ContainerModule.ID.equals(id) ? ContainerModule.file() : file;
    }

    private static void guarded(String what, Runnable step) {
        try {
            step.run();
        } catch (Throwable t) { // Bitwig must start without the Container too
            ContainerActions.MOD.log("Container module: " + what + " failed", t);
        }
    }

    static Object lastModuleSelection() {
        return lastModuleSelection.get();
    }
}
