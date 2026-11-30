package ips103.app.service.personaldata.impl;

import java.time.Clock;
import java.time.LocalDateTime;

import ips103.app.domain.entity.Person;
import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.service.CommandExecutor;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.personaldata.PersonalDataService;
import ips103.app.service.personaldata.impl.command.CorrectMyData;
import ips103.app.service.personaldata.impl.command.ExportMyData;
import ips103.app.service.personaldata.impl.command.FindPersonalData;
import ips103.app.service.personaldata.impl.command.RequestErasure;
import ips103.app.service.personaldata.impl.command.SetFindable;

/**
 * Service of the rights a person has over the data the club holds about them.
 */
public class PersonalDataServiceImpl implements PersonalDataService {
    private final CommandExecutor cx;
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param cx    executor that runs the commands.
     * @param clock clock that tells when each right is exercised.
     */
    public PersonalDataServiceImpl(CommandExecutor cx, Clock clock) {
        assert cx != null && clock != null : "the dependencies cannot be null";
        this.cx = cx;
        this.clock = clock;
    }

    /** {@inheritDoc} */
    @Override
    public PersonalData myData(long personId) throws BusinessException {
        return cx.execute(new FindPersonalData(personId, LocalDateTime.now(clock)));
    }

    /** {@inheritDoc} */
    @Override
    public PersonalDataRequest requestErasure(long personId, String confirmation) throws BusinessException {
        return cx.execute(new RequestErasure(personId, confirmation, LocalDateTime.now(clock)));
    }

    /** {@inheritDoc} */
    @Override
    public byte[] export(long personId) throws BusinessException {
        return cx.execute(new ExportMyData(personId, LocalDateTime.now(clock)));
    }

    /** {@inheritDoc} */
    @Override
    public void setFindable(long personId, boolean findable) throws BusinessException {
        cx.execute(new SetFindable(personId, findable, LocalDateTime.now(clock)));
    }

    /** {@inheritDoc} */
    @Override
    public Person correct(long personId, Correction correction) throws BusinessException {
        return cx.execute(new CorrectMyData(personId, correction, LocalDateTime.now(clock)));
    }
}
