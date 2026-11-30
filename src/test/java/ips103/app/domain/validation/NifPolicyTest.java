package ips103.app.domain.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Unit tests of the identity document rule.
 */
class NifPolicyTest {

    @Test
    void acceptsTheDocumentWithTheLetterOfItsNumber() {
        assertTrue(NifPolicy.validate("12345678Z").isValid());
        assertTrue(NifPolicy.validate("11111111H").isValid());
        assertTrue(NifPolicy.validate("00000000T").isValid());
        assertTrue(NifPolicy.validate("54362315K").isValid());
    }

    @Test
    void acceptsTheLetterInLowerCase() {
        assertTrue(NifPolicy.validate("12345678z").isValid());
    }

    @Test
    void rejectsADocumentWithAWrongLetter() {
        assertFalse(NifPolicy.validate("12345678A").isValid());
        assertFalse(NifPolicy.validate("11111111A").isValid());
    }

    @Test
    void rejectsADocumentThatIsNotEightDigitsAndALetter() {
        assertFalse(NifPolicy.validate("1234567Z").isValid());
        assertFalse(NifPolicy.validate("123456789Z").isValid());
        assertFalse(NifPolicy.validate("1234A678Z").isValid());
    }

    @Test
    void requiresTheDocument() {
        ValidationResult result = NifPolicy.validate(" ");

        assertFalse(result.isValid());
        assertEquals(1, result.errors().size());
        assertEquals("nif", result.errors().get(0).property());
        assertEquals("employee.nif.required", result.errors().get(0).code());
    }
}
