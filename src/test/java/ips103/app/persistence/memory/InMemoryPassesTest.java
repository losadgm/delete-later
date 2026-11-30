package ips103.app.persistence.memory;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import ips103.app.domain.entity.Pass;

class InMemoryPassesTest {
    @Test
    void facilityBalancesAndFifoStayIsolatedAndCopiesRetainFacility() {
        var passes = new InMemoryPasses();
        Pass newer = passes.save(pass(1, 1, 5, LocalDate.of(2026, 11, 23)));
        Pass older = passes.save(pass(1, 1, 2, LocalDate.of(2020, 1, 1)));
        Pass tied = passes.save(pass(1, 1, 5, newer.getPurchasedOn()));
        passes.save(pass(1, 1, 0, newer.getPurchasedOn()));
        Pass pool = passes.save(pass(1, 2, 5, older.getPurchasedOn()));
        passes.save(pass(2, 2, 5, older.getPurchasedOn()));

        assertEquals(List.of(older, newer, tied), passes.findWithUsesOf(1, 1));
        assertEquals(List.of(pool), passes.findWithUsesOf(1, 2));
        assertEquals(12, passes.usesLeftOf(1, 1));
        assertEquals(5, passes.usesLeftOf(1, 2));
        assertEquals(17, passes.usesLeftOf(1));
        assertEquals(0, passes.usesLeftOf(1, 999));
        pool.setFacilityId(999);
        assertEquals(2, passes.findById(pool.getId()).orElseThrow().getFacilityId());
        var saved = passes.snapshot();
        Pass stored = passes.findById(pool.getId()).orElseThrow();
        stored.spendUse();
        passes.update(stored);
        assertEquals(4, passes.usesLeftOf(1, 2));
        passes.restore(saved);
        assertEquals(5, passes.usesLeftOf(1, 2));
    }

    private static Pass pass(long memberId, long facilityId, int left, LocalDate date) {
        return new Pass(0, 0, memberId, 5, left, date, null, null, facilityId);
    }
}
