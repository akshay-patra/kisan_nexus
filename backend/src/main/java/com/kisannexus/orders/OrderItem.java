package com.kisannexus.orders;

import com.kisannexus.aggregation.Aggregation;
import com.kisannexus.common.enums.QualityGrade;
import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.products.Product;
import com.kisannexus.supply.SupplyListing;
import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(
    name = "order_items",
    indexes = {
        @Index(name = "idx_order_items_order_id", columnList = "order_id"),
        @Index(name = "idx_order_items_product_id", columnList = "product_id")
    }
)
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @ManyToOne(optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supply_listing_id")
    private SupplyListing supplyListing;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "aggregation_id")
    private Aggregation aggregation;

// Commented by agent, reason: Replaced Double quantity/pricePerUnit with BigDecimal quantity, unitPrice, lineTotal, and immutable product/grade snapshots
//     @Column(nullable = false)
//     private Double quantity;
// 
//     @Enumerated(EnumType.STRING)
//     @Column(nullable = false, length = 20)
//     private QuantityUnit unit;
// 
//     @Column(nullable = false)
//     private Double pricePerUnit;
// End commented by agent

    @Column(name = "product_name_snapshot", nullable = false, length = 150)
    private String productNameSnapshot;

    @Enumerated(EnumType.STRING)
    @Column(name = "quality_grade_snapshot", nullable = false, length = 20)
    private QualityGrade qualityGradeSnapshot;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuantityUnit unit;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "line_total", nullable = false, precision = 14, scale = 2)
    private BigDecimal lineTotal;

    public OrderItem() {
    }

    public Long getId() {
        return id;
    }

    public Order getOrder() {
        return order;
    }

    public void setOrder(Order order) {
        this.order = order;
    }

    public Product getProduct() {
        return product;
    }

    public void setProduct(Product product) {
        this.product = product;
    }

// Commented by agent, reason: Replaced Double quantity/pricePerUnit getters/setters with BigDecimal unitPrice, lineTotal, source links, and snapshots
//     public Double getQuantity() {
//         return quantity;
//     }
// 
//     public void setQuantity(Double quantity) {
//         this.quantity = quantity;
//     }
// 
//     public QuantityUnit getUnit() {
//         return unit;
//     }
// 
//     public void setUnit(QuantityUnit unit) {
//         this.unit = unit;
//     }
// 
//     public Double getPricePerUnit() {
//         return pricePerUnit;
//     }
// 
//     public void setPricePerUnit(Double pricePerUnit) {
//         this.pricePerUnit = pricePerUnit;
//     }
// End commented by agent

    public SupplyListing getSupplyListing() {
        return supplyListing;
    }

    public void setSupplyListing(SupplyListing supplyListing) {
        this.supplyListing = supplyListing;
    }

    public Aggregation getAggregation() {
        return aggregation;
    }

    public void setAggregation(Aggregation aggregation) {
        this.aggregation = aggregation;
    }

    public String getProductNameSnapshot() {
        return productNameSnapshot;
    }

    public void setProductNameSnapshot(String productNameSnapshot) {
        this.productNameSnapshot = productNameSnapshot;
    }

    public QualityGrade getQualityGradeSnapshot() {
        return qualityGradeSnapshot;
    }

    public void setQualityGradeSnapshot(QualityGrade qualityGradeSnapshot) {
        this.qualityGradeSnapshot = qualityGradeSnapshot;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public void setQuantity(BigDecimal quantity) {
        this.quantity = quantity;
    }

    public QuantityUnit getUnit() {
        return unit;
    }

    public void setUnit(QuantityUnit unit) {
        this.unit = unit;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }

    public void setLineTotal(BigDecimal lineTotal) {
        this.lineTotal = lineTotal;
    }
}
