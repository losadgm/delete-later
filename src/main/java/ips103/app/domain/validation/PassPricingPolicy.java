package ips103.app.domain.validation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import ips103.app.domain.value.PassBundle;
import ips103.app.domain.value.PassCart;
import ips103.app.domain.value.PassEligibility;
import ips103.app.domain.value.PassQuote;
import ips103.app.domain.value.PassQuote.Discount;
import ips103.app.domain.value.PassQuote.PricedPass;

/** Pure purchase calculation shared by previews and authoritative purchases. */
public final class PassPricingPolicy {
    /** Rejects invalid carts before arithmetic or allocation. */
    public PassQuote quote(PassCart cart, PassEligibility eligibility) {
        Objects.requireNonNull(cart, "Cart is required");
        Objects.requireNonNull(eligibility, "Eligibility is required");
        ValidationResult validation = cart.validate();
        if (!validation.isValid())
            throw new IllegalArgumentException("Invalid pass cart: " + validation.errors());

        List<PassBundle> bundles = new ArrayList<>();
        for (PassCart.Line line : cart.lines()) {
            PassBundle bundle = PassBundle.forUses(line.uses());
            for (int index = 0; index < line.quantity(); index++)
                bundles.add(bundle);
        }
        int count = bundles.size();
        // MAX_BUNDLES bounds subtotal to 130,000 cents and uses to 1,500.
        int subtotal = bundles.stream().mapToInt(PassBundle::priceCents).sum();
        int uses = bundles.stream().mapToInt(PassBundle::uses).sum();
        int volumePercent = count >= 4 ? 30 : count == 3 ? 25 : count == 2 ? 20 : 0;
        BigDecimal before = BigDecimal.valueOf(subtotal);
        Discount volume = discount(before, volumePercent);
        BigDecimal afterVolume = before.subtract(volume.exactAmountCents());
        Discount member = discount(afterVolume, eligibility.memberDiscountPercent());
        BigDecimal afterMember = afterVolume.subtract(member.exactAmountCents());
        Discount family = discount(afterMember, eligibility.familyDiscountPercent());
        int total = rounded(afterMember.subtract(family.exactAmountCents()));
        return new PassQuote(count, uses, subtotal, volume, member, family, total,
                allocate(bundles, subtotal, total));
    }

    private static Discount discount(BigDecimal before, int percent) {
        BigDecimal exact = before.multiply(BigDecimal.valueOf(percent)).movePointLeft(2);
        // Rounded cumulative balances make display amounts reconcile without
        // feeding any intermediate rounding back into the charge calculation.
        return new Discount(percent, exact, rounded(before) - rounded(before.subtract(exact)));
    }

    private static int rounded(BigDecimal cents) {
        return cents.setScale(0, RoundingMode.HALF_UP).intValueExact();
    }

    private static List<PricedPass> allocate(List<PassBundle> bundles, int subtotal, int total) {
        int[] paid = new int[bundles.size()];
        long[] remainders = new long[bundles.size()];
        List<Integer> order = new ArrayList<>();
        int allocated = 0;
        for (int index = 0; index < bundles.size(); index++) {
            long numerator = (long) total * bundles.get(index).priceCents();
            paid[index] = (int) (numerator / subtotal);
            remainders[index] = numerator % subtotal;
            allocated += paid[index];
            order.add(index);
        }
        order.sort(Comparator.<Integer>comparingLong(index -> remainders[index]).reversed()
                .thenComparingInt(Integer::intValue));
        for (int index = 0; index < total - allocated; index++)
            paid[order.get(index)]++;
        List<PricedPass> result = new ArrayList<>();
        for (int index = 0; index < bundles.size(); index++)
            result.add(new PricedPass(bundles.get(index), paid[index]));
        return result;
    }
}
