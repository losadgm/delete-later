package ips103.app.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

/**
 * Account of the application: the person it belongs to, the username it signs in
 * with and the role it holds.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class User {
    private long id;
    private int version;

    /** Person the account belongs to. */
    private long personId;

    /** Name the person signs in with, unique among the accounts. */
    @NonNull
    private String username;
    @NonNull
    private Role role;

    /**
     * Role a user can hold, from the members of the facilities to the operators
     * who run them.
     */
    public enum Role {
        /** Member who is not an operator. */
        MEMBER,
        /** Operator who does not administer the application. */
        OPERATOR,
        /** Operator who administers the application. */
        ADMIN
    }
}
