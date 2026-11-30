package ips103.app.service.ticket.impl.command;

import java.util.List;

import ips103.app.domain.entity.Facility;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;

/**
 * Command that lists the facilities.
 */
@RequiresPermission(Permission.LIST_FACILITIES)
public class ListFacilities implements Command<List<Facility>> {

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
