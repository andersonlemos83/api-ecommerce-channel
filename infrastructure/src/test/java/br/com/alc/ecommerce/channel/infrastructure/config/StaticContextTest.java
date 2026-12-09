package br.com.alc.ecommerce.channel.infrastructure.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SuppressWarnings("java:S5786") // Public required for JUnit test suite
@ExtendWith(MockitoExtension.class)
public class StaticContextTest {

    @Test
    void initializeStaticContext() {
        System.out.println("TimeZone Default: " + TimeZone.getDefault());
        TimeZone.setDefault(TimeZone.getTimeZone("America/Fortaleza"));
        System.out.println("TimeZone Atualizado: " + TimeZone.getDefault());

        assertEquals("America/Fortaleza", TimeZone.getDefault().getID());
    }
}