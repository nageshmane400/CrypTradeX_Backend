package com.trading.service;

import com.trading.domain.OrderExecutionType;
import com.trading.domain.OrderType;
import com.trading.modal.Coin;
import com.trading.modal.Order;
import com.trading.modal.OrderItem;
import com.trading.modal.User;

import java.math.BigDecimal;
import java.util.List;

public interface OrderService {

    Order createOrder(User user, OrderItem orderItem, OrderType orderType);

    Order getOrderById(Long orderId);

    List<Order> getAllOrdersForUser(Long userId, String orderType,String assetSymbol);

    Order cancelOrder(Long orderId) throws Exception;

    Order processOrder(Coin coin, double quantity, OrderType orderType, User user) throws Exception;

    Order processOrder(Coin coin, double quantity, OrderType orderType, OrderExecutionType executionType, BigDecimal targetPrice, User user) throws Exception;

    boolean isOrderTriggered(OrderType orderType, OrderExecutionType executionType, double livePrice, BigDecimal targetPrice);

    Order executePendingOrder(Long orderId, double livePrice) throws Exception;
}
