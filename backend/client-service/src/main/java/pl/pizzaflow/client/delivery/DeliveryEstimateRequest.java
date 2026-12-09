package pl.pizzaflow.client.delivery;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DeliveryEstimateRequest(
        @NotBlank @Size(max = 120) String street,
        @NotBlank @Size(max = 12) String houseNumber,
        @Size(max = 12) String apartmentNumber,
        @NotBlank @Pattern(regexp = "[0-9]{2}-[0-9]{3}") String postalCode,
        @NotBlank @Size(max = 80) String city) {
}
