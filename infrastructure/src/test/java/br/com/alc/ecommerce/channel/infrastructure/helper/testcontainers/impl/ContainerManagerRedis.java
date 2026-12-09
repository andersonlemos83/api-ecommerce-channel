package br.com.alc.ecommerce.channel.infrastructure.helper.testcontainers.impl;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.GenericContainer;

public class ContainerManagerRedis extends AbstractContainerManager {

    private static final int REDIS_PORT = 6379;

    @Override
    protected GenericContainer<?> createContainer() {
        GenericContainer<?> container = new GenericContainer<>("redis:6.2.13-alpine");
        container.withExposedPorts(REDIS_PORT);
        return container;
    }

    @Override
    protected String createContainerName() {
        return "Redis";
    }

    @Override
    public void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", getInstance()::getHost);
        registry.add("spring.data.redis.port", () -> getInstance().getMappedPort(REDIS_PORT));
    }
}
