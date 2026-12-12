package com.trading.modal;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Asset {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private double quantity;
    private Double lockedQuantity = 0.0;
    private double buyPrice;

    public double getSafeLockedQuantity() {
        return lockedQuantity != null ? lockedQuantity : 0.0;
    }

    public double getAvailableQuantity() {
        return Math.max(0.0, quantity - getSafeLockedQuantity());
    }

    @ManyToOne
    private Coin coin;



    @ManyToOne
    private User user;


}