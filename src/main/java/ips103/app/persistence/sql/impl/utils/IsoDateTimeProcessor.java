package ips103.app.persistence.sql.impl.utils;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.apache.commons.dbutils.BeanProcessor;

/**
 * Converts the text columns that store a {@link LocalDate} or a
 * {@link LocalDateTime} (stored as ISO text) into their Java type.
 */
public class IsoDateTimeProcessor extends BeanProcessor {
    @Override
    protected Object processColumn(ResultSet rs, int index, Class<?> propertyType) throws SQLException {
        if (propertyType.equals(LocalDate.class)) {
            String text = rs.getString(index);
            return text == null ? null : LocalDate.parse(text);
        }
        if (propertyType.equals(LocalDateTime.class)) {
            String text = rs.getString(index);
            return text == null ? null : LocalDateTime.parse(text);
        }
        return super.processColumn(rs, index, propertyType);
    }
}