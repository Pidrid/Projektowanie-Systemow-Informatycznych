package pl.pizzaflow.client.menu;

import java.math.BigDecimal;
import java.util.Locale;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "coupons", schema = "client_schema")
public class Coupon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(name = "discount_percent", nullable = false)
    private int discountPercent;

    @Column(name = "minimum_amount", nullable = false, precision = 8, scale = 2)
    private BigDecimal minimumAmount;

    @Column(nullable = false)
    private boolean active;

    protected Coupon() {
    }

    public Coupon(String code, int discountPercent, BigDecimal minimumAmount, boolean active) {
        this.code = code.toUpperCase(Locale.ROOT);
        this.discountPercent = discountPercent;
        this.minimumAmount = minimumAmount;
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public int getDiscountPercent() {
        return discountPercent;
    }

    public BigDecimal getMinimumAmount() {
        return minimumAmount;
    }

    public boolean isActive() {
        return active;
    }
}
