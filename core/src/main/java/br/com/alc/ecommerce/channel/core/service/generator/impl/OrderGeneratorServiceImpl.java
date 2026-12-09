package br.com.alc.ecommerce.channel.core.service.generator.impl;

import br.com.alc.ecommerce.channel.core.domain.address.AddressResponse;
import br.com.alc.ecommerce.channel.core.domain.generator.OrderGeneratorRequest;
import br.com.alc.ecommerce.channel.core.domain.order.*;
import br.com.alc.ecommerce.channel.core.service.generator.OrderGeneratorService;
import br.com.alc.ecommerce.channel.core.service.watch.WatchService;
import lombok.AllArgsConstructor;
import lombok.extern.log4j.Log4j2;
import net.datafaker.Faker;
import org.apache.commons.lang3.StringUtils;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.random.RandomGenerator;

import static br.com.alc.ecommerce.channel.core.util.ObjectMapperUtil.generateJson;
import static java.math.BigDecimal.ZERO;
import static java.math.RoundingMode.HALF_EVEN;
import static java.util.Collections.emptyList;

@Log4j2
@AllArgsConstructor
public final class OrderGeneratorServiceImpl implements OrderGeneratorService {

    private static final RandomGenerator RANDOM_GENERATOR = RandomGenerator.of("SplittableRandom");
    private static final Faker FAKER = new Faker();
    private static final List<String> CHANNELS = List.of("WEB", "APP", "STR", "SLF");
    private static final DocumentType[] DOCUMENT_TYPES = DocumentType.values();
    private static final PaymentMethod[] PAYMENT_METHODS = PaymentMethod.values();

    private final WatchService watchService;

    @Override
    public OrderRequest execute(OrderGeneratorRequest orderGeneratorRequest, AddressResponse addressResponse) {
        log.info("Incoming into OrderGeneratorServiceImpl: {} - {}", generateJson(orderGeneratorRequest), generateJson(addressResponse));
        List<ShoppingCartItem> items = buildRandomItems();
        BigDecimal totalItemValue = sumValues(items, ShoppingCartItem::generateTotalItemValue);
        BigDecimal freightValue = buildRandomFreightValue(totalItemValue);
        BigDecimal totalValue = buildTotalValue(totalItemValue, freightValue);
        OrderRequest orderRequest = OrderRequest.builder()
                .channelCode(buildRandomChannelCode())
                .companyCode(buildRandomCompanyCode())
                .storeCode(buildRandomStoreCode())
                .pos(buildRandomPos())
                .orderNumber(orderGeneratorRequest.getOrderNumber())
                .totalValue(totalValue)
                .freightValue(freightValue)
                .customer(buildRandomCustomer(addressResponse))
                .items(items)
                .payments(buildRandomPayments(totalValue))
                .build();
        log.info("Outgoing from OrderGeneratorServiceImpl: {}", generateJson(orderRequest));
        return orderRequest;
    }

    private List<ShoppingCartItem> buildRandomItems() {
        return FAKER.collection(this::buildRandomItem).len(1, 10).generate();
    }

    private ShoppingCartItem buildRandomItem() {
        return ShoppingCartItem.builder()
                .code(buildRandomCode())
                .quantity(buildRandomQuantity())
                .value(buildRandomItemValue())
                .build();
    }

    private BigInteger buildRandomCode() {
        long randomCode = RANDOM_GENERATOR.nextLong(999999999);
        return BigInteger.valueOf(randomCode);
    }

    private Integer buildRandomQuantity() {
        return RANDOM_GENERATOR.nextInt(1, 10);
    }

    private BigDecimal buildRandomItemValue() {
        double randomValue = RANDOM_GENERATOR.nextDouble(1, 100);
        return BigDecimal.valueOf(randomValue).setScale(2, HALF_EVEN);
    }

    private <T> BigDecimal sumValues(List<T> items, Function<T, BigDecimal> mapper) {
        return Optional.ofNullable(items)
                .orElse(emptyList())
                .stream()
                .map(mapper)
                .reduce(ZERO, BigDecimal::add);
    }

    private BigDecimal buildRandomFreightValue(BigDecimal totalItemValue) {
        return totalItemValue.multiply(BigDecimal.valueOf(0.01)).setScale(2, HALF_EVEN);
    }

    private BigDecimal buildTotalValue(BigDecimal totalItemValue, BigDecimal freightValue) {
        return totalItemValue.add(freightValue);
    }

