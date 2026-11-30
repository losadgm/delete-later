package ips103.app.domain.value;

import java.util.Objects;

/** Member entitlement supplied by a trusted lookup, independently of pricing. */
public record PassEligibility(MemberCategory category, boolean family) {
    public PassEligibility {
        Objects.requireNonNull(category, "Member category is required");
    }

    public int memberDiscountPercent() {
        return category == MemberCategory.STANDARD ? 0 : 50;
    }

    public int familyDiscountPercent() { return family ? 5 : 0; }
}
