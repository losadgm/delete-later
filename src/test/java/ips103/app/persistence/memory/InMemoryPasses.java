package ips103.app.persistence.memory;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import ips103.app.domain.entity.Pass;
import ips103.app.persistence.Passes;
import ips103.app.service.exceptions.UnexpectedException;

/**
 * In-memory implementation of the {@link Passes} port.
 */
public final class InMemoryPasses implements Passes {
    private final Map<Long, Pass> byId = new LinkedHashMap<>();
    private long nextId = 1;

    /** {@inheritDoc} */
    @Override
    public Pass save(Pass pass) {
        pass.setId(nextId++);
        pass.setVersion(1);
        byId.put(pass.getId(), copy(pass));
        return pass;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Pass> findById(long id) {
        return Optional.ofNullable(byId.get(id)).map(InMemoryPasses::copy);
    }

    /** {@inheritDoc} */
    @Override
    public List<Pass> findAllOf(long memberId) {
        return byId.values().stream().filter(pass -> pass.getMemberId() == memberId)
                .sorted(Comparator.comparing(Pass::getPurchasedOn).thenComparingLong(Pass::getId).reversed())
                .map(InMemoryPasses::copy).toList();
    }

    @Override
    public List<Pass> findWithUsesOf(long memberId) {
        return byId.values().stream().filter(pass -> pass.getMemberId() == memberId && pass.hasUses())
                .sorted(Comparator.comparing(Pass::getPurchasedOn).thenComparingLong(Pass::getId))
                .map(InMemoryPasses::copy).toList();
    }

    /** {@inheritDoc} */
    @Override
    public List<Pass> findPurchasedBetween(LocalDate from, LocalDate to) {
        return byId.values().stream()
                .filter(pass -> !pass.getPurchasedOn().isBefore(from) && !pass.getPurchasedOn().isAfter(to))
                .sorted(Comparator.comparing(Pass::getPurchasedOn).thenComparingLong(Pass::getId))
                .map(InMemoryPasses::copy).toList();
    }

    /** {@inheritDoc} */
    @Override
    public int usesLeftOf(long memberId) {
        return byId.values().stream().filter(pass -> pass.getMemberId() == memberId).mapToInt(Pass::getUsesLeft)
                .sum();
    }

    @Override
    public List<Pass> findWithUsesOf(long memberId, long facilityId) {
        return findWithUsesOf(memberId).stream().filter(pass -> pass.getFacilityId() == facilityId).toList();
    }

    @Override
    public int usesLeftOf(long memberId, long facilityId) {
        return findWithUsesOf(memberId, facilityId).stream().mapToInt(Pass::getUsesLeft).sum();
    }

    /** {@inheritDoc} */
    @Override
    public void update(Pass pass) {
        Pass stored = byId.get(pass.getId());
        if (stored == null || stored.getVersion() != pass.getVersion())
            throw new UnexpectedException("Pass " + pass.getId() + " changed since it was read");
        pass.setVersion(pass.getVersion() + 1);
        stored.setUsesLeft(pass.getUsesLeft());
        stored.setVersion(pass.getVersion());
    }

    Map<Long, Pass> snapshot() {
        Map<Long, Pass> copies = new LinkedHashMap<>();
        byId.forEach((id, pass) -> copies.put(id, copy(pass)));
        return copies;
    }

    void restore(Map<Long, Pass> state) {
        byId.clear();
        byId.putAll(state);
    }

    private static Pass copy(Pass pass) {
        return new Pass(pass.getId(), pass.getVersion(), pass.getMemberId(), pass.getUsesBought(),
                pass.getUsesLeft(), pass.getPurchasedOn(), pass.getPurchaseId(), pass.getPaidCents(), pass.getFacilityId());
    }
}
