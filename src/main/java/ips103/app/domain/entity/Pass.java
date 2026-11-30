package ips103.app.domain.entity;

import java.time.LocalDate;
import java.util.List;

import ips103.app.domain.validation.ValidationResult;
import ips103.app.domain.value.PassBundle;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

/**
 * Domain entity of a multi-use pass: a bundle of uses a member bought, spent one
 * use per attendee of a booking.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Pass {
    /** Number of uses a bundle can hold. */
    public static final List<Integer> SIZES = PassBundle.sizes();

    private long id;
    private int version;
    private long memberId;
    private int usesBought;
    private int usesLeft;
    @NonNull
    private LocalDate purchasedOn;

    /** Purchase metadata is unknown for legacy passes. */
    private Long purchaseId;
    private Integer paidCents;
    /** The single facility where the uses of this pass apply. */
    private long facilityId;

    /** @return whether the pass still has a use to spend. */
    public boolean hasUses() {
        return usesLeft > 0;
    }

    /** Spends one use of the pass. */
    public void spendUse() {
        assert hasUses() : "pass " + id + " has no uses left";
        usesLeft--;
    }

    /** Gives back one use, for a booking that no longer needs it. */
    public void returnUse() {
        assert usesLeft < usesBought : "pass " + id + " is already full";
        usesLeft++;
    }

    /**
     * Validates the pass attributes.
     *
     * @return the broken rules, empty if the pass is valid.
     */
    public ValidationResult validate() {
        ValidationResult result = ValidationResult.valid();
        if (memberId <= 0)
            result.add("memberId", "pass.member.required");
        if (facilityId <= 0)
            result.add("facilityId", "pass.facility.required");
        if (!SIZES.contains(usesBought))
            result.add("usesBought", "pass.size.invalid");
        if (usesLeft < 0 || usesLeft > usesBought)
            result.add("usesLeft", "pass.uses.range");
        return result;
    }
}
