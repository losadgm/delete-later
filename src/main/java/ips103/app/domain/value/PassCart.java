package ips103.app.domain.value;

import java.util.List;
import java.util.Objects;

import ips103.app.domain.validation.ValidationResult;

/** Immutable cart in input order. Invalid input can be displayed before quoting. */
public record PassCart(List<Line> lines) {
    /** Bounds transaction size, allocation work and stored integer amounts. */
    public static final int MAX_BUNDLES = 100;

    public PassCart {
        lines = List.copyOf(Objects.requireNonNull(lines, "Cart lines are required"));
    }

    /** Integer quantities exclude fractional bundles; zero means unselected. */
    public record Line(int uses, int quantity) { }

    public ValidationResult validate() {
        ValidationResult result = ValidationResult.valid();
        long count = 0;
        for (int index = 0; index < lines.size(); index++) {
            Line line = lines.get(index);
            String property = "lines[" + index + "]";
            if (!PassBundle.sizes().contains(line.uses()))
                result.add(property + ".uses", "pass.size.invalid");
            if (line.quantity() < 0)
                result.add(property + ".quantity", "pass.quantity.negative");
            else
                count += line.quantity();
        }
        if (count == 0)
            result.add("lines", "pass.cart.empty");
        if (count > MAX_BUNDLES)
            result.add("lines", "pass.cart.tooLarge");
        return result;
    }
}
