package br.com.alc.ecommerce.channel.infrastructure.cucumber.verifier;

import br.com.alc.ecommerce.channel.infrastructure.cucumber.datatable.messaging.MessagingDataTable;
import br.com.alc.ecommerce.channel.infrastructure.helper.fixture.JsonFixture;
import br.com.alc.ecommerce.channel.infrastructure.helper.manager.RabbitMqManager;
import lombok.AllArgsConstructor;
import org.awaitility.Awaitility;
import org.springframework.stereotype.Component;

import java.text.MessageFormat;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static java.util.stream.Collectors.joining;
import static org.junit.jupiter.api.Assertions.*;

@Component
@AllArgsConstructor
public class MessagingVerifier {

    private final RabbitMqManager rabbitMqManager;

    public void verify(List<MessagingDataTable> messagingDataTableList) {
        messagingDataTableList.forEach(this::verify);
    }

    public void verify(MessagingDataTable messagingDataTable) {
        String expectedJson = getExpectedJson(messagingDataTable);
        String errorMessage = MessageFormat.format("Expected message should be published in the queue {0}", messagingDataTable.getQueueName());
        assertNotNull(expectedJson, errorMessage);

        Awaitility.await()
                .atMost(Duration.ofSeconds(30))
                .pollInterval(Duration.ofMillis(100))
                .until(() -> rabbitMqManager.getMessageCount(messagingDataTable.getQueueName()) > 0);

        String returnedJson = getQueueJson(messagingDataTable);
        assertEquals(expectedJson, returnedJson, errorMessage);
    }

    public void verifyEmptyQueues(List<String> queues) {
        queues.forEach(this::verifyEmptyQueue);
    }

    public void verifyEmptyQueue(String queueName) {
        List<String> messages = rabbitMqManager.getMessages(queueName);
        String errorMessage = MessageFormat.format("No message should be published in the queue {0}", queueName);
        assertTrue(messages.isEmpty(), errorMessage);
    }

    public void verifyQuantityQueues(List<MessagingDataTable> messagingDataTableList) {
        messagingDataTableList.forEach(this::verifyQuantityQueue);
    }

    public void verifyQuantityQueue(MessagingDataTable expected) {
        String errorMessage = MessageFormat.format("Expected message should be published in the queue {0}", expected.getQueueName());
        Awaitility.await()
                .atMost(Duration.ofSeconds(30))
                .pollInterval(Duration.ofMillis(100))
                .untilAsserted(() -> {
                    Integer quantityReturned = rabbitMqManager.getMessageCount(expected.getQueueName());
                    assertEquals(expected.getQuantity(), quantityReturned, errorMessage);
                });
    }

    private String getExpectedJson(MessagingDataTable messagingDataTable) {
        return JsonFixture.oneJson(messagingDataTable);
    }

    private String getQueueJson(MessagingDataTable messagingDataTable) {
        List<String> messages = rabbitMqManager.getMessages(messagingDataTable.getQueueName());
        return Optional.ofNullable(messages)
                .filter(m -> !m.isEmpty())
                .map(m -> String.join("; ", m))
                .orElse(null);
    }
}
