package br.com.alc.ecommerce.channel.core.util;

import lombok.extern.log4j.Log4j2;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.cfg.EnumFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.HashMap;
import java.util.Map;
import java.util.TimeZone;

import static tools.jackson.databind.DeserializationFeature.*;

@Log4j2
public final class ObjectMapperUtil {

    private static final TypeReference<Map<String, Object>> MAP_TYPE_REFERENCE = new TypeReference<>() {
    };

    private static final JsonMapper objectMapper = JsonMapper.builder()
            .defaultTimeZone(TimeZone.getDefault())
            .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(EnumFeature.READ_ENUMS_USING_TO_STRING)
            .disable(EnumFeature.WRITE_ENUMS_USING_TO_STRING)
            .disable(ACCEPT_FLOAT_AS_INT)
            .disable(FAIL_ON_UNKNOWN_PROPERTIES)
            .disable(FAIL_ON_MISSING_CREATOR_PROPERTIES)
            .enable(ACCEPT_EMPTY_STRING_AS_NULL_OBJECT)
            .enable(SerializationFeature.FAIL_ON_EMPTY_BEANS)
            .build();

    private ObjectMapperUtil() {
    }

    public static ObjectMapper getInstance() {
        return objectMapper;
    }

    public static String generateJson(Object object) {
        try {
            return getInstance().writeValueAsString(object);
        } catch (Exception exception) {
            log.error(exception.getMessage(), exception);
            return object.toString();
        }
    }

    public static Map<String, Object> generateMap(String json) {
        try {
            return getInstance().readValue(json, MAP_TYPE_REFERENCE);
        } catch (Exception exception) {
            log.error(exception.getMessage(), exception);
            return new HashMap<>();
        }
    }
}
