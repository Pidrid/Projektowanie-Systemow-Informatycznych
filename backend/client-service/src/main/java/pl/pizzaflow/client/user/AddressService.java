package pl.pizzaflow.client.user;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import pl.pizzaflow.client.delivery.DeliveryEstimateRequest;
import pl.pizzaflow.client.delivery.DeliveryEstimateResponse;
import pl.pizzaflow.client.delivery.DeliveryEstimateService;

@Service
public class AddressService {

    private final AddressRepository addressRepository;
    private final UserRepository userRepository;
    private final DeliveryEstimateService deliveryEstimateService;

    public AddressService(
            AddressRepository addressRepository,
            UserRepository userRepository,
            DeliveryEstimateService deliveryEstimateService) {
        this.addressRepository = addressRepository;
        this.userRepository = userRepository;
        this.deliveryEstimateService = deliveryEstimateService;
    }

    @Transactional(readOnly = true)
    public List<AddressResponse> getAddresses(Long userId) {
        return addressRepository.findAllByUserIdOrderByIdDesc(userId).stream()
                .map(AddressResponse::from)
                .toList();
    }

    @Transactional
    public AddressResponse createAddress(Long userId, AddressRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nie znaleziono konta klienta"));
        DeliveryEstimateResponse estimate = deliveryEstimateService.estimate(new DeliveryEstimateRequest(
                request.street(),
                request.houseNumber(),
                request.apartmentNumber(),
                request.postalCode(),
                request.city()));
        Address address = new Address(
                request.street().trim(),
                request.houseNumber().trim(),
                request.apartmentNumber() == null ? null : request.apartmentNumber().trim(),
                request.postalCode().trim(),
                request.city().trim(),
                estimate.latitude(),
                estimate.longitude());
        user.addAddress(address);
        return AddressResponse.from(addressRepository.save(address));
    }
}
