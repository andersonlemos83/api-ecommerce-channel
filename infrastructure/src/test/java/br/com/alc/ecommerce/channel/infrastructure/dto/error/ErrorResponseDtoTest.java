package br.com.alc.ecommerce.channel.infrastructure.dto.error;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@SuppressWarnings("java:S5786") // Public required for JUnit test suite
@ExtendWith(MockitoExtension.class)
public class ErrorResponseDtoTest {

    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    @Test
    void givenEnumNameHttpStatusWhenDeserializingErrorResponseDtoThenShouldReturnExpectedHttpStatus() {
        ErrorResponseDto dto = JSON_MAPPER.readValue("{\"httpStatus\":\"BAD_REQUEST\",\"message\":\"Erro\"}", ErrorResponseDto.class);
        assertEquals(HttpStatus.BAD_REQUEST, dto.getHttpStatus());
        assertEquals("Erro", dto.getMessage());
    }

    @Test
    void givenToStringHttpStatusWhenDeserializingErrorResponseDtoThenShouldReturnExpectedHttpStatus() {
        ErrorResponseDto dto = JSON_MAPPER.readValue("{\"httpStatus\":\"400 BAD_REQUEST\",\"message\":\"Erro\"}", ErrorResponseDto.class);
        assertEquals(HttpStatus.BAD_REQUEST, dto.getHttpStatus());
        assertEquals("Erro", dto.getMessage());
    }

    @Test
    void givenNullTokenWhenCallingHttpStatusDeserializerDirectlyThenShouldReturnNull() {
        try (var parser = JSON_MAPPER.createParser("null")) {
            parser.nextToken();
            assertNull(new ErrorResponseDto.HttpStatusDeserializer().deserialize(parser, null));
        }
    }

    @Test
    void givenNullHttpStatusWhenDeserializingErrorResponseDtoThenShouldReturnNullHttpStatus() {
        ErrorResponseDto dto = JSON_MAPPER.readValue("{\"httpStatus\":null,\"message\":\"Erro\"}", ErrorResponseDto.class);
        assertNull(dto.getHttpStatus());
        assertEquals("Erro", dto.getMessage());
    }
}
