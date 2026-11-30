package ips103.app.service.personaldata.impl.command;

import java.time.LocalDateTime;

import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.validation.personaldata.ErasurePolicy;
import ips103.app.domain.value.PersonalDataRight;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.auth.session.Session;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.personaldata.impl.command.utils.Acting;
import ips103.app.service.personaldata.impl.command.utils.Erasure;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that carries out an erasure a person asked for.
 */
@RequiresPermission(Permission.MANAGE_PERSONAL_DATA)
public final class CarryOutErasure implements Command<Boolean> {
    private final long requestId;
    private final Session session;
    private final LocalDateTime now;

    /**
     * Creates the command.
     *
     * @param requestId request of erasure to carry out.
     * @param session   session of the administrator who carries it out.
     * @param now       when.
     */
    public CarryOutErasure(long requestId, Session session, LocalDateTime now) {
        assert requestId > 0 : "request id must be positive: " + requestId;
        assert session != null && now != null : "the session and the time cannot be null";
        this.requestId = requestId;
        this.session = session;
        this.now = now;
    }

    /**
     * Checks the rules of carrying out an erasure and erases the person.
     *
     * @param work operations available during the command.
     * @return {@code true} once the person is erased.
     * @throws BusinessException if there is no such request of erasure, it is no
     *                           longer pending, the person still works at the club
     *                           or the session holds nobody.
     */
    @Override
    public Boolean execute(UnitOfWork work) throws BusinessException {
        long resolvedBy = Acting.personOf(session);
        PersonalDataRequest request = BusinessChecks.requirePresent(
                work.forPersonalDataRequests().findById(requestId)
                        .filter(found -> found.getKind() == PersonalDataRight.ERASE),
                "request", "personaldata.request.notFound");
        Erasure erasure = Erasure.of(work, request.getPersonId());
        BusinessChecks.check(ErasurePolicy.TO_CARRY_OUT.check(erasure.factsFor(request)));
        erasure.apply(work, request, resolvedBy, now);
        return true;
    }
}
