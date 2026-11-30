package ips103.app.service.personaldata.impl.command;

import java.time.LocalDateTime;

import ips103.app.domain.entity.Person;
import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.value.PersonalDataRight;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.auth.session.Session;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.personaldata.impl.command.utils.Acting;
import ips103.app.service.personaldata.impl.command.utils.PersonalDataReader;
import ips103.app.service.personaldata.impl.export.DataPackage;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that packs everything the club holds about a person for the administrator
 * to hand over, on behalf of someone without an account or of a minor, and records
 * that it was done for them.
 */
@RequiresPermission(Permission.MANAGE_PERSONAL_DATA)
public final class ExportDataOf implements Command<byte[]> {
    private final String nif;
    private final Session session;
    private final LocalDateTime now;

    /**
     * Creates the command.
     *
     * @param nif     NIF of the person whose data are downloaded.
     * @param session session of the administrator who downloads them.
     * @param now     when.
     */
    public ExportDataOf(String nif, Session session, LocalDateTime now) {
        assert nif != null : "the NIF cannot be null, but empty";
        assert session != null && now != null : "the session and the time cannot be null";
        this.nif = nif;
        this.session = session;
        this.now = now;
    }

    /**
     * Finds the person by their NIF, records the download on their behalf and packs
     * their data, this download included.
     *
     * @param work operations available during the command.
     * @return the ZIP with one CSV per block.
     * @throws BusinessException if nobody has that NIF or the session holds nobody.
     */
    @Override
    public byte[] execute(UnitOfWork work) throws BusinessException {
        long actedBy = Acting.personOf(session);
        Person person = BusinessChecks.requirePresent(work.forPeople().findByNif(nif.trim()), "nif",
                "personaldata.person.notFound");
        work.forPersonalDataRequests()
                .save(PersonalDataRequest.done(person.getId(), PersonalDataRight.EXPORT, actedBy, now));
        return DataPackage.of(PersonalDataReader.read(work, person.getId()));
    }
}
