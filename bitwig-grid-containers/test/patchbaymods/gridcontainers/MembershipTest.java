package patchbaymods.gridcontainers;

import static patchbaymods.gridcontainers.TestRunner.check;
import static patchbaymods.gridcontainers.TestRunner.eq;

import java.util.List;
import java.util.Map;

/** Pure-Java tests for finding a container's members again. */
public final class MembershipTest {
    record M(String name, String tag, Membership.Spot spot) {
        M(String name, String tag) {
            this(name, tag, new Membership.Spot(0, 0, "?"));
        }
    }

    private static List<Map<String, M>> resolve(List<Container> containers, List<M> modules) {
        return Membership.resolve(containers, containers.stream().map(c -> new Membership.Spot(10, 5, "Container")).toList(), modules, M::tag, M::spot);
    }

    private static Container container(String id, String... keys) {
        Container c = new Container();
        c.containerId = id;
        c.name = id;
        c.memberNodeIds = new java.util.ArrayList<>(List.of(keys));
        return c;
    }

    static void testFindsMembersByTagWhateverTheirOrder() {
        List<M> modules = List.of(new M("b", Membership.tag("c1", "m2")), new M("x", ""), new M("y", null), new M("a", Membership.tag("c1", "m1")));
        Map<String, M> found = resolve(List.of(container("c1", "m1", "m2")), modules).get(0);
        eq("a", found.get("m1").name());
        eq("b", found.get("m2").name());
    }

    static void testAPastedCopyGetsItsOwnMembers() {
        List<M> modules = List.of(new M("a", Membership.tag("c1", "m1")), new M("a copy", Membership.tag("c1", "m1")));
        var found = resolve(List.of(container("c1", "m1"), container("c1", "m1")), modules);
        eq("a", found.get(0).get("m1").name());
        eq("a copy", found.get(1).get("m1").name());
    }

    static void testAContainerCopiedWithoutMembersIsEmpty() {
        List<M> modules = List.of(new M("a", Membership.tag("c1", "m1")));
        var found = resolve(List.of(container("c1", "m1"), container("c1", "m1")), modules);
        eq("a", found.get(0).get("m1").name());
        check(found.get(1).isEmpty(), "the copy must not take the original's member");
    }

    static void testFindsAnUntaggedMemberByPlaceAndType() {
        Container c = container("c1", "m1", "m2");
        c.park("m1", new Container.Parked(0, 300, "ADSR"));
        c.park("m2", new Container.Parked(3, 300, "LFO"));
        Container stored = Container.fromMap(withLayout(c).toMap()); // as read back from the project
        List<M> modules = List.of(new M("other", "", new Membership.Spot(10, 305, "Filter")), // same place, another type
                new M("adsr", "", new Membership.Spot(10, 305, "ADSR")), new M("lfo", Membership.tag("c1", "m2")));
        Map<String, M> found = resolve(List.of(stored), modules).get(0);
        eq("adsr", found.get("m1").name());
        eq("lfo", found.get("m2").name());
    }

    static void testAnotherContainersMemberIsNotTakenByPlace() {
        Container c1 = container("c1", "m1"), c2 = container("c2", "m1");
        c2.park("m1", new Container.Parked(0, 300, "ADSR"));
        List<M> modules = List.of(new M("adsr", Membership.tag("c1", "m1"), new Membership.Spot(10, 305, "ADSR")));
        var found = resolve(List.of(c1, c2), modules);
        eq("adsr", found.get(0).get("m1").name());
        check(found.get(1).isEmpty(), "it belongs to c1");
    }

    static void testAModuleAddedAmongTheParkedOnesBelongsToTheContainer() {
        Container c = container("c1", "m1");
        c.park("m1", new Container.Parked(0, 300, "ADSR"));
        M adsr = new M("adsr", Membership.tag("c1", "m1"), new Membership.Spot(10, 305, "ADSR"));
        M added = new M("added", "", new Membership.Spot(14, 302, "LFO"));
        M patch = new M("patch", "", new Membership.Spot(12, 40, "LFO"));
        Map<String, M> found = resolve(List.of(c), List.of(adsr, added, patch)).get(0);
        eq(2, found.size());
        eq("added", found.get("+14,302").name());
    }

    static void testAnAddedModuleGoesToTheNearestContainer() {
        Container c1 = container("c1", "m1"), c2 = container("c2", "m1");
        c1.park("m1", new Container.Parked(0, 300, "ADSR"));
        c2.park("m1", new Container.Parked(0, 365, "ADSR"));
        var found = resolve(List.of(c1, c2), List.of(new M("added", "", new Membership.Spot(10, 362, "LFO"))));
        check(found.get(0).isEmpty(), "c1 is further away");
        eq("added", found.get(1).values().iterator().next().name());
    }

    static void testAnEmptyContainerTakesModulesInItsArea() {
        Container c = container("c1");
        c.setArea(0, 300);
        eq(1, resolve(List.of(c), List.of(new M("first", "", new Membership.Spot(20, 310, "LFO")))).get(0).size());
    }

    static void testAModuleAddedInANestedContainersWindowBelongsToIt() {
        // B in the patch at 10,5; A is B's member, parked at 0,320; A's members are parked beside it in the same band
        Container b = container("b", "m1"), a = container("a", "m1");
        b.park("m1", new Container.Parked(-10, 315, "Container"));
        a.park("m1", new Container.Parked(40, 0, "ADSR"));
        List<Membership.Spot> places = List.of(new Membership.Spot(10, 5, "Container"), new Membership.Spot(0, 320, "Container"));
        List<M> modules = List.of(new M("a", Membership.tag("b", "m1"), places.get(1)),
                new M("adsr", Membership.tag("a", "m1"), new Membership.Spot(40, 320, "ADSR")),
                new M("added", "", new Membership.Spot(44, 322, "LFO")));
        var found = Membership.resolve(List.of(b, a), places, modules, M::tag, M::spot);
        eq("a", found.get(0).get("m1").name());
        eq(2, found.get(1).size());
        eq("added", found.get(1).get("+44,322").name());
    }

    private static Container withLayout(Container c) {
        for (String key : c.memberNodeIds) c.internalLayout.put(key, new Container.Pos(0, 0));
        return c;
    }

    static void testOtherTextIsNotATag() {
        check(!Membership.isTag("my note"), "a comment of the user's");
        check(Membership.isTag(Membership.tag("c", "m")), "a tag");
    }
}
