package ips103.app.domain.entity;

import ips103.app.domain.validation.EmailPolicy;
import ips103.app.domain.validation.NifPolicy;
import ips103.app.domain.validation.ValidationResult;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

/**
 * Domain entity representing an employee.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Employee {
    private long id;
    private int version;
    @NonNull
    private String nif;
    @NonNull
    private String name;
    @NonNull
    private String surname;
    @NonNull
    private String email;
    @NonNull
    private String addressLine1;
    /**
     * Optional second line of the address: empty when the employee has no second
     * line.
     */
    private String addressLine2 = "";
    private long scheduleId;
    /** Optional team that the employee works with. */
    private Long workTeamId;
    /** Soft delete flag: {@code false} means the employee is de-registered. */
    private boolean active;
    /** Person whose personal data this employee carries. */
    private long personId;

    /** Version of the personal data, which are locked apart from the employee. */
    private int personVersion;

    /**
     * Returns the personal data of the employee as the person they belong to.
     *
     * @return the person of the employee, identified by its id and version.
     */
    public Person person() {
        return new Person(personId, personVersion, nif, name, surname, email, addressLine1, addressLine2);
    }

    /**
     * Copies the personal data of another employee onto this one, keeping its
     * identity, its version, its schedule, its team and its state.
     *
     * @param other employee to take the personal data from.
     */
    public void copyPersonalDataFrom(Employee other) {
        assert other != null : "the other employee cannot be null";
        this.nif = other.nif;
        this.name = other.name;
        this.surname = other.surname;
        this.email = other.email;
        this.addressLine1 = other.addressLine1;
        this.addressLine2 = other.addressLine2;
    }

    /**
     * Validates the employee attributes.
     *
     * @return the broken rules, empty if the employee is valid.
     */
    public ValidationResult validate() {
        ValidationResult result = ValidationResult.valid();
        result.addAll(NifPolicy.validate(nif));
        if (name == null || name.isBlank())
            result.add("name", "employee.name.required");
        if (surname == null || surname.isBlank())
            result.add("surname", "employee.surname.required");
        result.addAll(EmailPolicy.validate(email));
        if (addressLine1 == null || addressLine1.isBlank())
            result.add("addressLine1", "employee.addressLine1.required");
        return result;
    }

    /**
     * Validates that the employee can be de-registered.
     *
     * @return the broken rules, empty if the employee can be de-registered.
     */
    public ValidationResult validateDeactivation() {
        ValidationResult result = ValidationResult.valid();
        if (!active)
            result.add("active", "employee.active.alreadyInactive");
        return result;
    }
}
