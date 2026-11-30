package ips103.app.service.auth.guard;

import ips103.app.service.auth.owner.Owner;

/**
 * Command that works with the data of its own subject, which the guard checks
 * before running it.
 */
public interface RequiresSelf {

    /** @return the subject the command works with. */
    Owner owner();
}
