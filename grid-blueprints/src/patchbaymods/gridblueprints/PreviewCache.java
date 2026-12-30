package patchbaymods.gridblueprints;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import bitwig.obf.TIq; // a Grid graph, as Bitwig's Grid widgets take it

import patchbaymods.gridblueprints.BlueprintLibrary.Entry;

/**
 * Detached Grid graphs for the panel's preview, loaded in the background (outside any document, so never in the
 * project's undo history); the last few are kept. When one is ready the open panels redraw. These graphs are never pasted. UI thread.
 */
final class PreviewCache {
    private static final int KEEP = 6;
    private static final Map<String, TIq> GRAPHS = new LinkedHashMap<>(16, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, TIq> eldest) { return size() > KEEP; }
    };
    private static final Set<String> LOADING = new HashSet<>();
    private static final Set<String> FAILED = new HashSet<>();

    private PreviewCache() {}

    /** The preview graph of an entry, or null while it loads (a load is started) or when it can't be loaded. */
    static TIq graph(Entry e, Path scratch) {
        String key = key(e);
        TIq graph = GRAPHS.get(key);
        if (graph != null || LOADING.contains(key) || FAILED.contains(key)) return graph;
        LOADING.add(key);
        try {
            GridAccess.detachedPreviewGraph(e.blueprint(), scratch, loaded -> {
                LOADING.remove(key);
                if (loaded instanceof TIq g) GRAPHS.put(key, g);
                else {
                    FAILED.add(key);
                    BlueprintsActions.MOD.log("preview not loaded: " + loaded);
                }
                BrowserView.refreshAll();
            });
        } catch (Exception ex) {
            LOADING.remove(key);
            BlueprintsActions.MOD.log("preview not loaded: " + ex.getMessage()); // e.g. no document seen yet: try again later
        }
        return null;
    }

    private static String key(Entry e) {
        return e.file() + "@" + e.modified();
    }
}
