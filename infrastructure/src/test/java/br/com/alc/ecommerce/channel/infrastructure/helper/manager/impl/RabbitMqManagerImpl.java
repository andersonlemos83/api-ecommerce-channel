package br.com.alc.ecommerce.channel.infrastructure.helper.manager.impl;

import br.com.alc.ecommerce.channel.infrastructure.helper.manager.RabbitMqManager;
import br.com.alc.ecommerce.channel.infrastructure.helper.util.ObjectMapperHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.aopalliance.intercept.MethodInterceptor;
import org.awaitility.Awaitility;
import org.springframework.amqp.UncategorizedAmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageListenerContainer;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static java.util.Comparator.naturalOrder;
import static org.springframework.amqp.core.MessageProperties.CONTENT_TYPE_JSON;

@Log4j2
@Component
@RequiredArgsConstructor
public class RabbitMqManagerImpl implements RabbitMqManager {

    private final RabbitListenerEndpointRegistry rabbitListenerEndpointRegistry;
    private final RabbitAdmin rabbitAdmin;
    private final RabbitTemplate rabbitTemplate;

    private final Set<SimpleMessageListenerContainer> instrumentedContainers = ConcurrentHashMap.newKeySet();
    private final AtomicInteger inFlightCount = new AtomicInteger(0);
    private final AtomicLong completedCount = new AtomicLong(0);

    private final MethodInterceptor listenerAdvice = invocation -> {
        inFlightCount.incrementAndGet();
        try {
            return invocation.proceed();
        } finally {
            inFlightCount.decrementAndGet();
            completedCount.incrementAndGet();
        }
    };

    public void disableAllListeners() {
        rabbitListenerEndpointRegistry.getListenerContainers().forEach(MessageListenerContainer::stop);
    }

    public void enableAllListeners() {
        rabbitListenerEndpointRegistry.getListenerContainers()
                .stream()
                .map(SimpleMessageListenerContainer.class::cast)
                .forEach(this::instrumentAndStart);
    }

    public void disableListener(final String queueName) {
        rabbitListenerEndpointRegistry.getListenerContainers()
                .stream()
                .map(SimpleMessageListenerContainer.class::cast)
                .filter(listener -> asList(listener.getQueueNames()).contains(queueName))
                .forEach(MessageListenerContainer::stop);
    }

    public void enableListener(final String queueName) {
        rabbitListenerEndpointRegistry.getListenerContainers()
                .stream()
                .map(SimpleMessageListenerContainer.class::cast)
                .filter(listener -> asList(listener.getQueueNames()).contains(queueName))
                .forEach(this::instrumentAndStart);
    }

    private void instrumentAndStart(SimpleMessageListenerContainer listener) {
        if (instrumentedContainers.add(listener)) {
            if (listener.isRunning()) {
                listener.stop();
            }
            listener.setAdviceChain(listenerAdvice);
        }
        listener.start();
    }

    public void clearQueues(final List<String> queueNames) {
        queueNames.forEach(this::clearQueue);
    }

    public void clearQueue(final String queueName) {
        if (queueExists(queueName)) {
            rabbitAdmin.purgeQueue(queueName);
        }
    }

    public List<String> getMessages(final String queueName) {
        try {
            if (!queueExists(queueName)) {
                return emptyList();
            }
            List<Message> mensagens = new ArrayList<>();
            Integer messageCount = getMessageCount(queueName);
            for (int i = 0; i < messageCount; i++) {
                Message message = rabbitTemplate.receive(queueName, 200L);
                if (message != null) {
                    mensagens.add(message);
                }
            }
            return mensagens.stream()
                    .map(gerarJsonMessageFunction())
                    .sorted(naturalOrder())
                    .toList();
        } catch (IllegalArgumentException | UncategorizedAmqpException exception) {
            log.error("Error getMessages: {}", exception.getMessage());
            return emptyList();
        }
    }

    public void sendMessage(String exchange, String queue, Object request) {
        try {
            final long completedBefore = completedCount.get();
            final String content = ObjectMapperHelper.getInstance().writeValueAsString(request);
            log.info("---> Sending to queue {}.{} - {}", exchange, queue, content);
            final Message message = MessageBuilder.withBody(content.getBytes(UTF_8)).setContentType(CONTENT_TYPE_JSON).build();
            rabbitTemplate.convertAndSend(exchange, queue, message);
            awaitListenerCompletion(queue, completedBefore);
        } catch (final Exception exception) {
            log.error("Error sendMessage: {}", exception.getMessage(), exception);
        }
    }

    public void sendMessage(String queue, Object request) {
        try {
            final long completedBefore = completedCount.get();
            final String content = ObjectMapperHelper.getInstance().writeValueAsString(request);
            log.info("---> Sending to queue {} - {}", queue, content);
            final Message message = MessageBuilder
                    .withBody(content.getBytes(UTF_8))
                    .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                    .build();
            rabbitTemplate.convertAndSend(queue, message);
            awaitListenerCompletion(queue, completedBefore);
        } catch (final Exception exception) {
            log.error("Error sendMessage: {}", exception.getMessage(), exception);
        }
    }

    private void awaitListenerCompletion(String queueName, long completedBefore) {
        boolean hasRunningListener = rabbitListenerEndpointRegistry.getListenerContainers()
                .stream()
                .map(SimpleMessageListenerContainer.class::cast)
                .anyMatch(listener -> listener.isRunning() && asList(listener.getQueueNames()).contains(queueName));
        if (!hasRunningListener) {
            return;
        }
        Awaitility.await()
                .atMost(Duration.ofSeconds(30))
                .pollInterval(Duration.ofMillis(50))
                .until(() -> completedCount.get() > completedBefore
                        && inFlightCount.get() == 0
                        && getMessageCount(queueName) == 0);
    }

    public Properties getQueueConfigurations(String queueName) {
        return rabbitAdmin.getQueueProperties(queueName);
    }

    public boolean queueExists(String queueName) {
        return getQueueConfigurations(queueName) != null;
    }

    public Integer getMessageCount(String queueName) {
        Properties properties = rabbitAdmin.getQueueProperties(queueName);
        if (properties == null || properties.get("QUEUE_MESSAGE_COUNT") == null) {
            return 0;
        }
        return ((Number) properties.get("QUEUE_MESSAGE_COUNT")).intValue();
    }

    private Function<Message, String> gerarJsonMessageFunction() {
        return message -> new String(message.getBody(), UTF_8);
    }
}
