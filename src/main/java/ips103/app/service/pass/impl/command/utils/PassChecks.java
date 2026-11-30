package ips103.app.service.pass.impl.command.utils;

import static ips103.app.service.utils.BusinessChecks.check;
import static ips103.app.service.utils.BusinessChecks.requirePresent;

import ips103.app.domain.entity.Member;
import ips103.app.domain.validation.PassPricingPolicy;
import ips103.app.domain.value.PassCart;
import ips103.app.domain.value.PassEligibility;
import ips103.app.domain.value.PassQuote;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.exceptions.BusinessException;

/** Trusted member and cart checks shared by quote and purchase. */
public final class PassChecks {
    private PassChecks() { }

    public static Member member(UnitOfWork work, long memberId) throws BusinessException {
        return requirePresent(work.forMembers().findById(memberId), "memberId", "pass.member.notFound");
    }

    public static void cart(PassCart cart) throws BusinessException {
        check(cart != null, "cart", "pass.cart.required");
        check(cart.validate());
    }

    public static void facility(UnitOfWork work, long facilityId) throws BusinessException {
        check(facilityId > 0, "facilityId", "pass.facility.required");
        requirePresent(work.forFacilities().findById(facilityId), "facilityId", "pass.facility.notFound");
    }

    public static PassQuote quote(Member member, PassCart cart) throws BusinessException {
        check(member.isActive(), "memberId", "pass.member.inactive");
        cart(cart);
        return new PassPricingPolicy().quote(cart, new PassEligibility(member.getCategory(), member.isFamilyEligible()));
    }
}
