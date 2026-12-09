package br.com.alc.ecommerce.channel.core.exception;

import br.com.alc.ecommerce.channel.core.util.DateUtil;

import java.text.MessageFormat;
import java.time.LocalDateTime;

public final class PeriodInvalidException extends RuntimeException {

    private static final String PERIOD_MESSAGE_PATTERN = "O período de {0} até {1} é inválido.";

    public PeriodInvalidException(LocalDateTime from, LocalDateTime to) {
        super(buildMessage(from, to));
    }

    private static String buildMessage(LocalDateTime from, LocalDateTime to) {
        String fromFormatted = DateUtil.formatBrDateTime(from);
        String toFormatted = DateUtil.formatBrDateTime(to);
        return MessageFormat.format(PERIOD_MESSAGE_PATTERN, fromFormatted, toFormatted);
    }
}
