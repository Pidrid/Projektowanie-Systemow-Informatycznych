package pl.pizzaflow.kitchen.security;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import pl.pizzaflow.kitchen.order.KitchenOrder;

@Component
public class AccessGuard {

    public boolean isServiceToken(Jwt jwt) {
        return jwt != null
                && "CLIENT_SERVICE".equals(jwt.getClaimAsString("role"))
                && "client-service".equals(jwt.getSubject())
                && "client-service".equals(jwt.getClaimAsString("service"));
    }

    public boolean isStaff(Jwt jwt) {
        if (jwt == null) {
            return false;
        }
        String role = jwt.getClaimAsString("role");
        return "COOK".equals(role) || "DISPATCHER".equals(role) || "COURIER".equals(role);
    }

    public Long requireCustomerSubject(Jwt jwt) {
        if (jwt == null || !"CUSTOMER".equals(jwt.getClaimAsString("role"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Customer role is required");
        }
        try {
            return Long.valueOf(jwt.getSubject());
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid customer subject");
        }
    }

    public Long requireStaffSubject(Jwt jwt) {
        if (!isStaff(jwt)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Staff role is required");
        }
        try {
            return Long.valueOf(jwt.getSubject());
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid staff subject");
        }
    }

    public void assertCanAccessOrder(KitchenOrder order, Jwt jwt, String trackingToken) {
        if (trackingToken != null && !trackingToken.isBlank() && trackingToken.equals(order.getTrackingToken())) {
            return;
        }
        if (jwt == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required to view this order");
        }
        if (isStaff(jwt) || isServiceToken(jwt)) {
            return;
        }
        if ("CUSTOMER".equals(jwt.getClaimAsString("role"))) {
            Long subjectId = requireCustomerSubject(jwt);
            if (order.getCustomerId() != null && order.getCustomerId().equals(subjectId)) {
                return;
            }
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not allowed to access this order");
    }
}
