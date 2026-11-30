package ips103.app.service.user.impl;

import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.User;
import ips103.app.domain.value.EmployeeCriteria;
import ips103.app.service.CommandExecutor;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.user.UserService;
import ips103.app.service.user.impl.command.FindMoreUsers;
import ips103.app.service.user.impl.command.FindPrincipal;

/**
 * Service of the accounts: it lists them and finds what their person is to sign
 * in with them.
 */
public class UserServiceImpl implements UserService {

    private final CommandExecutor cx;

    /**
     * Creates the service.
     *
     * @param cx executor that runs the commands.
     */
    public UserServiceImpl(CommandExecutor cx) {
        this.cx = cx;
    }

    /** {@inheritDoc} */
    @Override
    public List<UserSummary> findMore(EmployeeCriteria criteria, Optional<User> after, int size)
            throws BusinessException {
        return cx.execute(new FindMoreUsers(criteria, after, size));
    }

    /** {@inheritDoc} */
    @Override
    public Principal principalOf(User user) throws BusinessException {
        return cx.execute(new FindPrincipal(user));
    }
}
