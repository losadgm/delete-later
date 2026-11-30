package ips103.app.service.pass.impl.command;

import java.util.List;
import ips103.app.domain.entity.Facility;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;

/** Purchase choices are available to members without staff ticket permissions. */
@RequiresPermission(Permission.PURCHASE_PASSES)
public final class ListPassFacilities implements Command<List<Facility>> {
    @Override
    public List<Facility> execute(UnitOfWork work) {
        return List.copyOf(work.forFacilities().findAll());
    }
}
