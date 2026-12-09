package br.com.alc.ecommerce.channel.core.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

public final class DateUtil {

    private static final DateTimeFormatter BR_DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private DateUtil() {
    }

    public static String formatBrDateTime(LocalDateTime dateTime) {
        return Optional.ofNullable(dateTime)
                .map(date -> date.format(BR_DATE_TIME_FORMATTER))
                .orElse(null);
    }
}
