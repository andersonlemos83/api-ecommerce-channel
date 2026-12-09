package br.com.alc.ecommerce.channel.infrastructure.helper.testcontainers.impl;

import lombok.SneakyThrows;
import lombok.extern.log4j.Log4j2;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.Container;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.utility.DockerImageName;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

@Log4j2
@SuppressWarnings("squid:S2925") // "Thread.sleep" should not be used in tests
public class ContainerManagerMongoDB extends AbstractContainerManager {

    private static final int MONGO_PORT = 27017;
    private static final int MAX_RETRIES = 50;

    private static final String[] PING_COMMAND = {"sh", "-c", "mongo --eval 'db.runCommand({ ping: 1 })' --quiet"};
    private static final String[] REPLICA_SET_COMMAND = {"sh", "-c", "mongo --username admin --password secret --authenticationDatabase admin --eval 'rs.initiate()' --quiet"};

    @Override
    protected GenericContainer<?> createContainer() {
        MongoDBContainer container = new MongoDBContainer(DockerImageName.parse("mongo:4.2.24"))
                .withEnv("MONGO_INITDB_ROOT_USERNAME", "admin")
                .withEnv("MONGO_INITDB_ROOT_PASSWORD", "secret")
                .withEnv("MONGO_INITDB_DATABASE", "ecommerce_db")
                .withCommand("--replSet", "rs0")
                .withStartupTimeout(Duration.ofSeconds(180))
                .withPrivilegedMode(true);
        container.withExposedPorts(MONGO_PORT);
        return container;
    }

    @Override
    protected String createContainerName() {
        return "MongoDB";
    }

    @Override
    public void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.uri", () -> String.format(
                "mongodb://admin:secret@%s:%d/ecommerce_db?authSource=admin&directConnection=true",
                getInstance().getHost(),
                getInstance().getMappedPort(MONGO_PORT)
        ));
    }

    @SneakyThrows
    @Override
    protected void executeInContainer() {
        waitForMongoDBReady();
        waitForReplicaSetReady();
    }

    private void waitForMongoDBReady() throws IOException, InterruptedException {
        int retries = 1;
        while (!isPingSuccessful() && retries <= MAX_RETRIES) {
            log.info("{} starting... {}/{}", createContainerName(), retries, MAX_RETRIES);
            TimeUnit.MILLISECONDS.sleep(250);
            retries++;
        }
    }

    private void waitForReplicaSetReady() throws IOException, InterruptedException {
        int retries = 1;
        while (!isReplicaSetSuccessful() && retries <= MAX_RETRIES) {
            log.info("Starting MongoDB replica set... {}/{}", retries, MAX_RETRIES);
            TimeUnit.MILLISECONDS.sleep(250);
            retries++;
        }
    }

    private boolean isPingSuccessful() throws IOException, InterruptedException {
        Container.ExecResult execResult = getInstance().execInContainer(PING_COMMAND);
        return execResult.getStdout().contains("\"ok\" : 1");
    }

    private boolean isReplicaSetSuccessful() throws IOException, InterruptedException {
        Container.ExecResult execResult = getInstance().execInContainer(REPLICA_SET_COMMAND);
        boolean successful = execResult.getStdout().contains("\"ok\" : 1")
                || execResult.getStdout().contains("already initialized")
                || execResult.getStderr().contains("already initialized");
        if (!successful) {
            log.info("MongoDB replica set was not initialized: {}", execResult.getStderr());
        }
        return successful;
    }
}
