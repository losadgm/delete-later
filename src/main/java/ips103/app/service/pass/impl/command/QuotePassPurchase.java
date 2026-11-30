package ips103.app.service.pass.impl.command;

import ips103.app.domain.value.PassCart;
import ips103.app.domain.value.PassQuote;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.pass.impl.command.utils.PassChecks;

/** Quotes the signed-in member's own cart using trusted entitlement. */
@RequiresPermission(Permission.PURCHASE_PASSES)
public record QuotePassPurchase(long memberId, long facilityId, PassCart cart) implements Command<PassQuote>, RequiresSelf {
    @Override public Owner owner() { return Owner.fromMemberId(memberId); }

    @Override
    public PassQuote execute(UnitOfWork work) throws BusinessException {
        var member = PassChecks.member(work, memberId);
        PassChecks.facility(work, facilityId);
        return PassChecks.quote(member, cart);
    }
}
