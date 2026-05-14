package com.devpassa.intellij.tool;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class TimestampTools {
    private static final BigDecimal MILLIS_SWITCH_THRESHOLD = new BigDecimal("100000000000");
    private static final DateTimeFormatter DISPLAY_DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z");
    private static final DateTimeFormatter MANUAL_DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private TimestampTools() {
    }

    public record Row(String label, String value) {
    }

    public record Result(Instant instant, List<Row> rows) {
        public String asText() {
            StringBuilder builder = new StringBuilder();
            for (Row row : rows) {
                builder.append(row.label()).append(": ").append(row.value()).append('\n');
            }
            return builder.toString().trim();
        }
    }

    public static Result convert(String input, ZoneId selectedZone) {
        Instant instant = parse(input, selectedZone);
        ZoneId localZone = ZoneId.systemDefault();
        ZonedDateTime selected = instant.atZone(selectedZone);
        ZonedDateTime local = instant.atZone(localZone);
        long millis = instant.toEpochMilli();
        long seconds = Math.floorDiv(millis, 1000);
        List<Row> rows = new ArrayList<>();

        rows.add(new Row("Unix seconds", String.valueOf(seconds)));
        rows.add(new Row("Unix milliseconds", String.valueOf(millis)));
        rows.add(new Row("ISO UTC", instant.toString()));
        rows.add(new Row("UTC", DateTimeFormatter.RFC_1123_DATE_TIME.format(instant.atZone(ZoneId.of("UTC")))));
        rows.add(new Row("Selected timezone (" + selectedZone + ")", DISPLAY_DATE_TIME.format(selected)));
        rows.add(new Row("Selected date only", DateTimeFormatter.ISO_LOCAL_DATE.format(selected)));
        rows.add(new Row("Selected time only", DateTimeFormatter.ofPattern("HH:mm:ss z").format(selected)));
        rows.add(new Row("Local", DISPLAY_DATE_TIME.format(local)));
        rows.add(new Row("Local timezone", localZone.toString()));
        rows.add(new Row("Relative", formatRelative(Duration.between(Instant.now(), instant))));

        return new Result(instant, rows);
    }

    public static Instant parse(String input, ZoneId selectedZone) {
        String value = input == null ? "" : input.trim();

        if (value.isEmpty()) {
            return Instant.now();
        }

        if (value.matches("^-?\\d+(\\.\\d+)?$")) {
            BigDecimal number = new BigDecimal(value);
            BigDecimal millis = number.abs().compareTo(MILLIS_SWITCH_THRESHOLD) < 0
                    ? number.multiply(BigDecimal.valueOf(1000))
                    : number;

            return Instant.ofEpochMilli(millis.setScale(0, RoundingMode.DOWN).longValueExact());
        }

        return parseDateText(value, selectedZone);
    }

    public static Instant fromManualLocalDateTime(String value, ZoneId selectedZone) {
        try {
            return LocalDateTime.parse(value.trim(), MANUAL_DATE_TIME)
                    .atZone(selectedZone)
                    .toInstant();
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Use manual time format yyyy-MM-dd HH:mm:ss.");
        }
    }

    public static String manualText(Instant instant, ZoneId selectedZone) {
        return MANUAL_DATE_TIME.format(instant.atZone(selectedZone));
    }

    private static Instant parseDateText(String value, ZoneId selectedZone) {
        List<Parser> parsers = List.of(
                text -> Instant.parse(text),
                text -> OffsetDateTime.parse(text).toInstant(),
                text -> ZonedDateTime.parse(text).toInstant(),
                text -> ZonedDateTime.parse(text, DateTimeFormatter.RFC_1123_DATE_TIME.withLocale(Locale.US)).toInstant(),
                text -> LocalDateTime.parse(text, DateTimeFormatter.ISO_LOCAL_DATE_TIME).atZone(selectedZone).toInstant(),
                text -> LocalDateTime.parse(text, MANUAL_DATE_TIME).atZone(selectedZone).toInstant(),
                text -> LocalDate.parse(text, DateTimeFormatter.ISO_LOCAL_DATE).atStartOfDay(selectedZone).toInstant()
        );

        for (Parser parser : parsers) {
            try {
                return parser.parse(value);
            } catch (DateTimeParseException ignored) {
                // Try the next accepted timestamp shape.
            }
        }

        throw new IllegalArgumentException("Invalid timestamp or date string.");
    }

    private static String formatRelative(Duration duration) {
        long seconds = duration.getSeconds();
        long absSeconds = Math.abs(seconds);

        if (absSeconds < 1) {
            return "now";
        }

        Unit[] units = {
                new Unit("day", 86_400),
                new Unit("hour", 3_600),
                new Unit("minute", 60),
                new Unit("second", 1)
        };

        for (Unit unit : units) {
            if (absSeconds >= unit.seconds()) {
                long value = Math.round(absSeconds / (double) unit.seconds());
                String suffix = value == 1 ? unit.name() : unit.name() + "s";
                return seconds < 0 ? value + " " + suffix + " ago" : "in " + value + " " + suffix;
            }
        }

        return "now";
    }

    @FunctionalInterface
    private interface Parser {
        Instant parse(String text);
    }

    private record Unit(String name, long seconds) {
    }
}
