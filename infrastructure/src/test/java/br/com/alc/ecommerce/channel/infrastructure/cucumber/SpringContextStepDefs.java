package br.com.alc.ecommerce.channel.infrastructure.cucumber;

import br.com.alc.ecommerce.channel.infrastructure.EcommerceChannelInfrastructureApplication;
import br.com.alc.ecommerce.channel.infrastructure.config.EcommerceChannelInfrastructureConfig;
import br.com.alc.ecommerce.channel.infrastructure.config.GreenMailConfig;
import br.com.alc.ecommerce.channel.infrastructure.config.RabbitConfig;
import br.com.alc.ecommerce.channel.infrastructure.config.WireMockConfig;
import br.com.alc.ecommerce.channel.infrastructure.cucumber.stepdefs.StepDefs;
import br.com.alc.ecommerce.channel.infrastructure.helper.testcontainers.factory.impl.ContainerFactoryImpl;
import br.com.alc.ecommerce.channel.infrastructure.helper.util.ObjectMapperHelper;
import io.cucumber.java.*;
import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.Type;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

@ActiveProfiles("test")
@AutoConfigureWebTestClient
@CucumberContextConfiguration
@SpringBootTest(classes = EcommerceChannelInfrastructureApplication.class, webEnvironment = RANDOM_PORT)
@ContextConfiguration(classes = {EcommerceChannelInfrastructureApplication.class, EcommerceChannelInfrastructureConfig.class, RabbitConfig.class, WireMockConfig.class, GreenMailConfig.class})
public class SpringContextStepDefs extends StepDefs {

    @DynamicPropertySource
    static void containerProperties(DynamicPropertyRegistry registry) {
        var managers = new ContainerFactoryImpl().getInstances();
        var futures = managers.stream()
                .map(manager -> CompletableFuture.runAsync(manager::start))
                .toArray(CompletableFuture[]::new);
        CompletableFuture.allOf(futures).join();
        managers.forEach(manager -> manager.registerProperties(registry));
    }

    @DefaultParameterTransformer
    @DefaultDataTableEntryTransformer
    @DefaultDataTableCellTransformer
    public Object defaultTransformer(Object value, Type type) {
        final ObjectMapper objectMapper = ObjectMapperHelper.getInstance();
        final Object handledValue = handleEmptyValues(value);
        final JavaType javaType = objectMapper.constructType(type);
        return objectMapper.convertValue(handledValue, javaType);
    }

    private Object handleEmptyValues(Object value) {
        if (value instanceof Map<?, ?> rawMap) {
            Map<Object, Object> handledMap = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
                handledMap.put(entry.getKey(), handleEmptyValue(entry.getValue()));
            }
            return handledMap;
        }

        return handleEmptyValue(value);
    }

    private Object handleEmptyValue(Object o) {
        if (o instanceof String text && "<empty>".equalsIgnoreCase(text)) {
            return "";
        }
        return o;
    }

    @Before
    @Override
    public void initializeContext() throws Exception {
        super.initializeContext();
    }
}
