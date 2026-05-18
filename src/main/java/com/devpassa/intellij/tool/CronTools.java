package com.devpassa.intellij.tool;

import com.cronutils.descriptor.CronDescriptor;
import com.cronutils.model.Cron;
import com.cronutils.model.CronType;
import com.cronutils.model.definition.CronDefinition;
import com.cronutils.model.definition.CronDefinitionBuilder;
import com.cronutils.model.time.ExecutionTime;
import com.cronutils.parser.CronParser;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class CronTools {
    private static final DateTimeFormatter MANUAL = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private CronTools() {
    }

    public record NextRun(int index, ZonedDateTime time) {
    }

    public record Result(String description, List<NextRun> nextRuns) {
    }

    public static Result evaluate(String expression, CronType type, ZoneId zone, String baseTimeText, int count) {
        if (expression == null || expression.trim().isEmpty()) {
            throw new IllegalArgumentException("Enter a cron expression.");
        }
        if (count < 1 || count > 200) {
            throw new IllegalArgumentException("Count must be between 1 and 200.");
        }

        CronDefinition definition = CronDefinitionBuilder.instanceDefinitionFor(type);
        CronParser parser = new CronParser(definition);
        Cron cron = parser.parse(expression.trim());
        cron.validate();

        ZonedDateTime base = parseBaseTime(baseTimeText, zone);
        ExecutionTime executionTime = ExecutionTime.forCron(cron);

        List<NextRun> runs = new ArrayList<>();
        ZonedDateTime cursor = base;
        for (int i = 1; i <= count; i++) {
            Optional<ZonedDateTime> next = executionTime.nextExecution(cursor);
            if (next.isEmpty()) {
                break;
            }
            ZonedDateTime nextTime = next.get();
            runs.add(new NextRun(i, nextTime));
            // Move forward slightly to avoid returning the same instant repeatedly for some definitions.
            cursor = nextTime.plusNanos(1);
        }

        String description = describe(cron);
        return new Result(description, runs);
    }

    public static ZonedDateTime parseBaseTime(String baseTimeText, ZoneId zone) {
        if (zone == null) {
            zone = ZoneId.systemDefault();
        }

        String text = baseTimeText == null ? "" : baseTimeText.trim();
        if (text.isEmpty()) {
            return ZonedDateTime.ofInstant(Instant.now(), zone);
        }

        try {
            return LocalDateTime.parse(text, MANUAL).atZone(zone);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Base time must be yyyy-MM-dd HH:mm:ss.");
        }
    }

    public static String formatBaseTime(ZonedDateTime time) {
        return MANUAL.format(time);
    }

    private static String describe(Cron cron) {
        try {
            CronDescriptor descriptor = CronDescriptor.instance(Locale.getDefault());
            return descriptor.describe(cron);
        } catch (RuntimeException ignored) {
            return "";
        }
    }
}

