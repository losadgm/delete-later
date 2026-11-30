/**
 * Business rules as small, composable specifications over loaded facts.
 *
 * <p>How a feature organises its rules, as the bookings do in
 * {@code domain.validation.booking}:
 *
 * <ol>
 * <li><b>Facts.</b> A record per operation holds everything its rules look at
 * (the subject, the current time, related records already read). The service loads
 * them in one place, so no rule reads a repository and no rule is untestable.</li>
 * <li><b>Leaf rules.</b> Each condition is one {@link ips103.app.domain.validation.rule.Rule},
 * usually {@code Rule.breaks(property, code, predicate)}, named after what it asks
 * for. One reason to change each, and the code it reports is its only output.</li>
 * <li><b>Rules of an operation.</b> A policy composes the leaves for each operation
 * with {@code all}, {@code firstOf}, {@code then}, {@code on} and {@code forEach}:
 * reading it is reading the rules of the club for that operation.</li>
 * <li><b>One source.</b> Whatever needs a rule (a command that refuses, a screen that
 * explains why not, a calendar that greys out the hours) asks the same rule, never a
 * copy of its condition.</li>
 * </ol>
 *
 * <p>A new rule is a new leaf added to the composition of the operations it belongs
 * to: nothing else changes. Entity invariants that hold for any operation stay in the
 * {@code validate()} of the entity and enter a composition as one more rule.
 */
package ips103.app.domain.validation.rule;
