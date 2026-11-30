package ips103.app.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

/**
 * Domain entity representing a person: the personal data shared by the roles a
 * person can hold, such as employee or member.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Person {

    /** What the NIF of an erased person starts with; the id of the person follows, so it stays unique. */
    public static final String ERASED_NIF_PREFIX = "ERASED-";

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
     * Optional second line of the address: empty when the person has no second
     * line.
     */
    @NonNull
    private String addressLine2 = "";

    /**
     * Returns the NIF an erased person keeps: it says nothing about them and stays
     * unique.
     *
     * @param id id of the person.
     * @return the NIF of the person once erased.
     */
    public static String erasedNif(long id) {
        assert id > 0 : "the id must be positive: " + id;
        return ERASED_NIF_PREFIX + id;
    }

    /**
     * Leaves on this person what an erasure keeps of them: a NIF that says nothing
     * and stays unique, and every other field empty.
     */
    public void erase() {
        nif = erasedNif(id);
        name = "";
        surname = "";
        email = "";
        addressLine1 = "";
        addressLine2 = "";
    }

    /** @return whether the personal data of this person were erased. */
    public boolean isErased() {
        return nif.startsWith(ERASED_NIF_PREFIX);
    }
}
