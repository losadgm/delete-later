package ips103.app.service.booking.impl.command;

import java.util.List;

import ips103.app.domain.entity.Facility;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;

/**
 * Command that lists the facilities a member can book.
 */
@RequiresPermission(Permission.BOOK_FACILITY)
public final class ListBookableFacilities implements Command<List<Facility>> {

    /**
     * Lists every facility.
     *
     * @param work operations available during the command.
     * @return the facilities.
     */
    @Override
    public List<Facility> execute(UnitOfWork work) {
        return work.forFacilities().findAll();
    }
}
