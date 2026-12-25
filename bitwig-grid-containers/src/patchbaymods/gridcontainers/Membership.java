package patchbaymods.gridcontainers;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Which modules belong to which container. Each member carries a tag with its container's id and its key inside it, so
 * moving modules, reopening a project or inserting others in between changes nothing. A pasted copy has the same tags as
 * the original: the second container with an id takes the second module with each of its tags, in the graph's order.
 */
public final class Membership {
    private static final String PREFIX = "grid-containers:";

    private Membership() {}

    public static String tag(String containerId, String key) {
        return PREFIX + containerId + "/" + key;
    }

    public static boolean isTag(String text) {
        return text != null && text.startsWith(PREFIX);
    }

    /** A module's place and type on the Grid. */
    public record Spot(int x, int y, String type) {}

    /**
     * For each container, in the given order, its members by key. Members that are gone are missing from the map.
     *
     * <p>A member without its tag (Bitwig restores a crashed project from its undo history, which has no tags; or a project
     * was saved without the mod) is recognised by its type and its place relative to the Container module.
     *
     * <p>A module without a tag that stands among a container's parked members belongs to it too: it was added in the
     * container's window. Its key starts with "+". It gets no tag, so undo and redo need no special care.
     *
     * @param places each container's own cell, in the same order
     * @param modules the graph's modules in order; {@code tagOf} reads a module's tag (any other text is ignored)
     */
    public static <M> List<Map<String, M>> resolve(List<Container> containers, List<Spot> places, List<M> modules,
                                                   Function<M, String> tagOf, Function<M, Spot> spotOf) {
        Map<String, List<M>> byTag = new HashMap<>();
        for (M m : modules) {
            String tag = tagOf.apply(m);
            if (isTag(tag)) byTag.computeIfAbsent(tag, k -> new ArrayList<>()).add(m);
        }
        Map<String, Integer> seen = new HashMap<>();
        Set<M> taken = Collections.newSetFromMap(new IdentityHashMap<>());
        List<Map<String, M>> out = new ArrayList<>();
        for (Container c : containers) {
            int copy = seen.merge(c.containerId, 1, Integer::sum) - 1;
            Map<String, M> members = new LinkedHashMap<>();
            for (String key : c.memberNodeIds) {
                List<M> tagged = byTag.getOrDefault(tag(c.containerId, key), List.of());
                if (copy < tagged.size()) members.put(key, tagged.get(copy));
            }
            taken.addAll(members.values());
            out.add(members);
        }
        Map<Spot, M> bySpot = null; // only needed when a tag is missing
        for (int i = 0; i < containers.size(); i++) {
            Container c = containers.get(i);
            for (String key : c.memberNodeIds) {
                Container.Parked at = c.parked(key);
                if (out.get(i).containsKey(key) || at == null) continue;
                if (bySpot == null) {
                    bySpot = new HashMap<>();
                    for (M m : modules) bySpot.put(spotOf.apply(m), m);
                }
                M m = bySpot.get(new Spot(places.get(i).x() + at.dx(), places.get(i).y() + at.dy(), at.type()));
                if (m != null && taken.add(m)) out.get(i).put(key, m);
            }
        }
        // A container inside another one is parked in the same band as its own members: what counts is the place of the
        // outermost container, the one in the patch.
        Map<Spot, Integer> byPlace = new HashMap<>();
        for (int i = 0; i < places.size(); i++) byPlace.putIfAbsent(places.get(i), i);
        int[] parent = new int[containers.size()];
        java.util.Arrays.fill(parent, -1);
        for (int i = 0; i < containers.size(); i++) {
            for (M m : out.get(i).values()) {
                Integer j = byPlace.get(spotOf.apply(m));
                if (j != null && j != i) parent[j] = i;
            }
        }
        List<Spot> outer = new ArrayList<>();
        for (int i = 0; i < containers.size(); i++) {
            int r = i;
            for (int hops = 0; parent[r] >= 0 && hops < containers.size(); hops++) r = parent[r];
            outer.add(places.get(r));
        }
        for (M m : modules) {
            if (taken.contains(m) || containers.isEmpty()) continue;
            Spot at = spotOf.apply(m);
            int nearest = -1, distance = NEAR + 1;
            for (int i = 0; i < containers.size(); i++) {
                if (at.y() - outer.get(i).y() < FAR) continue; // a module of the patch itself
                int d = distance(containers.get(i), places.get(i), at);
                if (d < distance) {
                    distance = d;
                    nearest = i;
                }
            }
            if (nearest >= 0) out.get(nearest).put("+" + at.x() + "," + at.y(), m);
        }
        return out;
    }

    /** How near to a parked member a module without a tag must be to belong to the same container, in cells. */
    static final int NEAR = 60;
    /** Modules less than this many rows below the outermost container are the patch's own. Members are parked twice as far or more. */
    static final int FAR = 150;

    private static int distance(Container c, Spot place, Spot at) {
        int best = Integer.MAX_VALUE;
        for (String key : c.memberNodeIds) {
            Container.Parked p = c.parked(key);
            if (p == null) continue;
            best = Math.min(best, distance(place, p, at));
        }
        return c.area() == null ? best : Math.min(best, distance(place, c.area(), at));
    }

    private static int distance(Spot place, Container.Parked parked, Spot at) {
        return Math.max(Math.abs(place.x() + parked.dx() - at.x()), Math.abs(place.y() + parked.dy() - at.y()));
    }
}
