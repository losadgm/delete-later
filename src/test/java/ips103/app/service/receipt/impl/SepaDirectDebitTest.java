package ips103.app.service.receipt.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Receipt;

/** Tests of the direct debit file the bank receives. */
class SepaDirectDebitTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 2, 10, 0);

    @Test
    void collectsInTheNameOfTheClub() {
        String xml = SepaDirectDebit.write(List.of(receipt()), "Club & Co", NOW);

        assertTrue(xml.contains("<InitgPty><Nm>Club &amp; Co</Nm></InitgPty>"), xml);
        assertTrue(xml.contains("<Cdtr><Nm>Club &amp; Co</Nm></Cdtr>"), xml);
    }

    @Test
    void givesTheBankOnlyThePayerOfEachReceipt() {
        String xml = SepaDirectDebit.write(List.of(receipt()), "Club", NOW);

        assertTrue(xml.contains("<Dbtr><Nm>Ana Lopez</Nm></Dbtr>"), xml);
        assertEquals(-1, xml.indexOf("12345678Z"), xml);
    }

    private static Receipt receipt() {
        LocalDate start = LocalDate.of(2026, 11, 1);
        return new Receipt(1, 1, 7, "Ana Lopez", "12345678Z", "Swimming", 2500, start, start,
                start.plusMonths(1).minusDays(1), "November");
    }
}
