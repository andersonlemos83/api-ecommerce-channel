package br.com.alc.ecommerce.channel.infrastructure.helper.testcontainers.impl;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;

public class ContainerManagerMongoDB extends AbstractContainerManager {

    private static final int MONGO_PORT = 27017;

    @Override
    protected GenericContainer<?> createContainer() {
        return new MongoDBContainer(DockerImageName.parse("mongo:4.2.24"))
                .withStartupTimeout(Duration.ofSeconds(180))
                .withExposedPorts(MONGO_PORT);
    }

    @Override
    protected String createContainerName() {
        return "MongoDB";
    }

    @Override
    public void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.uri", () -> ((MongoDBContainer) getInstance()).getReplicaSetUrl("ecommerce_db"));
    }
}
