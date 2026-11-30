package ips103.app.service.auth.guard;

import ips103.app.service.Command;
import ips103.app.service.CommandExecutor;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.BusinessException;

/**
 * Checks the permissions declared by the command and the subject it owns before
 * running it, like the proxy that applies the authorization rules in a
 * framework. A command that declares no permission and is not {@link Public}
 * is denied.
 */
public final class GuardedExecutor implements CommandExecutor {
    private final CommandExecutor delegate;
    private final Authorization authorization;

    /**
     * Creates the executor over another one.
     *
     * @param delegate      executor that runs the command.
     * @param authorization checker of the permissions and the subject of the
     *                      session.
     */
    public GuardedExecutor(CommandExecutor delegate, Authorization authorization) {
        assert delegate != null : "the executor cannot be null";
        assert authorization != null : "the authorization cannot be null";
        this.delegate = delegate;
        this.authorization = authorization;
    }

    /**
     * {@inheritDoc}
     *
     * @throws AccessDeniedException if the role of the session grants none of
     *                               the permissions of the command, the command
     *                               works with another subject, or it declares
     *                               no permission and is not public.
     */
    @Override
    public <T> T execute(Command<T> command) throws BusinessException {
        RequiresPermission required = command.getClass().getAnnotation(RequiresPermission.class);
        if (required != null)
            authorization.requireAny(required.value());
        else if (!command.getClass().isAnnotationPresent(Public.class))
            throw new AccessDeniedException(AccessDeniedException.Reason.UNDECLARED, "Command " + command.getClass().getName()
                    + " declares no permission");
        if (command instanceof RequiresSelf owned)
            authorization.requireSelf(owned.owner());
        return delegate.execute(command);
    }
}