    private String buildRandomChannelCode() {
        return CHANNELS.get(RANDOM_GENERATOR.nextInt(CHANNELS.size()));
    }

    private String buildRandomCompanyCode() {
        return buildRandomPaddedCode();
    }

    private String buildRandomStoreCode() {
        return buildRandomPaddedCode();
    }

    private String buildRandomPaddedCode() {
        int randomCode = RANDOM_GENERATOR.nextInt(999);
        return StringUtils.leftPad(String.valueOf(randomCode), 3, '0');
    }

    private Integer buildRandomPos() {
        return RANDOM_GENERATOR.nextInt(999);
    }

    private Customer buildRandomCustomer(AddressResponse addressResponse) {
        DocumentType documentType = buildRandomDocumentType();
        String name = buildRandomName(documentType);
        return Customer.builder()
                .name(name)
                .document(buildRandomDocument(documentType))
                .documentType(documentType)
                .address(addressResponse.getStreet())
                .addressNumber(buildRandomAddressNumber())
                .addressComplement(addressResponse.getComplement())
                .neighborhood(addressResponse.getNeighborhood())
                .city(addressResponse.getCity())
                .state(addressResponse.getState())
                .country("Brasil")
                .zipCode(addressResponse.getZipCode())
                .phone(buildRandomPhone(addressResponse.getDdd()))
                .email(buildRandomEmail(name))
                .build();
    }

    private DocumentType buildRandomDocumentType() {
        return pickRandom(DOCUMENT_TYPES);
    }

    private String buildRandomName(DocumentType documentType) {
        return switch (documentType) {
            case CPF -> FAKER.name().fullName();
            case CNPJ -> FAKER.company().name();
        };
    }

    private String buildRandomDocument(DocumentType documentType) {
        return switch (documentType) {
            case CPF -> FAKER.cpf().valid();
            case CNPJ -> FAKER.cnpj().valid();
        };
    }

    private String buildRandomAddressNumber() {
        return buildRandomNumericString(999);
    }

    private String buildRandomPhone(String ddd) {
        int randomNumber = 10000000 + RANDOM_GENERATOR.nextInt(90000000);
        return String.format("(%d) %d%d-%04d", Integer.valueOf(ddd), 9, randomNumber / 10000, randomNumber % 10000);
    }

    private String buildRandomEmail(String name) {
        String[] nameParts = name.trim()
                .toLowerCase()
                .replace(".", "")
                .replace(",", "")
                .split("\\s+");
        String surnamePart = Optional.of(nameParts)
                .filter(parts -> parts.length > 1)
                .map(parts -> "." + parts[parts.length - 1])
                .orElse("");
        return nameParts[0] + surnamePart + "@gmail.com";
    }

    private List<Payment> buildRandomPayments(BigDecimal totalValue) {
        PaymentMethod paymentMethod = buildRandomPaymentMethod();
        Payment payment = Payment.builder()
                .paymentMethod(paymentMethod)
                .paymentDate(watchService.nowLocalDateTime())
                .authorizationCode(buildRandomAuthorizationCode())
                .cardNumber(buildRandomCardNumber(paymentMethod))
                .pixKey(buildRandomPixKey(paymentMethod))
                .value(totalValue)
                .build();
        return List.of(payment);
    }

    private PaymentMethod buildRandomPaymentMethod() {
        return pickRandom(PAYMENT_METHODS);
    }

    private String buildRandomAuthorizationCode() {
        return buildRandomNumericString(999999);
    }

    private <T> T pickRandom(T[] values) {
        return values[RANDOM_GENERATOR.nextInt(values.length)];
    }

    private String buildRandomNumericString(int bound) {
        return String.valueOf(RANDOM_GENERATOR.nextInt(bound));
    }

    private String buildRandomCardNumber(PaymentMethod paymentMethod) {
        return switch (paymentMethod) {
            case CREDIT, DEBIT -> {
                int randomPrefix = RANDOM_GENERATOR.nextInt(10000000, 99999999);
                int randomSuffix = RANDOM_GENERATOR.nextInt(10000000, 99999999);
                yield "" + randomPrefix + randomSuffix;
            }
            case CASH, PIX -> null;
        };
    }

    private String buildRandomPixKey(PaymentMethod paymentMethod) {
        return switch (paymentMethod) {
            case PIX -> UUID.randomUUID().toString();
            case CREDIT, DEBIT, CASH -> null;
        };
    }
}
