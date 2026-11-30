package ips103.app.service.pass;

import java.util.List;
import java.util.Map;

import ips103.app.domain.entity.Pass;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.value.PassCart;
import ips103.app.domain.value.PassPaymentMethod;
import ips103.app.domain.value.PassQuote;
import ips103.app.service.exceptions.BusinessException;

/** Own-pass use cases. The guard verifies memberId against the signed-in membership. */
public interface PassService {
    /** Lists purchase facilities under the member-accessible purchase permission. */
    List<Facility> listFacilities() throws BusinessException;

    /** Quotes a cart for an existing facility using stored eligibility and active membership. */
    PassQuote quote(long memberId, long facilityId, PassCart cart) throws BusinessException;

    /**
     * Atomically records simulated payment and issues passes. The displayed total
     * must match the recalculated charge. Reuse the token and request on uncertain
     * completion, including the same facility; use a new token only for a new purchase.
     */
    PurchaseResult purchase(long memberId, long facilityId, PassCart cart, PassPaymentMethod method,
            int expectedTotalCents, String requestToken) throws BusinessException;

    /** Complete newest-first history and remaining balance in one read transaction. */
    PassHistory myPasses(long memberId) throws BusinessException;

    record PurchaseResult(long purchaseId, int totalCents, List<Long> passIds, int totalUses) {
        public PurchaseResult { passIds = List.copyOf(passIds); }
    }

    record PassHistory(List<Pass> passes, int usesLeft, Map<Long, String> facilityNames) {
        public PassHistory { passes = List.copyOf(passes); facilityNames = Map.copyOf(facilityNames); }

        public int usesLeftAt(long facilityId) {
            return passes.stream().filter(pass -> pass.getFacilityId() == facilityId).mapToInt(Pass::getUsesLeft).sum();
        }
    }
}
