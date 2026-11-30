package ips103.app.service.personaldata.impl;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.service.CommandExecutor;
import ips103.app.service.auth.session.Session;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.personaldata.PersonalDataRequestService;
import ips103.app.service.personaldata.impl.command.ApplyNifChange;
import ips103.app.service.personaldata.impl.command.CarryOutErasure;
import ips103.app.service.personaldata.impl.command.ExportDataOf;
import ips103.app.service.personaldata.impl.command.ListPendingRequests;
import ips103.app.service.personaldata.impl.command.ListRequestHistory;
import ips103.app.service.personaldata.impl.command.RegisterErasure;
import ips103.app.service.personaldata.impl.command.RejectNifChange;

/**
 * Service of the administrator over the requests people make about their data.
 */
public class PersonalDataRequestServiceImpl implements PersonalDataRequestService {
    private final CommandExecutor cx;
    private final Session session;
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param cx      executor that runs the commands.
     * @param session session of the administrator who acts.
     * @param clock   clock that tells when each request is handled.
     */
    public PersonalDataRequestServiceImpl(CommandExecutor cx, Session session, Clock clock) {
        assert cx != null && session != null && clock != null : "the dependencies cannot be null";
        this.cx = cx;
        this.session = session;
        this.clock = clock;
    }

    /** {@inheritDoc} */
    @Override
    public List<PendingRequest> pending() throws BusinessException {
        return cx.execute(new ListPendingRequests());
    }

    /** {@inheritDoc} */
    @Override
    public List<LoggedRequest> history() throws BusinessException {
        return cx.execute(new ListRequestHistory());
    }

    /** {@inheritDoc} */
    @Override
    public PersonalDataRequest registerErasure(String nif) throws BusinessException {
        return cx.execute(new RegisterErasure(nif, session, LocalDateTime.now(clock)));
    }

    /** {@inheritDoc} */
    @Override
    public byte[] exportFor(String nif) throws BusinessException {
        assert nif != null : "the NIF cannot be null, but empty";
        return cx.execute(new ExportDataOf(nif, session, LocalDateTime.now(clock)));
    }

    /** {@inheritDoc} */
    @Override
    public void carryOutErasure(long requestId) throws BusinessException {
        cx.execute(new CarryOutErasure(requestId, session, LocalDateTime.now(clock)));
    }

    /** {@inheritDoc} */
    @Override
    public void applyNifChange(long requestId) throws BusinessException {
        cx.execute(new ApplyNifChange(requestId, session, LocalDateTime.now(clock)));
    }

    /** {@inheritDoc} */
    @Override
    public void rejectNifChange(long requestId) throws BusinessException {
        cx.execute(new RejectNifChange(requestId, session, LocalDateTime.now(clock)));
    }
}
