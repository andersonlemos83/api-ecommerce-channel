package br.com.alc.ecommerce.channel.infrastructure.configuration;

import br.com.alc.ecommerce.channel.infrastructure.client.EcommerceCheckoutClient;
import br.com.alc.ecommerce.channel.infrastructure.client.ViaCepClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class ClientConfiguration {

    @Bean
    public ViaCepClient viaCepClient(@Value("${client.via-cep.url}") String baseUrl) {
        return createClient(baseUrl, ViaCepClient.class);
    }

    @Bean
    public EcommerceCheckoutClient ecommerceCheckoutClient(@Value("${client.ecommerce-checkout.url}") String baseUrl) {
        return createClient(baseUrl, EcommerceCheckoutClient.class);
    }

    private <T> T createClient(String baseUrl, Class<T> clientClass) {
        var restClient = buildRestClient(baseUrl);
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build()
                .createClient(clientClass);
    }

    private RestClient buildRestClient(String baseUrl) {
        var httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(15))
                .build();
        var requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(15));
        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }
}
