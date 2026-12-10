package pl.pizzaflow.client.order;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import pl.pizzaflow.client.cart.CartItemRequest;
import pl.pizzaflow.client.cart.CartService;
import pl.pizzaflow.client.cart.CartSummary;
import pl.pizzaflow.client.cart.CartValidationRequest;
import pl.pizzaflow.client.delivery.DeliveryEstimateRequest;
import pl.pizzaflow.client.delivery.DeliveryEstimateResponse;
import pl.pizzaflow.client.delivery.DeliveryEstimateService;
import pl.pizzaflow.client.menu.MenuCategory;
import pl.pizzaflow.client.order.KitchenServiceClient.DeliveryAddress;
import pl.pizzaflow.client.order.KitchenServiceClient.KitchenOrderLine;
import pl.pizzaflow.client.order.KitchenServiceClient.KitchenOrderRequest;
import pl.pizzaflow.client.user.User;
import pl.pizzaflow.client.user.UserRepository;

@Service
public class CustomerOrderService {

    private static final int FALLBACK_ROUTE_MINUTES = 12;

    private final CartService cartService;
    private final DeliveryEstimateService deliveryEstimateService;
    private final KitchenServiceClient kitchenServiceClient;
    private final UserRepository userRepository;

    public CustomerOrderService(
            CartService cartService,
            DeliveryEstimateService deliveryEstimateService,
            KitchenServiceClient kitchenServiceClient,
            UserRepository userRepository) {
        this.cartService = cartService;
        this.deliveryEstimateService = deliveryEstimateService;
        this.kitchenServiceClient = kitchenServiceClient;
        this.userRepository = userRepository;
    }

    public PlaceOrderResponse placeOrder(PlaceOrderRequest request, Jwt jwt) {
        User customer = resolveCustomer(jwt);
        if (customer == null && (isBlank(request.customerName()) || isBlank(request.customerPhone()))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Podaj imię i nazwisko oraz numer telefonu do zamówienia");
        }

        DeliveryEstimateRequest addressRequest = new DeliveryEstimateRequest(
                request.deliveryAddress().street(),
                request.deliveryAddress().houseNumber(),
                request.deliveryAddress().apartmentNumber(),
                request.deliveryAddress().postalCode(),
                request.deliveryAddress().city());
        DeliveryEstimateResponse delivery = deliveryEstimateService.estimate(addressRequest);
        CartSummary cart = cartService.validate(new CartValidationRequest(
                request.items(), request.couponCode(), delivery.zoneCode()));
        if (!cart.meetsMinimumOrder()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Koszyk nie spełnia minimalnej kwoty dla wybranej strefy dostawy");
        }

        int pizzaCount = cart.items().stream()
                .filter(line -> line.category() == MenuCategory.PIZZA)
                .mapToInt(line -> line.quantity())
                .sum();
        KitchenServiceClient.KitchenQueueEstimate kitchenEstimate =
                kitchenServiceClient.getQueueEstimate(pizzaCount, jwt == null ? null : jwt.getTokenValue());
        int routeMinutes = delivery.routeMinutes() == null
                ? FALLBACK_ROUTE_MINUTES
                : delivery.routeMinutes();
        int estimatedDeliveryMinutes = Math.addExact(kitchenEstimate.waitingMinutes(), routeMinutes);
        DeliveryAddress deliveryAddress = new DeliveryAddress(
                request.deliveryAddress().street().trim(),
                request.deliveryAddress().houseNumber().trim(),
                normalize(request.deliveryAddress().apartmentNumber()),
                request.deliveryAddress().postalCode().trim(),
                request.deliveryAddress().city().trim(),
                delivery.latitude(),
                delivery.longitude());
        List<KitchenOrderLine> orderLines = cart.items().stream()
                .map(KitchenOrderLine::from)
                .toList();
        KitchenOrderRequest kitchenRequest = new KitchenOrderRequest(
                customer == null ? null : customer.getId(),
                customer == null ? request.customerName().trim() : customer.getFullName(),
                customer == null ? normalize(request.customerEmail()) : customer.getEmail(),
                customer == null ? request.customerPhone().trim() : (customer.getPhone() != null ? customer.getPhone() : normalize(request.customerPhone())),
                deliveryAddress,
                delivery.zoneCode(),
                delivery.distanceKm(),
                routeMinutes,
                estimatedDeliveryMinutes,
                request.paymentMethod().name(),
                "UNPAID",
                cart.subtotal(),
                cart.discount(),
                cart.deliveryFee(),
                cart.total(),
                cart.couponCode(),
                normalize(request.customerNotes()),
                orderLines);
        KitchenServiceClient.KitchenOrderResponse order =
                kitchenServiceClient.createOrder(kitchenRequest, jwt == null ? null : jwt.getTokenValue());
        String orderNumber = order.orderNumber().startsWith("#")
                ? order.orderNumber()
                : "#" + order.orderNumber();
        int responseEta = order.estimatedDeliveryMinutes() == null
                ? estimatedDeliveryMinutes
                : order.estimatedDeliveryMinutes();
        String message = delivery.fallbackUsed()
                ? "Zamówienie przyjęte; adres wymaga ręcznego potwierdzenia przez pizzerię"
                : "Zamówienie przekazane do kuchni";
        return new PlaceOrderResponse(
                orderNumber,
                order.orderId(),
                order.status(),
                responseEta,
                cart.total(),
                delivery.zoneCode(),
                delivery.fallbackUsed(),
                message,
                order.trackingToken());
    }

    public List<OrderHistoryItem> getOrderHistory(Long customerId, String callerToken) {
        return kitchenServiceClient.getCustomerOrders(customerId, callerToken);
    }

    private User resolveCustomer(Jwt jwt) {
        if (jwt == null) {
            return null;
        }
        if (!"CUSTOMER".equals(jwt.getClaimAsString("role"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Składanie zamówień wymaga roli klienta");
        }
        try {
            Long userId = Long.valueOf(jwt.getSubject());
            return userRepository.findById(userId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Konto klienta nie istnieje"));
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Nieprawidłowy token klienta");
        }
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
