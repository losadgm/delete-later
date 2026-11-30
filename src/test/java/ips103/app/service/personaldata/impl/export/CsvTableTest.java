package ips103.app.service.personaldata.impl.export;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;

/** Tests of the CSV a spreadsheet opens as it is. */
class CsvTableTest {

    @Test
    void quotesEveryFieldAndDoublesTheQuotesInside() {
        String csv = new CsvTable("name", "note").row("Ana", "said \"hi\"; left").text();

        assertEquals("﻿\"name\";\"note\"\r\n\"Ana\";\"said \"\"hi\"\"; left\"\r\n", csv);
    }

    @Test
    void writesDatesInIsoAndAnEmptyOptionalAsAnEmptyField() {
        String csv = new CsvTable("day", "moment", "left").row(LocalDate.of(2026, 11, 2),
                LocalDateTime.of(2026, 11, 2, 9, 30), Optional.empty()).text();

        assertEquals("﻿\"day\";\"moment\";\"left\"\r\n\"2026-11-02\";\"2026-11-02T09:30\";\"\"\r\n", csv);
    }

    @Test
    void keepsTheAccentsOfTheText() {
        assertEquals("﻿\"name\"\r\n\"José Muñoz\"\r\n", new CsvTable("name").row("José Muñoz").text());
    }
}
