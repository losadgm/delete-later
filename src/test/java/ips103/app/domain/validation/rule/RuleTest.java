package ips103.app.domain.validation.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import ips103.app.domain.validation.ValidationError;

/**
 * Unit tests of how rules compose: every broken one, the first one, one after
 * another holds, on a part, and on each part.
 */
class RuleTest {
    private static final Rule<Integer> POSITIVE = Rule.breaks("n", "positive", n -> n <= 0);
    private static final Rule<Integer> EVEN = Rule.breaks("n", "even", n -> n % 2 != 0);
    private static final Rule<Integer> SMALL = Rule.breaks("n", "small", n -> n > 10);

    @Test
    void allReportsEveryBrokenRule() {
        assertEquals(List.of("positive", "even"), Rule.all(POSITIVE, EVEN, SMALL).codes(-1));
        assertTrue(Rule.all(POSITIVE, EVEN, SMALL).holds(4));
    }

    @Test
    void firstOfStopsAtTheFirstBrokenRule() {
        assertEquals(List.of("positive"), Rule.firstOf(POSITIVE, EVEN).codes(-1));
        assertEquals(List.of("even"), Rule.firstOf(POSITIVE, EVEN).codes(3));
    }

    @Test
    void thenChecksTheNextRuleOnlyWhenTheFirstHolds() {
        assertEquals(List.of("positive"), POSITIVE.then(Rule.all(EVEN, SMALL)).codes(-3));
        assertEquals(List.of("even", "small"), POSITIVE.then(Rule.all(EVEN, SMALL)).codes(13));
    }

    @Test
    void checksAPartOrEachPartOfLargerFacts() {
        assertEquals(List.of("even"), EVEN.<String>on(String::length).codes("abc"));
        assertEquals(List.of("even", "even"), Rule.forEach((List<Integer> numbers) -> numbers, EVEN)
                .check(List.of(1, 2, 3)).errors().stream().map(ValidationError::code).toList());
    }

    @Test
    void namesThePropertyFromTheFactsWhenAsked() {
        Rule<Integer> pointed = Rule.breaks(n -> "items[" + n + "]", "odd", n -> n % 2 != 0);

        assertEquals("items[3]", pointed.check(3).errors().get(0).property());
    }
}
