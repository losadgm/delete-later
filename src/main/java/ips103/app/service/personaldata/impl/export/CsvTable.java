package ips103.app.service.personaldata.impl.export;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * A table written as CSV that a spreadsheet opens as it is: UTF-8 with its mark,
 * fields between quotes separated by semicolons, dates in ISO 8601.
 */
public final class CsvTable {
    /** Tells a spreadsheet the text is UTF-8, so accents read right. */
    private static final String BYTE_ORDER_MARK = "﻿";
    private static final String SEPARATOR = ";";
    private static final String LINE_END = "\r\n";
    private static final String QUOTE = "\"";

    private final List<String> header;
    private final List<List<String>> rows = new ArrayList<>();

    /**
     * Creates a table with its columns.
     *
     * @param header names of the columns.
     */
    public CsvTable(String... header) {
        assert header != null && header.length > 0 : "a table has columns";
        this.header = List.of(header);
    }

    /**
     * Adds a row; an empty {@code Optional} or a {@code null} is an empty field.
     *
     * @param values one value per column.
     * @return this table.
     */
    public CsvTable row(Object... values) {
        assert values != null && values.length == header.size() : "one value per column";
        rows.add(Arrays.stream(values).map(CsvTable::cell).toList());
        return this;
    }

    /** @return the table as CSV. */
    public String text() {
        StringBuilder csv = new StringBuilder(BYTE_ORDER_MARK);
        line(csv, header);
        rows.forEach(row -> line(csv, row));
        return csv.toString();
    }

    private static void line(StringBuilder csv, List<String> fields) {
        csv.append(String.join(SEPARATOR, fields.stream().map(CsvTable::quoted).toList())).append(LINE_END);
    }

    private static String quoted(String field) {
        return QUOTE + field.replace(QUOTE, QUOTE + QUOTE) + QUOTE;
    }

    private static String cell(Object value) {
        if (value instanceof Optional<?> optional)
            return optional.map(CsvTable::cell).orElse("");
        return value == null ? "" : value.toString();
    }
}
