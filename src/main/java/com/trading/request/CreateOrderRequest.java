package com.trading.request;

import com.trading.domain.OrderExecutionType;
import com.trading.domain.OrderType;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CreateOrderRequest {
    private String coinId;
    private double quantity;
    private OrderType orderType;
    private OrderExecutionType executionType = OrderExecutionType.MARKET;
    private BigDecimal targetPrice;
}
