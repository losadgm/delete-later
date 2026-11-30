package ips103.app.service.pass.impl.command;

import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.pass.PassService.PassHistory;
import ips103.app.service.pass.impl.command.utils.PassChecks;

/** Inactive members may still inspect their own historical purchases. */
@RequiresPermission(Permission.VIEW_OWN_PASSES)
public record ListMyPasses(long memberId) implements Command<PassHistory>, RequiresSelf {
    @Override public Owner owner() { return Owner.fromMemberId(memberId); }

    @Override
    public PassHistory execute(UnitOfWork work) throws BusinessException {
        PassChecks.member(work, memberId);
        var passes = work.forPasses().findAllOf(memberId);
        var names = work.forFacilities().findAll().stream().collect(java.util.stream.Collectors.toMap(
                facility -> facility.getId(), facility -> facility.getName()));
        return new PassHistory(passes, passes.stream().mapToInt(pass -> pass.getUsesLeft()).sum(), names);
    }
}
