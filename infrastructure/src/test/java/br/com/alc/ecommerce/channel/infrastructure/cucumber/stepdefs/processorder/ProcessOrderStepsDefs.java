package br.com.alc.ecommerce.channel.infrastructure.cucumber.stepdefs.processorder;

import br.com.alc.ecommerce.channel.infrastructure.cucumber.datatable.order.OrderRequestDataTable;
import br.com.alc.ecommerce.channel.infrastructure.cucumber.feature.ProcessOrderFeature;
import br.com.alc.ecommerce.channel.infrastructure.cucumber.stepdefs.StepDefs;
import io.cucumber.java.pt.Quando;
import lombok.AllArgsConstructor;

@AllArgsConstructor
public class ProcessOrderStepsDefs extends StepDefs {

    private final ProcessOrderFeature processOrderFeature;

    @Quando("^processar pedido$")
    public void processarPedido() {
        OrderRequestDataTable orderRequestDataTable = transitionDataTable.buildOrderRequestDataTable();
        processOrderFeature.execute(orderRequestDataTable);
    }
}
