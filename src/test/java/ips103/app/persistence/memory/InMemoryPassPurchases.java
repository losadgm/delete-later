package ips103.app.persistence.memory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import ips103.app.domain.entity.PassPurchase;
import ips103.app.persistence.PassPurchases;
import ips103.app.persistence.exceptions.PersistenceException;

/** In-memory purchase snapshots, isolated from caller mutations. */
public final class InMemoryPassPurchases implements PassPurchases {
    private final Map<Long, PassPurchase> byId = new LinkedHashMap<>();
    private long nextId = 1;
    @Override
    public PassPurchase save(PassPurchase purchase) {
        if (findByRequestToken(purchase.getMemberId(), purchase.getRequestToken()).isPresent())
            throw new PersistenceException("Duplicate member purchase request token");
        purchase.setId(nextId++);
        byId.put(purchase.getId(), copy(purchase));
        return purchase;
    }
    @Override
    public Optional<PassPurchase> findById(long id) {
        return Optional.ofNullable(byId.get(id)).map(InMemoryPassPurchases::copy);
    }
    @Override
    public Optional<PassPurchase> findByRequestToken(long memberId, String token) {
        return byId.values().stream().filter(p -> p.getMemberId() == memberId && p.getRequestToken().equals(token))
                .findFirst().map(InMemoryPassPurchases::copy);
    }
    @Override
    public List<PassPurchase> findOfMember(long memberId) {
        return byId.values().stream().filter(p -> p.getMemberId() == memberId)
                .sorted(java.util.Comparator.comparing(PassPurchase::getPurchasedAt)
                        .thenComparingLong(PassPurchase::getId).reversed())
                .map(InMemoryPassPurchases::copy).toList();
    }
    Map<Long, PassPurchase> snapshot() {
        Map<Long, PassPurchase> copies = new LinkedHashMap<>();
        byId.forEach((id, purchase) -> copies.put(id, copy(purchase)));
        return copies;
    }
    void restore(Map<Long, PassPurchase> state) { byId.clear(); byId.putAll(state); }
    private static PassPurchase copy(PassPurchase p) {
        return new PassPurchase(p.getId(), p.getMemberId(), p.getPurchasedAt(), p.getSubtotalCents(),
                p.getVolumePercent(), p.getMemberPercent(), p.getFamilyPercent(), p.getTotalCents(),
                p.getPaymentMethod(), p.getRequestToken());
    }
}
