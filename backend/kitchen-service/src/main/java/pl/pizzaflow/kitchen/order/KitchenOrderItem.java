package pl.pizzaflow.kitchen.order;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "order_items")
public class KitchenOrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private KitchenOrder order;

    @Column(name = "menu_item_id", nullable = false)
    private Long menuItemId;

    @Column(name = "item_name", nullable = false, length = 160)
    private String itemName;

    @Column(name = "category", nullable = false, length = 32)
    private String category;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Column(name = "size", length = 32)
    private String size;

    @Column(name = "dough", length = 32)
    private String dough;

    @Column(name = "addons_description", length = 500)
    private String addonsDescription;

    @Column(name = "unit_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "line_total", nullable = false, precision = 10, scale = 2)
    private BigDecimal lineTotal;

    protected KitchenOrderItem() {
    }

    public KitchenOrderItem(
            Long menuItemId,
            String itemName,
            String category,
            int quantity,
            String size,
            String dough,
            String addonsDescription,
            BigDecimal unitPrice,
            BigDecimal lineTotal) {
        this.menuItemId = menuItemId;
        this.itemName = itemName;
        this.category = category;
        this.quantity = quantity;
        this.size = size;
        this.dough = dough;
        this.addonsDescription = addonsDescription;
        this.unitPrice = unitPrice;
        this.lineTotal = lineTotal;
    }

    void setOrder(KitchenOrder order) {
        this.order = order;
    }

    public Long getId() {
        return id;
    }

    public KitchenOrder getOrder() {
        return order;
    }

    public Long getMenuItemId() {
        return menuItemId;
    }

    public String getItemName() {
        return itemName;
    }

    public String getCategory() {
        return category;
    }

    public int getQuantity() {
        return quantity;
    }

    public String getSize() {
        return size;
    }

    public String getDough() {
        return dough;
    }

    public String getAddonsDescription() {
        return addonsDescription;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }
}
