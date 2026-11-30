package ips103.app.domain.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Unit tests of the email rule.
 */
class EmailPolicyTest {

    @Test
    void acceptsACommonAddress() {
        assertTrue(EmailPolicy.validate("ada@example.com").isValid());
        assertTrue(EmailPolicy.validate("ada.lovelace+ips@uniovi.es").isValid());
    }

    @Test
    void rejectsAnAddressWithoutLocalPartDomainOrDot() {
        assertFalse(EmailPolicy.validate("ada@example").isValid());
        assertFalse(EmailPolicy.validate("ada.example.com").isValid());
        assertFalse(EmailPolicy.validate("a da@example.com").isValid());
        assertFalse(EmailPolicy.validate("@example.com").isValid());
        assertFalse(EmailPolicy.validate("ada@").isValid());
    }

    @Test
    void requiresTheAddress() {
        ValidationResult result = EmailPolicy.validate(" ");

        assertFalse(result.isValid());
        assertEquals(1, result.errors().size());
        assertEquals("email", result.errors().get(0).property());
        assertEquals("employee.email.required", result.errors().get(0).code());
    }
}
