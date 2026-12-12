package com.trading.service;

import com.trading.domain.OrderStatus;
import com.trading.modal.Order;
import com.trading.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Objects;

@Component
public class OrderMatchingScheduler {

    private static final Logger log = LoggerFactory.getLogger(OrderMatchingScheduler.class);

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private CoinService coinService;

    @Autowired
    private OrderService orderService;

    @Scheduled(fixedDelay = 30000)
    public void matchPendingOrders() {
        List<Order> pendingOrders = orderRepository.findByStatus(OrderStatus.PENDING);
        if (pendingOrders.isEmpty()) {
            return;
        }

        List<String> coinIds = pendingOrders.stream()
                .map(o -> o.getOrderItem() != null && o.getOrderItem().getCoin() != null
                        ? o.getOrderItem().getCoin().getId()
                        : null)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<String, Double> livePrices = coinService.getLivePrices(coinIds);
        if (livePrices.isEmpty()) {
            return;
        }

        for (Order order : pendingOrders) {
            try {
                if (order.getOrderItem() == null || order.getOrderItem().getCoin() == null) {
                    continue;
                }
                String coinId = order.getOrderItem().getCoin().getId();
                Double livePrice = livePrices.get(coinId);
                if (livePrice == null) {
                    continue;
                }
                if (orderService.isOrderTriggered(
                        order.getOrderType(),
                        order.getExecutionType(),
                        livePrice,
                        order.getTargetPrice()
                )) {
                    orderService.executePendingOrder(order.getId(), livePrice);
                    log.info("Auto-filled {} {} order {} for coin {} at live price ${}",
                            order.getExecutionType(), order.getOrderType(), order.getId(), coinId, livePrice);
                }
            } catch (Exception e) {
                log.error("Failed to process pending order {}: {}", order.getId(), e.getMessage());
            }
        }
    }
}
