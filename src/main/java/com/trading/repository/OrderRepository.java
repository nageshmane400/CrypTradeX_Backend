package com.trading.repository;

import com.trading.domain.OrderStatus;
import com.trading.modal.Order;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findByUserId(Long userId);
    List<Order> findByUserIdOrderByTimestampDesc(Long userId);
    List<Order> findByStatus(OrderStatus status);
}
