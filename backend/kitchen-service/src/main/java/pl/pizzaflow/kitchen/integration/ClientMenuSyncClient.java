package pl.pizzaflow.kitchen.integration;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class ClientMenuSyncClient {

    private static final Logger log = LoggerFactory.getLogger(ClientMenuSyncClient.class);

    private final RestClient clientServiceRestClient;

    public ClientMenuSyncClient(@Qualifier("clientServiceRestClient") RestClient clientServiceRestClient) {
        this.clientServiceRestClient = clientServiceRestClient;
    }

    public boolean syncAddonAvailability(Long addonId, boolean available, String bearerToken) {
        if (bearerToken == null || bearerToken.isBlank()) {
            return false;
        }
        try {
            if (addonId != null) {
                clientServiceRestClient.patch()
                        .uri("/api/client/menu/addons/{id}/availability", addonId)
                        .headers(headers -> headers.setBearerAuth(bearerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(Map.of("available", available))
                        .retrieve()
                        .toBodilessEntity();
            } else {
                clientServiceRestClient.post()
                        .uri("/api/client/menu/cache/refresh")
                        .headers(headers -> headers.setBearerAuth(bearerToken))
                        .retrieve()
                        .toBodilessEntity();
            }
            return true;
        } catch (RestClientException ex) {
            log.warn("Failed to synchronize menu availability with client-service: {}", ex.getMessage());
            return false;
        }
    }
}
