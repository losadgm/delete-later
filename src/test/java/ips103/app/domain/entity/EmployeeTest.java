package ips103.app.domain.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import ips103.app.domain.validation.ValidationResult;

/**
 * Unit tests of the validation rules of the employee.
 */
class EmployeeTest {

    @Test
    void requiresTheFirstLineOfTheAddress() {
        Employee employee = employee();
        employee.setAddressLine1(" ");

        ValidationResult result = employee.validate();

        assertFalse(result.isValid());
        assertEquals(1, result.errors().size());
        assertEquals("addressLine1", result.errors().get(0).property());
        assertEquals("employee.addressLine1.required", result.errors().get(0).code());
    }

    @Test
    void acceptsAnEmployeeWithoutTheSecondLineOfTheAddress() {
        Employee employee = employee();
        employee.setAddressLine2("");

        assertTrue(employee.validate().isValid());
    }

    @Test
    void startsWithoutTheSecondLineOfTheAddress() {
        assertEquals("", new Employee().getAddressLine2());
    }

    private static Employee employee() {
        Employee employee = new Employee();
        employee.setNif("12345678Z");
        employee.setName("Ada");
        employee.setSurname("Lovelace");
        employee.setEmail("ada@example.com");
        employee.setAddressLine1("Baker Street 221B");
        return employee;
    }
}
