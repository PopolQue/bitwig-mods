package patchbaymods.gridcontainers;

import java.util.UUID;

/** Short unique ids for containers, ports, macros and device pages. */
public final class Ids {
    private Ids() {}

    public static String next(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }
}
