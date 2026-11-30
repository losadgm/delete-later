package ips103.app.service.pass.impl.command;

import static ips103.app.service.utils.BusinessChecks.check;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import ips103.app.domain.entity.Pass;
import ips103.app.domain.entity.PassPurchase;
import ips103.app.domain.value.PassCart;
import ips103.app.domain.value.PassPaymentMethod;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.pass.PassService.PurchaseResult;
import ips103.app.service.pass.QuoteChangedException;
import ips103.app.service.pass.impl.command.utils.PassChecks;

/** One atomic simulated payment and bundle grant, with persisted retry identity. */
@RequiresPermission(Permission.PURCHASE_PASSES)
public record PurchasePasses(long memberId, long facilityId, PassCart cart, PassPaymentMethod method,
        int expectedTotalCents, String requestToken, Clock clock) implements Command<PurchaseResult>, RequiresSelf {
    @Override public Owner owner() { return Owner.fromMemberId(memberId); }

    @Override
    public PurchaseResult execute(UnitOfWork work) throws BusinessException {
        var member = PassChecks.member(work, memberId);
        PassChecks.cart(cart);
        check(method != null, "paymentMethod", "pass.payment.required");
        check(requestToken != null && !requestToken.isBlank(), "requestToken", "pass.request.required");

        var existing = work.forPassPurchases().findByRequestToken(memberId, requestToken);
        if (existing.isPresent()) {
            // A committed result remains retrievable after eligibility or activity changes.
            // Original uses (not remaining balance) identify the submitted cart.
            PassPurchase purchase = existing.get();
            List<Pass> passes = work.forPasses().findAllOf(memberId).stream()
                    .filter(pass -> Long.valueOf(purchase.getId()).equals(pass.getPurchaseId()))
                    .sorted(Comparator.comparingLong(Pass::getId)).toList();
            List<Integer> requested = new ArrayList<>();
            for (var line : cart.lines())
                for (int i = 0; i < line.quantity(); i++) requested.add(line.uses());
            check(purchase.getPaymentMethod() == method && purchase.getTotalCents() == expectedTotalCents
                    && requested.equals(passes.stream().map(Pass::getUsesBought).toList())
                    && passes.stream().allMatch(pass -> pass.getFacilityId() == facilityId),
                    "requestToken", "pass.request.conflict");
            return result(purchase, passes);
        }

        PassChecks.facility(work, facilityId);
        var quote = PassChecks.quote(member, cart);
        if (expectedTotalCents != quote.totalCents()) throw new QuoteChangedException(quote);
        LocalDateTime now = LocalDateTime.now(clock);
        PassPurchase purchase = work.forPassPurchases().save(new PassPurchase(0, memberId, now,
                quote.subtotalCents(), quote.volumeDiscount().percent(), quote.memberDiscount().percent(),
                quote.familyDiscount().percent(), quote.totalCents(), method, requestToken));
        List<Pass> passes = new ArrayList<>();
        for (var allocation : quote.passes()) {
            int uses = allocation.bundle().uses();
            passes.add(work.forPasses().save(new Pass(0, 0, memberId, uses, uses, now.toLocalDate(),
                    purchase.getId(), allocation.paidCents(), facilityId)));
        }
        return result(purchase, passes);
    }

    private static PurchaseResult result(PassPurchase purchase, List<Pass> passes) {
        return new PurchaseResult(purchase.getId(), purchase.getTotalCents(), passes.stream().map(Pass::getId).toList(),
                passes.stream().mapToInt(Pass::getUsesBought).sum());
    }
}
