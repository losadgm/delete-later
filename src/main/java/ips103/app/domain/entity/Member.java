package ips103.app.domain.entity;

import ips103.app.domain.value.MemberCategory;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

/**
 * Domain entity representing a member of the facilities, with the personal data
 * of the person who holds the membership.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Member {

    private long id;

    private int version;

    /** Person who holds the membership. */
    private long personId;

    /** Version of the personal data, which are locked apart from the membership. */
    private int personVersion;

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
     * Optional second line of the address: empty when the member has no second
     * line.
     */
    @NonNull
    private String addressLine2 = "";

    /** Whether the membership is in force: a member who is not active cannot book. */
    private boolean active = true;

    /** Trusted entitlement stored with the membership. */
    @NonNull
    private MemberCategory category = MemberCategory.STANDARD;
    private boolean familyEligible;

    /**
     * Returns the personal data of the member as the person they belong to.
     *
     * @return the person of the member, identified by its id and version.
     */
    public Person person() {
        return new Person(personId, personVersion, nif, name, surname, email, addressLine1, addressLine2);
    }
}
