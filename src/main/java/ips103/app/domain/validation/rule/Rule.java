package ips103.app.domain.validation.rule;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

import ips103.app.domain.validation.ValidationError;
import ips103.app.domain.validation.ValidationResult;

/**
 * A business rule over a set of facts: it answers which of its conditions the facts
 * break, as a {@link ValidationResult}, and never throws.
 *
 * <p>Small rules are written once, each with one reason to change, and composed into
 * the rules of an operation: {@link #all} collects every broken rule, {@link #firstOf}
 * stops at the first one, {@link #then} checks a rule only when another holds,
 * {@link #on} checks a part of larger facts and {@link #forEach} checks each part of
 * a list. The facts are loaded before, so a rule is a pure function, easy to test and
 * to reuse in another operation.
 *
 * @param <F> the facts the rule looks at.
 */
@FunctionalInterface
public interface Rule<F> {

    /**
     * Checks the facts.
     *
     * @param facts what the rule looks at.
     * @return the broken conditions, empty when the rule holds.
     */
    ValidationResult check(F facts);

    /**
     * Tells whether the facts keep the rule.
     *
     * @param facts what the rule looks at.
     * @return {@code true} if nothing is broken.
     */
    default boolean holds(F facts) {
        return check(facts).isValid();
    }

    /**
     * The codes of the conditions the facts break, in order and each once.
     *
     * @param facts what the rule looks at.
     * @return the codes, empty when the rule holds.
     */
    default List<String> codes(F facts) {
        return check(facts).errors().stream().map(ValidationError::code).distinct().toList();
    }

    /**
     * Checks another rule only when this one holds, which keeps a later rule from
     * reporting what an earlier one already explains.
     *
     * @param next the rule checked after this one.
     * @return the rule of both, in order.
     */
    default Rule<F> then(Rule<F> next) {
        assert next != null : "the next rule cannot be null";
        return facts -> {
            ValidationResult first = check(facts);
            return first.isValid() ? next.check(facts) : first;
        };
    }

    /**
     * Checks this rule on a part of larger facts.
     *
     * @param <W>  the larger facts.
     * @param part how to take the part this rule looks at.
     * @return the rule over the larger facts.
     */
    default <W> Rule<W> on(Function<W, F> part) {
        assert part != null : "the part cannot be null";
        return whole -> check(part.apply(whole));
    }

    /**
     * A single condition: broken when a predicate says so, with a property and a
     * code.
     *
     * @param <F>      the facts.
     * @param property the property the broken condition points at.
     * @param code     the code of the broken condition.
     * @param broken   when the condition is broken.
     * @return the rule.
     */
    static <F> Rule<F> breaks(String property, String code, Predicate<F> broken) {
        return breaks(facts -> property, code, broken);
    }

    /**
     * A single condition whose property depends on the facts, such as the position of
     * an attendee in a list.
     *
     * @param <F>      the facts.
     * @param property the property the broken condition points at.
     * @param code     the code of the broken condition.
     * @param broken   when the condition is broken.
     * @return the rule.
     */
    static <F> Rule<F> breaks(Function<F, String> property, String code, Predicate<F> broken) {
        assert property != null && code != null && broken != null : "the condition is whole";
        return facts -> broken.test(facts) ? ValidationResult.valid().add(property.apply(facts), code)
                : ValidationResult.valid();
    }

    /**
     * Every rule, each one checked and every broken condition reported.
     *
     * @param <F>   the facts.
     * @param rules the rules.
     * @return the rule of them all.
     */
    @SafeVarargs
    static <F> Rule<F> all(Rule<F>... rules) {
        // Copied one by one: the array itself never leaves the method.
        List<Rule<F>> list = new ArrayList<>();
        for (Rule<F> rule : rules)
            list.add(rule);
        return facts -> {
            ValidationResult result = ValidationResult.valid();
            list.forEach(rule -> result.addAll(rule.check(facts)));
            return result;
        };
    }

    /**
     * The rules in order, stopping at the first that is broken: for conditions where
     * the later ones make no sense once an earlier one fails.
     *
     * @param <F>   the facts.
     * @param rules the rules, in order.
     * @return the rule of them all.
     */
    @SafeVarargs
    static <F> Rule<F> firstOf(Rule<F>... rules) {
        // Copied one by one: the array itself never leaves the method.
        List<Rule<F>> list = new ArrayList<>();
        for (Rule<F> rule : rules)
            list.add(rule);
        return facts -> {
            for (Rule<F> rule : list) {
                ValidationResult result = rule.check(facts);
                if (!result.isValid())
                    return result;
            }
            return ValidationResult.valid();
        };
    }

    /**
     * Checks a rule on each part of a list the facts hold, reporting every part.
     *
     * @param <W>   the facts that hold the list.
     * @param <P>   the parts.
     * @param parts how to take the parts.
     * @param rule  the rule each part keeps.
     * @return the rule over the facts.
     */
    static <W, P> Rule<W> forEach(Function<W, List<P>> parts, Rule<P> rule) {
        assert parts != null && rule != null : "the parts and the rule cannot be null";
        return whole -> {
            ValidationResult result = ValidationResult.valid();
            parts.apply(whole).forEach(part -> result.addAll(rule.check(part)));
            return result;
        };
    }
}
