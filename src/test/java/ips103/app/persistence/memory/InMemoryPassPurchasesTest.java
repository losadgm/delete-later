package ips103.app.persistence.memory;

import static org.junit.jupiter.api.Assertions.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.Pass;
import ips103.app.domain.entity.PassPurchase;
import ips103.app.domain.value.MemberCategory;
import ips103.app.domain.value.PassPaymentMethod;

class InMemoryPassPurchasesTest {
    @Test
    void copiesAndRollbackPreservePurchasePricesAndTrustedEligibility() throws Exception {
        var work = new InMemoryUnitOfWork();
        var executor = new InMemoryCommandExecutor(work);
        Member member = new Member(0,0,0,0,"12345678Z","Ana","Lopez","ana@example.com","Street 1","",true,
                MemberCategory.CHILD, true);
        work.forMembers().save(member);
        PassPurchase purchase = new PassPurchase(0,member.getId(),LocalDateTime.of(2026,11,22,10,0),
                1800,20,50,5,684,PassPaymentMethod.CARD,"original");
        work.forPassPurchases().save(purchase);
        Pass pass = work.forPasses().save(new Pass(0,0,member.getId(),10,10,LocalDate.of(2026,11,22),purchase.getId(),342, 1L));
        purchase.setTotalCents(1);
        pass.setPaidCents(1);
        member.setCategory(MemberCategory.STANDARD);
        assertEquals(684,work.forPassPurchases().findById(purchase.getId()).orElseThrow().getTotalCents());
        assertEquals(342,work.forPasses().findById(pass.getId()).orElseThrow().getPaidCents());
        assertEquals(MemberCategory.CHILD,work.forMembers().findById(member.getId()).orElseThrow().getCategory());
        assertThrows(IllegalStateException.class, () -> executor.execute(u -> {
            work.forMembers().deactivate(member.getId());
            Pass changed = u.forPasses().findById(pass.getId()).orElseThrow();
            changed.spendUse();
            u.forPasses().update(changed);
            u.forPassPurchases().save(new PassPurchase(0,member.getId(),purchase.getPurchasedAt(),500,0,0,0,500,
                    PassPaymentMethod.CASH,"failed"));
            u.forPasses().save(new Pass(0,0,member.getId(),5,0,LocalDate.now(), null, null, 1L));
            throw new IllegalStateException("rollback");
        }));
        assertTrue(work.forMembers().findById(member.getId()).orElseThrow().isActive());
        assertTrue(work.forMembers().findById(member.getId()).orElseThrow().isFamilyEligible());
        assertEquals(10,work.forPasses().usesLeftOf(member.getId()));
        assertEquals(1,work.forPasses().findAllOf(member.getId()).size());
        assertTrue(work.forPassPurchases().findByRequestToken(member.getId(),"failed").isEmpty());
        assertEquals(684,work.forPassPurchases().findByRequestToken(member.getId(),"original").orElseThrow().getTotalCents());
    }
}
