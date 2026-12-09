package br.com.alc.ecommerce.channel.infrastructure.dto.error;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import org.springframework.http.HttpStatus;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.io.Serializable;

import static com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL;

@Data
@Builder
@ToString
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(NON_NULL)
public class ErrorResponseDto implements Serializable {

    @Schema(description = "Response HTTP status", example = "BAD_REQUEST")
    @JsonDeserialize(using = HttpStatusDeserializer.class)
    private HttpStatus httpStatus;

    @Schema(description = "Response error message", example = "O campo totalValue não foi informado.")
    private String message;

    static class HttpStatusDeserializer extends ValueDeserializer<HttpStatus> {
        @Override
        public HttpStatus deserialize(JsonParser parser, DeserializationContext context) {
            String value = parser.getValueAsString();
            if (value == null) {
                return null;
            }
            String name = value.contains(" ") ? value.substring(value.indexOf(' ') + 1) : value;
            return HttpStatus.valueOf(name);
        }
    }
}
