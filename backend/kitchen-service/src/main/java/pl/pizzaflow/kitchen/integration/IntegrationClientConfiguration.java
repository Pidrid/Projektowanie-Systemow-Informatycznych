package pl.pizzaflow.kitchen.integration;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class IntegrationClientConfiguration {

    @Bean
    RestClient clientServiceRestClient(
            RestClient.Builder builder,
            @Value("${app.client-service.base-url:http://localhost:8081}") String baseUrl) {
        return builder.clone()
                .baseUrl(baseUrl)
                .requestFactory(timeoutFactory(Duration.ofSeconds(2), Duration.ofSeconds(3)))
                .build();
    }

    @Bean
    RestClient openRouteServiceRestClient(
            RestClient.Builder builder,
            @Value("${app.maps.ors-base-url:https://api.openrouteservice.org}") String baseUrl) {
        return builder.clone()
                .baseUrl(baseUrl)
                .defaultHeader("User-Agent", "PizzaFlow/0.1 (kitchen-service)")
                .requestFactory(timeoutFactory(Duration.ofSeconds(2), Duration.ofSeconds(2)))
                .build();
    }

    private static SimpleClientHttpRequestFactory timeoutFactory(Duration connectTimeout, Duration readTimeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);
        return factory;
    }
}
