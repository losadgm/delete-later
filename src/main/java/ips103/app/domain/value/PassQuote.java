package ips103.app.domain.value;

import java.math.BigDecimal;
import java.util.List;

/** Pricing snapshot in cents; pass allocations retain cart order. */
public record PassQuote(int bundleCount, int totalUses, int subtotalCents,
        Discount volumeDiscount, Discount memberDiscount, Discount familyDiscount,
        int totalCents, List<PricedPass> passes) {
    public PassQuote {
        passes = List.copyOf(passes);
    }

    /** Exact discount and reconciled display amount, both measured in cents. */
    public record Discount(int percent, BigDecimal exactAmountCents, int amountCents) { }

    /** One separately issued pass, including its allocated final price. */
    public record PricedPass(PassBundle bundle, int paidCents) { }
}
