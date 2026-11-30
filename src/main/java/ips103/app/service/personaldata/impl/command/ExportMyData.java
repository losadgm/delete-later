package ips103.app.service.personaldata.impl.command;

import java.time.LocalDateTime;

import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.value.PersonalDataRight;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.personaldata.impl.command.utils.PersonalDataReader;
import ips103.app.service.personaldata.impl.export.DataPackage;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that packs everything the club holds about a person for them to download,
 * and records that they did.
 */
@RequiresPermission(Permission.EXPORT_OWN_DATA)
public final class ExportMyData implements Command<byte[]>, RequiresSelf {
    private final long personId;
    private final LocalDateTime now;

    /**
     * Creates the command.
     *
     * @param personId person whose data are downloaded.
     * @param now      when.
     */
    public ExportMyData(long personId, LocalDateTime now) {
        assert personId > 0 : "person id must be positive: " + personId;
        assert now != null : "the time cannot be null";
        this.personId = personId;
        this.now = now;
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromPersonId(personId);
    }

    /**
     * Records the download and packs the data, this download included.
     *
     * @param work operations available during the command.
     * @return the ZIP with one CSV per block.
     * @throws BusinessException if there is no such person.
     */
    @Override
    public byte[] execute(UnitOfWork work) throws BusinessException {
        BusinessChecks.requirePresent(work.forPeople().findById(personId), "There is no person " + personId);
        work.forPersonalDataRequests()
                .save(PersonalDataRequest.done(personId, PersonalDataRight.EXPORT, personId, now));
        return DataPackage.of(PersonalDataReader.read(work, personId));
    }
}
