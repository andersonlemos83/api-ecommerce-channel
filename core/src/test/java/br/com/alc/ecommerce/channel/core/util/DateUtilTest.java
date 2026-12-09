package br.com.alc.ecommerce.channel.core.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@SuppressWarnings("java:S5786") // Public required for JUnit test suite
@ExtendWith(MockitoExtension.class)
public class DateUtilTest {

    @Test
    void givenValidLocalDateTimeWhenFormattingBrDateTimeThenShouldReturnFormattedString() {
        LocalDateTime dateTime = LocalDateTime.of(2025, 1, 30, 13, 48, 0);
        assertEquals("30/01/2025 13:48:00", DateUtil.formatBrDateTime(dateTime));
    }

    @Test
    void givenNullLocalDateTimeWhenFormattingBrDateTimeThenShouldReturnNull() {
        assertNull(DateUtil.formatBrDateTime(null));
    }
}
