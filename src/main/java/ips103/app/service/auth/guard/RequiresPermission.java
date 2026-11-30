package ips103.app.service.auth.guard;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import ips103.app.service.auth.permission.Permission;

/**
 * Permissions that let the user of the session run a command: holding any of
 * them is enough.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface RequiresPermission {

    /** @return the permissions that allow the command, any of them. */
    Permission[] value();
}
