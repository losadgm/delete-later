package ips103.app.service.pool.impl.command;

import java.util.stream.Collectors;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.PoolMeasurement;
import ips103.app.domain.value.PoolParameter;

/** Stable report text, independent of the UI language and without decimal truncation. */
final class PoolWaterReport {
    private PoolWaterReport() { }

    static String summary(PoolMeasurement measurement) {
        String parameters = measurement.readings().concerningParameters().stream()
                .map(PoolWaterReport::name).collect(Collectors.joining(", "));
        return "Pool water measurement #" + measurement.id() + ": " + parameters + " outside acceptable ranges.";
    }

    static String details(PoolMeasurement measurement, Facility pool, Employee employee) {
        var report = new StringBuilder("Pool water measurement #").append(measurement.id())
                .append("\nPool: ").append(pool.getName()).append(" (#").append(pool.getId()).append(')')
                .append("\nEmployee: ").append(employee.getName()).append(' ').append(employee.getSurname())
                .append(" (#").append(measurement.employeeId()).append(')')
                .append("\nMeasured at: ").append(measurement.measuredAt());
        for (PoolParameter parameter : measurement.readings().concerningParameters()) {
            String unit = parameter == PoolParameter.PH ? "" : " ppm";
            report.append("\n").append(name(parameter)).append(": ")
                    .append(measurement.readings().valueOf(parameter).toString()).append(unit)
                    .append("; acceptable: ").append(range(parameter)).append(unit);
        }
        return report.toString();
    }

    private static String range(PoolParameter parameter) {
        String upper = (parameter.includesMaximum() ? "<= " : "< ") + parameter.acceptableMaximum().toString();
        if (parameter == PoolParameter.CYANURIC_ACID)
            return upper;
        return (parameter.includesMinimum() ? ">= " : "> ") + parameter.acceptableMinimum().toString()
                + " and " + upper;
    }

    private static String name(PoolParameter parameter) {
        return switch (parameter) {
            case PH -> "pH";
            case FREE_CHLORINE -> "Free chlorine";
            case ALKALINITY -> "Alkalinity";
            case CYANURIC_ACID -> "Cyanuric acid";
            case CALCIUM_HARDNESS -> "Calcium hardness";
        };
    }
}
