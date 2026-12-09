package br.com.alc.ecommerce.channel.infrastructure.cucumber.stepdefs.processordergeneration;

import br.com.alc.ecommerce.channel.core.service.generator.stub.OrderGeneratorServiceStub;
import br.com.alc.ecommerce.channel.infrastructure.cucumber.datatable.generator.OrderGeneratorRequestDataTable;
import br.com.alc.ecommerce.channel.infrastructure.cucumber.datatable.order.OrderRequestDataTable;
import br.com.alc.ecommerce.channel.infrastructure.cucumber.feature.ProcessOrderGenerationFeature;
import br.com.alc.ecommerce.channel.infrastructure.cucumber.stepdefs.StepDefs;
import io.cucumber.java.pt.Quando;
import lombok.AllArgsConstructor;

@AllArgsConstructor
public class ProcessOrderGenerationStepsDefs extends StepDefs {

    private final ProcessOrderGenerationFeature processOrderGenerationFeature;

    @Quando("^processar geracao pedido$")
    public void processarGeracaoPedido() {
        createOrderRequest();

        OrderGeneratorRequestDataTable orderGeneratorRequestDataTable = transitionDataTable.getOrderGeneratorRequestDataTable();
        processOrderGenerationFeature.execute(orderGeneratorRequestDataTable);
    }

    private void createOrderRequest() {
        OrderRequestDataTable orderRequestDataTable = transitionDataTable.buildOrderRequestDataTable();
        OrderGeneratorServiceStub.createOrderRequest(orderRequestDataTable);
    }
}
