package com.trading.service;

import com.trading.domain.OrderExecutionType;
import com.trading.domain.OrderStatus;
import com.trading.domain.OrderType;
import com.trading.domain.WalletTransactionType;
import com.trading.modal.*;
import com.trading.repository.OrderItemRepository;
import com.trading.repository.OrderRepository;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class OrderServiceImplementation implements OrderService {
    private final OrderRepository orderRepository;
    private final AssetService assetService;

    @Autowired
    private WalletService walletService;

    @Autowired
    private OrderItemRepository orderItemRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    public OrderServiceImplementation(OrderRepository orderRepository, AssetService assetService) {
        this.orderRepository = orderRepository;
        this.assetService = assetService;
    }

    @Override
    @Transactional
    public Order createOrder(User user, OrderItem orderItem, OrderType orderType) {
        double price = orderItem.getCoin().getCurrentPrice() * orderItem.getQuantity();

        Order order = new Order();
        order.setUser(user);
        order.setOrderItem(orderItem);
        order.setOrderType(orderType);
        order.setExecutionType(OrderExecutionType.MARKET);
        order.setPrice(BigDecimal.valueOf(price));
        order.setTimestamp(LocalDateTime.now());
        order.setStatus(OrderStatus.PENDING);

        return orderRepository.save(order);
    }

    @Override
    public Order getOrderById(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
    }

    @Override
    public List<Order> getAllOrdersForUser(Long userId, String orderType, String assetSymbol) {
        List<Order> allUserOrders = orderRepository.findByUserIdOrderByTimestampDesc(userId);

        if (orderType != null && !orderType.isEmpty()) {
            OrderType type = OrderType.valueOf(orderType.toUpperCase());
            allUserOrders = allUserOrders.stream()
                    .filter(order -> order.getOrderType() == type)
                    .collect(Collectors.toList());
        }

        if (assetSymbol != null && !assetSymbol.isEmpty()) {
            allUserOrders = allUserOrders.stream()
                    .filter(order -> order.getOrderItem().getCoin().getSymbol().equalsIgnoreCase(assetSymbol))
                    .collect(Collectors.toList());
        }

        return allUserOrders;
    }

    @Override
    @Transactional
    public Order cancelOrder(Long orderId) throws Exception {
        Order order = getOrderById(orderId);

        if (order.getStatus() != OrderStatus.PENDING) {
            throw new IllegalStateException("Cannot cancel order, it is already processed or cancelled.");
        }

        if (order.getOrderType() == OrderType.BUY) {
            walletService.refundReservedFunds(order);
        } else if (order.getOrderType() == OrderType.SELL) {
            Asset asset = assetService.findAssetByUserIdAndCoinId(
                    order.getUser().getId(),
                    order.getOrderItem().getCoin().getId()
            );
            if (asset != null) {
                assetService.unlockAssetQuantity(asset.getId(), order.getOrderItem().getQuantity());
            }
        }

        order.setStatus(OrderStatus.CANCELLED);
        return orderRepository.save(order);
    }

    private OrderItem createOrderItem(Coin coin, double quantity, double buyPrice, double sellPrice) {
        OrderItem orderItem = new OrderItem();

        orderItem.setCoin(coin);
        orderItem.setQuantity(quantity);
        orderItem.setBuyPrice(buyPrice);
        orderItem.setSellPrice(sellPrice);

        return orderItemRepository.save(orderItem);
    }

    @Transactional
    public Order buyAsset(Coin coin, double quantity, User user) throws Exception {
        if (quantity <= 0) throw new Exception("quantity should be > 0");
        double buyPrice = coin.getCurrentPrice();

        OrderItem orderItem = createOrderItem(coin, quantity, buyPrice, 0);

        Order order = createOrder(user, orderItem, OrderType.BUY);
        orderItem.setOrder(order);

        walletService.payOrderPayment(order, user);

        order.setStatus(OrderStatus.SUCCESS);
        order.setOrderType(OrderType.BUY);
        order.setExecutionType(OrderExecutionType.MARKET);

        Order savedOrder = orderRepository.save(order);

        Asset oldAsset = assetService.findAssetByUserIdAndCoinId(
                order.getUser().getId(),
                order.getOrderItem().getCoin().getId()
        );

        if (oldAsset == null) {
            assetService.createAsset(user, orderItem.getCoin(), orderItem.getQuantity());
        } else {
            assetService.updateAsset(oldAsset.getId(), quantity);
        }

        notificationService.createNotification(
                null,
                user.getId(),
                "ORDER",
                "BUY Order Executed",
                "Bought " + quantity + " " + coin.getSymbol().toUpperCase() + " at $" + buyPrice,
                savedOrder.getPrice()
        );

        return savedOrder;
    }

    @Transactional
    public Order sellAsset(Coin coin, double quantity, User user) throws Exception {
        if (quantity <= 0) {
            throw new Exception("quantity should be > 0");
        }
        double sellPrice = coin.getCurrentPrice();

        Asset assetToSell = assetService.findAssetByUserIdAndCoinId(
                user.getId(),
                coin.getId()
        );

        if (assetToSell != null) {
            if (assetToSell.getAvailableQuantity() >= quantity) {
                OrderItem orderItem = createOrderItem(coin, quantity, assetToSell.getBuyPrice(), sellPrice);
                Order order = createOrder(user, orderItem, OrderType.SELL);
                orderItem.setOrder(order);

                walletService.payOrderPayment(order, user);
                order.setStatus(OrderStatus.SUCCESS);
                order.setExecutionType(OrderExecutionType.MARKET);
                Order savedOrder = orderRepository.save(order);

                Asset updatedAsset = assetService.updateAsset(assetToSell.getId(), -quantity);
                if (updatedAsset.getSafeLockedQuantity() <= 0 && updatedAsset.getQuantity() * coin.getCurrentPrice() <= 1) {
                    assetService.deleteAsset(updatedAsset.getId());
                }

                notificationService.createNotification(
                        null,
                        user.getId(),
                        "ORDER",
                        "SELL Order Executed",
                        "Sold " + quantity + " " + coin.getSymbol().toUpperCase() + " at $" + sellPrice,
                        savedOrder.getPrice()
                );

                return savedOrder;
            } else {
                throw new Exception("Insufficient available quantity to sell");
            }
        }

        throw new Exception("Asset not found for selling");
    }

    @Override
    @Transactional
    public Order processOrder(Coin coin, double quantity, OrderType orderType, User user) throws Exception {
        return processOrder(coin, quantity, orderType, OrderExecutionType.MARKET, null, user);
    }

    @Override
    @Transactional
    public Order processOrder(
            Coin coin,
            double quantity,
            OrderType orderType,
            OrderExecutionType executionType,
            BigDecimal targetPrice,
            User user
    ) throws Exception {
        OrderExecutionType effectiveType = executionType != null ? executionType : OrderExecutionType.MARKET;

        if (effectiveType == OrderExecutionType.MARKET) {
            if (orderType == OrderType.BUY) {
                return buyAsset(coin, quantity, user);
            } else if (orderType == OrderType.SELL) {
                return sellAsset(coin, quantity, user);
            } else {
                throw new Exception("Invalid order type");
            }
        }

        if (quantity <= 0) {
            throw new Exception("quantity should be > 0");
        }
        if (targetPrice == null || targetPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new Exception("Target price must be greater than 0 for Limit / Stop-Loss orders");
        }
        if (effectiveType == OrderExecutionType.STOP_LOSS && orderType != OrderType.SELL) {
            throw new Exception("Stop-Loss orders are only supported for SELL orders");
        }

        // If the live market price already satisfies the trigger condition, fill immediately
        if (isOrderTriggered(orderType, effectiveType, coin.getCurrentPrice(), targetPrice)) {
            Order filled = (orderType == OrderType.BUY)
                    ? buyAsset(coin, quantity, user)
                    : sellAsset(coin, quantity, user);
            filled.setExecutionType(effectiveType);
            filled.setTargetPrice(targetPrice);
            return orderRepository.save(filled);
        }

        // Otherwise reserve funds/assets and create a PENDING open order
        BigDecimal reservedTotal = targetPrice.multiply(BigDecimal.valueOf(quantity));

        if (orderType == OrderType.BUY) {
            OrderItem orderItem = createOrderItem(coin, quantity, targetPrice.doubleValue(), 0);
            Order order = new Order();
            order.setUser(user);
            order.setOrderItem(orderItem);
            order.setOrderType(OrderType.BUY);
            order.setExecutionType(effectiveType);
            order.setTargetPrice(targetPrice);
            order.setPrice(reservedTotal);
            order.setTimestamp(LocalDateTime.now());
            order.setStatus(OrderStatus.PENDING);

            orderItem.setOrder(order);
            Order savedOrder = orderRepository.save(order);
            walletService.reserveFundsForOrder(savedOrder, user);
            return savedOrder;
        } else if (orderType == OrderType.SELL) {
            Asset assetToSell = assetService.findAssetByUserIdAndCoinId(user.getId(), coin.getId());
            if (assetToSell == null || assetToSell.getAvailableQuantity() < quantity) {
                throw new Exception("Insufficient available asset quantity for this order");
            }

            assetService.lockAssetQuantity(assetToSell.getId(), quantity);
            OrderItem orderItem = createOrderItem(coin, quantity, assetToSell.getBuyPrice(), targetPrice.doubleValue());
            Order order = new Order();
            order.setUser(user);
            order.setOrderItem(orderItem);
            order.setOrderType(OrderType.SELL);
            order.setExecutionType(effectiveType);
            order.setTargetPrice(targetPrice);
            order.setPrice(reservedTotal);
            order.setTimestamp(LocalDateTime.now());
            order.setStatus(OrderStatus.PENDING);

            orderItem.setOrder(order);
            return orderRepository.save(order);
        } else {
            throw new Exception("Invalid order type");
        }
    }

    @Override
    public boolean isOrderTriggered(
            OrderType orderType,
            OrderExecutionType executionType,
            double livePrice,
            BigDecimal targetPrice
    ) {
        if (targetPrice == null || executionType == null || executionType == OrderExecutionType.MARKET) {
            return false;
        }
        double target = targetPrice.doubleValue();
        if (executionType == OrderExecutionType.LIMIT) {
            if (orderType == OrderType.BUY) {
                return livePrice <= target;
            }
            if (orderType == OrderType.SELL) {
                return livePrice >= target;
            }
        } else if (executionType == OrderExecutionType.STOP_LOSS) {
            if (orderType == OrderType.SELL) {
                return livePrice <= target;
            }
            if (orderType == OrderType.BUY) {
                return livePrice >= target;
            }
        }
        return false;
    }

    @Override
    @Transactional
    public Order executePendingOrder(Long orderId, double livePrice) throws Exception {
        Order order = getOrderById(orderId);
        if (order.getStatus() != OrderStatus.PENDING) {
            return order;
        }
        if (!isOrderTriggered(order.getOrderType(), order.getExecutionType(), livePrice, order.getTargetPrice())) {
            return order;
        }

        OrderItem orderItem = order.getOrderItem();
        double qty = orderItem.getQuantity();
        Coin coin = orderItem.getCoin();
        User user = order.getUser();
        BigDecimal actualTotal = BigDecimal.valueOf(livePrice).multiply(BigDecimal.valueOf(qty));

        if (order.getOrderType() == OrderType.BUY) {
            BigDecimal reservedTotal = order.getPrice();
            if (reservedTotal != null && actualTotal.compareTo(reservedTotal) < 0) {
                BigDecimal refund = reservedTotal.subtract(actualTotal);
                walletService.creditAmountToWallet(
                        user,
                        refund,
                        "PRICE IMPROVEMENT REFUND " + coin.getId(),
                        coin.getSymbol(),
                        WalletTransactionType.ADD_MONEY
                );
            }

            orderItem.setBuyPrice(livePrice);
            order.setPrice(actualTotal);
            order.setStatus(OrderStatus.SUCCESS);
            order.setTimestamp(LocalDateTime.now());
            Order savedOrder = orderRepository.save(order);

            Asset oldAsset = assetService.findAssetByUserIdAndCoinId(user.getId(), coin.getId());
            if (oldAsset == null) {
                Asset created = assetService.createAsset(user, coin, qty);
                created.setBuyPrice(livePrice);
            } else {
                assetService.updateAsset(oldAsset.getId(), qty);
            }

            notificationService.createNotification(
                    null,
                    user.getId(),
                    "ORDER",
                    order.getExecutionType() + " BUY Order Filled",
                    "Auto-filled BUY of " + qty + " " + coin.getSymbol().toUpperCase() + " at $" + livePrice,
                    actualTotal
            );

            return savedOrder;
        } else if (order.getOrderType() == OrderType.SELL) {
            Asset asset = assetService.findAssetByUserIdAndCoinId(user.getId(), coin.getId());
            if (asset == null || asset.getQuantity() < qty) {
                order.setStatus(OrderStatus.FAILED);
                return orderRepository.save(order);
            }

            walletService.creditAmountToWallet(
                    user,
                    actualTotal,
                    order.getExecutionType() + " SELL " + coin.getId(),
                    coin.getSymbol(),
                    WalletTransactionType.SELL_ASSET
            );
            assetService.consumeLockedAsset(asset.getId(), qty, livePrice);

            orderItem.setSellPrice(livePrice);
            order.setPrice(actualTotal);
            order.setStatus(OrderStatus.SUCCESS);
            order.setTimestamp(LocalDateTime.now());
            Order savedOrder = orderRepository.save(order);

            notificationService.createNotification(
                    null,
                    user.getId(),
                    "ORDER",
                    order.getExecutionType() + " SELL Order Filled",
                    "Auto-filled SELL of " + qty + " " + coin.getSymbol().toUpperCase() + " at $" + livePrice,
                    actualTotal
            );

            return savedOrder;
        }

        return order;
    }
}
