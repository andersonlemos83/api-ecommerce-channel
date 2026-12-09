package br.com.alc.ecommerce.channel.infrastructure.helper.util;

import br.com.alc.ecommerce.channel.core.domain.order.OrderRequest;
import br.com.alc.ecommerce.channel.infrastructure.dto.order.OrderRequestDto;
import br.com.alc.ecommerce.channel.infrastructure.persistence.document.OrderDocument;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.cfg.EnumFeature;
import tools.jackson.databind.cfg.JsonNodeFeature;
import tools.jackson.databind.json.JsonMapper;

import java.io.InputStream;
import java.util.TimeZone;

import static tools.jackson.databind.DeserializationFeature.*;

public final class ObjectMapperHelper {

    private static final JsonMapper objectMapper = JsonMapper.builder()
            .defaultTimeZone(TimeZone.getDefault())
            .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(EnumFeature.READ_ENUMS_USING_TO_STRING)
            .disable(EnumFeature.WRITE_ENUMS_USING_TO_STRING)
            .disable(JsonNodeFeature.STRIP_TRAILING_BIGDECIMAL_ZEROES)
            .disable(ACCEPT_FLOAT_AS_INT)
            .disable(FAIL_ON_UNKNOWN_PROPERTIES)
            .disable(FAIL_ON_MISSING_CREATOR_PROPERTIES)
            .enable(ACCEPT_EMPTY_STRING_AS_NULL_OBJECT)
            .enable(SerializationFeature.FAIL_ON_EMPTY_BEANS)
            .enable(USE_BIG_DECIMAL_FOR_FLOATS)
            .build();

    private ObjectMapperHelper() {
    }

    public static JsonMapper getInstance() {
        return objectMapper;
    }

    public static String generateJson(Object objeto) {
        try {
            return objectMapper.writeValueAsString(objeto);
        } catch (Exception _) {
            return "";
        }
    }

    public static JsonNode generateJsonNode(InputStream inputStream) {
        return objectMapper.readValue(inputStream, JsonNode.class);
    }

    public static OrderRequest generateOrderRequest(String json) {
        return objectMapper.readValue(json, OrderRequest.class);
    }

    public static OrderRequestDto generateOrderRequestDto(String json) {
        return objectMapper.readValue(json, OrderRequestDto.class);
    }

    public static OrderDocument generateOrderDocument(String json) {
        return objectMapper.readValue(json, OrderDocument.class);
    }
}
