package ips103.app.domain.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import ips103.app.domain.value.MemberCategory;
import ips103.app.domain.value.PassBundle;
import ips103.app.domain.value.PassCart;
import ips103.app.domain.value.PassCart.Line;
import ips103.app.domain.value.PassEligibility;
import ips103.app.domain.value.PassQuote;

class PassPricingPolicyTest {
    private final PassPricingPolicy pricing = new PassPricingPolicy();

    @ParameterizedTest
    @CsvSource({
        "1,0,0,STANDARD,false,500", "0,1,0,STANDARD,false,900",
        "0,0,1,STANDARD,false,1300", "2,0,0,STANDARD,false,800",
        "3,0,0,STANDARD,false,1125", "4,0,0,STANDARD,false,1400",
        "5,0,0,STANDARD,false,1750", "1,1,0,STANDARD,false,1120",
        "1,1,1,STANDARD,false,2025", "0,0,1,CHILD,false,650",
        "0,0,1,SENIOR,false,650", "1,0,0,STANDARD,true,475",
        "0,2,0,CHILD,true,684", "0,2,0,SENIOR,true,684",
        "0,0,3,CHILD,true,1389", "0,0,3,SENIOR,true,1389",
        "0,0,4,CHILD,true,1729", "0,0,4,SENIOR,true,1729"
    })
    void matchesConfirmedExamples(int five, int ten, int fifteen, MemberCategory category,
            boolean family, int expected) {
        PassQuote quote = pricing.quote(cart(five, ten, fifteen), new PassEligibility(category, family));
        assertEquals(expected, quote.totalCents());
        assertEquals(five + ten + fifteen, quote.bundleCount());
        assertEquals(5 * five + 10 * ten + 15 * fifteen, quote.totalUses());
        assertEquals(500 * five + 900 * ten + 1300 * fifteen, quote.subtotalCents());
        assertReconciles(quote);
    }

    @ParameterizedTest
    @EnumSource(MemberCategory.class)
    void allEligibilityCombinationsAndVolumeBoundaries(MemberCategory category) {
        for (boolean family : new boolean[] {false, true}) {
            for (int count : new int[] {1, 2, 3, 4, 5, PassCart.MAX_BUNDLES}) {
                PassQuote quote = pricing.quote(cart(count, 0, 0), new PassEligibility(category, family));
                int volume = count >= 4 ? 30 : count == 3 ? 25 : count == 2 ? 20 : 0;
                int age = category == MemberCategory.STANDARD ? 0 : 50;
                BigDecimal expected = BigDecimal.valueOf(500L * count)
                        .multiply(BigDecimal.valueOf(100 - volume)).movePointLeft(2)
                        .multiply(BigDecimal.valueOf(100 - age)).movePointLeft(2)
                        .multiply(BigDecimal.valueOf(family ? 95 : 100)).movePointLeft(2);
                assertEquals(expected.setScale(0, RoundingMode.HALF_UP).intValueExact(), quote.totalCents());
                assertEquals(volume, quote.volumeDiscount().percent());
                assertEquals(age, quote.memberDiscount().percent());
                assertEquals(family ? 5 : 0, quote.familyDiscount().percent());
                assertReconciles(quote);
            }
        }
    }

    @Test
    void roundsHalfCentUpAndKeepsExactDiscounts() {
        PassQuote quote = pricing.quote(cart(1, 0, 0), new PassEligibility(MemberCategory.CHILD, true));
        assertEquals(238, quote.totalCents());
        assertEquals(0, new BigDecimal("12.5").compareTo(quote.familyDiscount().exactAmountCents()));
        assertEquals(12, quote.familyDiscount().amountCents());
        assertReconciles(quote);
    }

    @Test
    void allocatesRemainderToFirstPassOnEqualFractions() {
        PassQuote quote = pricing.quote(cart(3, 0, 0), new PassEligibility(MemberCategory.STANDARD, true));
        assertEquals(1069, quote.totalCents());
        assertEquals(List.of(357, 356, 356), quote.passes().stream().map(PassQuote.PricedPass::paidCents).toList());
    }

    @Test
    void largestRemainderWinsAndCartOrderIsRetained() {
        PassCart cart = new PassCart(List.of(new Line(15, 1), new Line(5, 1), new Line(10, 1)));
        PassQuote quote = pricing.quote(cart, new PassEligibility(MemberCategory.CHILD, true));
        assertEquals(962, quote.totalCents());
        assertEquals(List.of(463, 178, 321), quote.passes().stream().map(PassQuote.PricedPass::paidCents).toList());
        assertEquals(List.of(PassBundle.FIFTEEN, PassBundle.FIVE, PassBundle.TEN),
                quote.passes().stream().map(PassQuote.PricedPass::bundle).toList());
        assertReconciles(quote);
    }

    @Test
    void repeatedLinesAndCopiesCountAsBundles() {
        PassQuote quote = pricing.quote(new PassCart(List.of(new Line(5, 1), new Line(5, 1))),
                new PassEligibility(MemberCategory.STANDARD, false));
        assertEquals(2, quote.bundleCount());
        assertEquals(20, quote.volumeDiscount().percent());
        assertEquals(800, quote.totalCents());
    }

    @Test
    void mixedCartsAlwaysReconcileAcrossAllEntitlements() {
        for (MemberCategory category : MemberCategory.values())
            for (boolean family : new boolean[] {false, true})
                for (int five = 0; five <= 5; five++)
                    for (int ten = 0; ten <= 5; ten++)
                        for (int fifteen = 0; fifteen <= 5; fifteen++)
                            if (five + ten + fifteen > 0)
                                assertReconciles(pricing.quote(cart(five, ten, fifteen),
                                        new PassEligibility(category, family)));
    }

    @Test
    void cartAndQuoteCollectionsAreImmutable() {
        List<Line> source = new ArrayList<>(List.of(new Line(5, 1)));
        PassCart cart = new PassCart(source);
        source.clear();
        assertEquals(1, cart.lines().size());
        assertThrows(UnsupportedOperationException.class, () -> cart.lines().clear());
        PassQuote quote = pricing.quote(cart, new PassEligibility(MemberCategory.STANDARD, false));
        assertThrows(UnsupportedOperationException.class, () -> quote.passes().clear());
    }

    @Test
    void requiresExplicitEligibilityAndCart() {
        assertThrows(NullPointerException.class, () -> new PassEligibility(null, false));
        assertThrows(NullPointerException.class, () -> pricing.quote(cart(1, 0, 0), null));
        assertThrows(NullPointerException.class,
                () -> pricing.quote(null, new PassEligibility(MemberCategory.STANDARD, false)));
    }

    private static PassCart cart(int five, int ten, int fifteen) {
        return new PassCart(List.of(new Line(5, five), new Line(10, ten), new Line(15, fifteen)));
    }

    private static void assertReconciles(PassQuote quote) {
        assertEquals(quote.totalCents(), quote.passes().stream().mapToInt(PassQuote.PricedPass::paidCents).sum());
        assertEquals(quote.subtotalCents(), quote.totalCents() + quote.volumeDiscount().amountCents()
                + quote.memberDiscount().amountCents() + quote.familyDiscount().amountCents());
        assertEquals(quote.bundleCount(), quote.passes().size());
        assertTrue(quote.passes().stream().allMatch(pass -> pass.paidCents() > 0
                && pass.paidCents() <= pass.bundle().priceCents()));
    }
}
