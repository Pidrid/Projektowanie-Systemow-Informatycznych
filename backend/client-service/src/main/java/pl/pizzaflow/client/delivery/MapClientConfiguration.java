package pl.pizzaflow.client.delivery;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class MapClientConfiguration {

    private static final Duration HTTP_TIMEOUT = Duration.ofSeconds(2);

    @Bean
    RestClient nominatimRestClient(
            RestClient.Builder builder,
            @Value("${app.maps.nominatim-base-url}") String baseUrl) {
        return builder.clone()
                .baseUrl(baseUrl)
                .defaultHeader("User-Agent", "PizzaFlow/0.1 (delivery address lookup)")
                .requestFactory(requestFactory())
                .build();
    }

    @Bean
    RestClient openRouteServiceRestClient(
            RestClient.Builder builder,
            @Value("${app.maps.ors-base-url}") String baseUrl) {
        return builder.clone()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory())
                .build();
    }

    private static JdkClientHttpRequestFactory requestFactory() {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(HTTP_TIMEOUT)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(HTTP_TIMEOUT);
        return requestFactory;
    }
}
