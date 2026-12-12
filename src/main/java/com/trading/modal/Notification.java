package com.trading.modal;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "notifications")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long fromUserId;

    @Column(nullable = false)
    private Long toUserId;

    private String type;

    private String title;

    @Column(length = 500)
    private String message;

    private BigDecimal amount;

    @Column(name = "is_read")
    @JsonProperty("read")
    private boolean isRead = false;

    private LocalDateTime createdAt = LocalDateTime.now();
}
