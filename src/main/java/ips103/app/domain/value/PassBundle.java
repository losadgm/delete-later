package ips103.app.domain.value;

import java.util.Arrays;
import java.util.List;

/** Catalog of non-expiring bundles; prices are in euro cents. */
public enum PassBundle {
    FIVE(5, 500), TEN(10, 900), FIFTEEN(15, 1300);

    private final int uses;
    private final int priceCents;

    PassBundle(int uses, int priceCents) {
        this.uses = uses;
        this.priceCents = priceCents;
    }

    public int uses() { return uses; }

    public int priceCents() { return priceCents; }

    public static List<Integer> sizes() {
        return Arrays.stream(values()).map(PassBundle::uses).toList();
    }

    /** Rejects sizes outside the catalog. */
    public static PassBundle forUses(int uses) {
        return Arrays.stream(values()).filter(bundle -> bundle.uses == uses).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unsupported pass size: " + uses));
    }
}
