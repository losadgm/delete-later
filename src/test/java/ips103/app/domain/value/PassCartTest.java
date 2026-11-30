package ips103.app.domain.value;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import ips103.app.domain.entity.Pass;
import ips103.app.domain.validation.PassPricingPolicy;

class PassCartTest {
    @ParameterizedTest
    @CsvSource({"5,500", "10,900", "15,1300"})
    void catalogAndPassValidationShareSizes(int uses, int cents) {
        assertEquals(cents, PassBundle.forUses(uses).priceCents());
        assertEquals(uses, PassBundle.forUses(uses).uses());
        assertEquals(List.of(5, 10, 15), Pass.SIZES);
        assertEquals(PassBundle.sizes(), Pass.SIZES);
    }

    @ParameterizedTest
    @ValueSource(ints = {Integer.MIN_VALUE, -1, 0, 1, 6, 20, Integer.MAX_VALUE})
    void unsupportedSizesCannotBeQuotedEvenForZeroQuantity(int uses) {
        assertThrows(IllegalArgumentException.class, () -> PassBundle.forUses(uses));
        assertInvalid(new PassCart(List.of(new PassCart.Line(uses, 0))), "pass.size.invalid");
    }

    @Test
    void emptyAndZeroCartsAreNotPurchasable() {
        assertInvalid(new PassCart(List.of()), "pass.cart.empty");
        assertInvalid(new PassCart(List.of(new PassCart.Line(5, 0))), "pass.cart.empty");
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, Integer.MIN_VALUE})
    void rejectsNegativeQuantities(int quantity) {
        assertInvalid(new PassCart(List.of(new PassCart.Line(5, quantity))), "pass.quantity.negative");
    }

    @Test
    void maximumAppliesToAggregateAcrossLinesWithoutIntegerOverflow() {
        assertInvalid(new PassCart(List.of(new PassCart.Line(5, 50), new PassCart.Line(10, 51))),
                "pass.cart.tooLarge");
        assertInvalid(new PassCart(List.of(new PassCart.Line(5, Integer.MAX_VALUE),
                new PassCart.Line(10, Integer.MAX_VALUE))), "pass.cart.tooLarge");
        assertInvalid(new PassCart(List.of(new PassCart.Line(15, 101))), "pass.cart.tooLarge");
    }

    @Test
    void maximumCartHasBoundedUsesAndStoredAmount() {
        PassCart cart = new PassCart(List.of(new PassCart.Line(15, PassCart.MAX_BUNDLES)));
        assertTrue(cart.validate().isValid());
        PassQuote quote = new PassPricingPolicy().quote(cart, new PassEligibility(MemberCategory.STANDARD, false));
        assertEquals(130000, quote.subtotalCents());
        assertEquals(1500, quote.totalUses());
        assertEquals(91000, quote.totalCents());
    }

    private static void assertInvalid(PassCart cart, String code) {
        var validation = cart.validate();
        assertFalse(validation.isValid());
        assertTrue(validation.errors().stream().anyMatch(error -> error.code().equals(code)));
        assertThrows(IllegalArgumentException.class,
                () -> new PassPricingPolicy().quote(cart, new PassEligibility(MemberCategory.STANDARD, false)));
    }
}
