package ips103.app.service.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import ips103.app.domain.validation.ValidationResult;
import ips103.app.service.exceptions.BusinessException;

/**
 * Unit tests of the business checks.
 */
class BusinessChecksTest {

    @Test
    void acceptsAValidResult() throws BusinessException {
        BusinessChecks.check(ValidationResult.valid());
    }

    @Test
    void rejectsAResultWithBrokenRules() {
        ValidationResult validation = ValidationResult.valid().add("nif", "employee.nif.required");

        BusinessException error = assertThrows(BusinessException.class,
                () -> BusinessChecks.check(validation));

        assertEquals(validation, error.validation().orElseThrow());
    }

    @Test
    void checksACondition() throws BusinessException {
        BusinessChecks.check(true, "requestId", "timeOff.request.missing");

        BusinessException error = assertThrows(BusinessException.class,
                () -> BusinessChecks.check(false, "requestId", "timeOff.request.missing"));

        assertEquals("requestId: timeOff.request.missing", error.getMessage());
    }

    @Test
    void requiresAPresentOptional() throws BusinessException {
        assertEquals(7L, BusinessChecks.requirePresent(Optional.of(7L), "missing"));

        BusinessException error = assertThrows(BusinessException.class,
                () -> BusinessChecks.requirePresent(Optional.empty(), "missing"));
        assertEquals("missing", error.getMessage());
    }

    @Test
    void requiresAPresentOptionalWithACode() {
        BusinessException error = assertThrows(BusinessException.class,
                () -> BusinessChecks.requirePresent(Optional.empty(), "employeeId", "employee.missing"));

        assertEquals("employeeId: employee.missing", error.getMessage());
    }

    @Test
    void requiresAnEmptyOptional() throws BusinessException {
        BusinessChecks.requireEmpty(Optional.empty(), "already set");

        assertThrows(BusinessException.class,
                () -> BusinessChecks.requireEmpty(Optional.of(1), "already set"));
    }

    @Test
    void requiresANotBlankText() throws BusinessException {
        assertEquals("Ada", BusinessChecks.requireNotBlank("Ada", "blank"));

        assertThrows(BusinessException.class, () -> BusinessChecks.requireNotBlank(" ", "blank"));
        assertThrows(BusinessException.class, () -> BusinessChecks.requireNotBlank(null, "blank"));
    }

    @Test
    void requiresABlankText() throws BusinessException {
        BusinessChecks.requireBlank(" ", "not blank");

        assertThrows(BusinessException.class, () -> BusinessChecks.requireBlank("Ada", "not blank"));
    }

    @Test
    void requiresANotNullObject() throws BusinessException {
        assertEquals("value", BusinessChecks.requireNotNull("value", "null"));

        assertThrows(BusinessException.class, () -> BusinessChecks.requireNotNull(null, "null"));
    }

    @Test
    void requiresANullObject() throws BusinessException {
        BusinessChecks.requireNull(null, "not null");

        assertThrows(BusinessException.class, () -> BusinessChecks.requireNull("value", "not null"));
    }

    @Test
    void requiresANotEmptyList() throws BusinessException {
        assertEquals(List.of(1), BusinessChecks.requireNotEmpty(List.of(1), "empty"));

        assertThrows(BusinessException.class, () -> BusinessChecks.requireNotEmpty(List.of(), "empty"));
        assertThrows(BusinessException.class, () -> BusinessChecks.requireNotEmpty(null, "empty"));
    }

    @Test
    void requiresAnEmptyList() throws BusinessException {
        BusinessChecks.requireEmpty(List.of(), "not empty");

        assertThrows(BusinessException.class, () -> BusinessChecks.requireEmpty(List.of(1), "not empty"));
    }
}
