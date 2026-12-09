package br.com.alc.ecommerce.channel.infrastructure.cucumber.verifier;

import br.com.alc.ecommerce.channel.infrastructure.cucumber.datatable.context.DocumentDataTable;
import br.com.alc.ecommerce.channel.infrastructure.dto.order.OrderRequestDto;
import br.com.alc.ecommerce.channel.infrastructure.helper.repository.OrderRepositoryHelper;
import br.com.alc.ecommerce.channel.infrastructure.helper.util.ObjectMapperHelper;
import br.com.alc.ecommerce.channel.infrastructure.persistence.document.OrderDocument;
import lombok.AllArgsConstructor;
import org.awaitility.Awaitility;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import static java.util.Comparator.comparing;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Component
@AllArgsConstructor
public class OrderDocumentVerifier {

    private final OrderRepositoryHelper orderRepositoryHelper;

    public void verify(List<DocumentDataTable> documentDataTableList) {
        List<String> expecteds = documentDataTableList.stream()
                .map(DocumentDataTable::getJson)
                .map(ObjectMapperHelper::generateOrderDocument)
                .sorted(buildOrderDocumentComparator())
                .map(ObjectMapperHelper::generateJson)
                .toList();

        Awaitility.await()
                .atMost(Duration.ofSeconds(15))
                .pollInterval(Duration.ofMillis(100))
                .untilAsserted(() -> {
                    List<String> returneds = orderRepositoryHelper.findAll()
                            .stream()
                            .peek(orderDocument -> orderDocument.setId(null))
                            .sorted(buildOrderDocumentComparator())
                            .map(ObjectMapperHelper::generateJson)
                            .toList();

                    assertEquals(expecteds.size(), returneds.size(), "Should return the expected number of Orders.");

                    for (int i = 0; i < documentDataTableList.size(); i++) {
                        assertEquals(expecteds.get(i), returneds.get(i));
                    }
                });
    }

    private Comparator<OrderDocument> buildOrderDocumentComparator() {
        return comparing(document -> Optional.ofNullable(document).map(OrderDocument::getOrderRequest).map(OrderRequestDto::getOrderNumber).orElse(null));
    }
}
