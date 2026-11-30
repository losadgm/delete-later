package ips103.app.persistence.memory;

import ips103.app.service.Command;
import ips103.app.service.CommandExecutor;
import ips103.app.service.exceptions.BusinessException;

/**
 * In-memory implementation of the {@link CommandExecutor} port: runs the
 * command against the in-memory unit of work and restores the previous state if
 * it fails.
 */
public final class InMemoryCommandExecutor implements CommandExecutor {
    private final InMemoryUnitOfWork work;

    /**
     * Creates the executor over the given in-memory data.
     *
     * @param work unit of work that holds the in-memory data.
     */
    public InMemoryCommandExecutor(InMemoryUnitOfWork work) {
        this.work = work;
    }

    /** {@inheritDoc} */
    @Override
    public <T> T execute(Command<T> command) throws BusinessException {
        InMemoryUnitOfWork.Snapshot snapshot = work.snapshot();
        try {
            return command.execute(work);
        } catch (BusinessException | RuntimeException e) {
            work.restore(snapshot);
            throw e;
        }
    }
}
