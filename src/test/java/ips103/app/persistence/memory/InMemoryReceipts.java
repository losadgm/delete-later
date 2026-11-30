package ips103.app.persistence.memory;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ips103.app.domain.entity.Receipt;
import ips103.app.domain.value.Period;
import ips103.app.persistence.Receipts;

/**
 * In-memory implementation of the {@link Receipts} port, for running the
 * application without a database.
 */
public final class InMemoryReceipts implements Receipts {
    private static final int INITIAL_VERSION = 1;

    private final Map<Long, Receipt> byId = new LinkedHashMap<>();
    private long nextId = 1;

    /** {@inheritDoc} */
    @Override
    public Receipt save(Receipt receipt) {
        receipt.setId(nextId++);
        receipt.setVersion(INITIAL_VERSION);
        byId.put(receipt.getId(), copyOf(receipt));
        return receipt;
    }

    /** {@inheritDoc} */
    @Override
    public List<Receipt> findWithin(Period span) {
        return byId.values().stream()
                .filter(receipt -> !receipt.getPeriodStart().isBefore(span.start())
                        && !receipt.getPeriodEnd().isAfter(span.end()))
                .sorted(Comparator.comparing(Receipt::getPeriodStart).thenComparingLong(Receipt::getId))
                .map(InMemoryReceipts::copyOf).toList();
    }

    /** {@inheritDoc} */
    @Override
    public boolean exists(long memberId, Period period) {
        return byId.values().stream()
                .anyMatch(receipt -> receipt.getMemberId() == memberId
                        && receipt.getPeriodStart().equals(period.start())
                        && receipt.getPeriodEnd().equals(period.end()));
    }

    /** {@inheritDoc} */
    @Override
    public List<Receipt> findOfMember(long memberId) {
        return byId.values().stream().filter(receipt -> receipt.getMemberId() == memberId)
                .sorted(Comparator.comparing(Receipt::getPeriodStart).thenComparingLong(Receipt::getId).reversed())
                .map(InMemoryReceipts::copyOf).toList();
    }

    Map<Long, Receipt> snapshot() {
        return new LinkedHashMap<>(byId);
    }

    void restore(Map<Long, Receipt> state) {
        byId.clear();
        byId.putAll(state);
    }

    private static Receipt copyOf(Receipt receipt) {
        return new Receipt(receipt.getId(), receipt.getVersion(), receipt.getMemberId(), receipt.getMemberName(),
                receipt.getMemberNif(), receipt.getCourseFee(), receipt.getAmountCents(), receipt.getIssueDate(),
                receipt.getPeriodStart(), receipt.getPeriodEnd(), receipt.getDescription());
    }
}