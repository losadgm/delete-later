package ips103.app.persistence;

import java.util.List;
import java.util.Optional;
import ips103.app.domain.entity.PassPurchase;

/** Purchase headers, saved in the same unit of work as their individual passes. */
public interface PassPurchases {
    /** Saves a new purchase and assigns its ID. */
    PassPurchase save(PassPurchase purchase);
    Optional<PassPurchase> findById(long id);
    Optional<PassPurchase> findByRequestToken(long memberId, String requestToken);

    /**
     * Finds the purchases of a member.
     *
     * @param memberId id of the member.
     * @return the purchases, the latest first, empty if there are none.
     */
    List<PassPurchase> findOfMember(long memberId);
}
