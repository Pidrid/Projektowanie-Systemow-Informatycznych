package pl.pizzaflow.client.user;

import java.math.BigDecimal;

public record AddressResponse(
        Long id,
        String street,
        String houseNumber,
        String apartmentNumber,
        String postalCode,
        String city,
        BigDecimal latitude,
        BigDecimal longitude) {

    public static AddressResponse from(Address address) {
        return new AddressResponse(
                address.getId(),
                address.getStreet(),
                address.getHouseNumber(),
                address.getApartmentNumber(),
                address.getPostalCode(),
                address.getCity(),
                address.getLatitude(),
                address.getLongitude());
    }
}
