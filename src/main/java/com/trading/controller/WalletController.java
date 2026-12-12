package com.trading.controller;

import com.trading.domain.OrderStatus;
import com.trading.domain.WalletTransactionType;
import com.trading.modal.*;
import com.trading.response.PaymentResponse;
import com.trading.service.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
public class WalletController {

    @Autowired
    private WalletService walleteService;

    @Autowired
    private UserService userService;


    @Autowired
    private OrderService orderService;

    @Autowired
    private WalletTransactionService walletTransactionService;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private NotificationService notificationService;


    @GetMapping("/api/wallet")
    public ResponseEntity<?> getUserWallet(@RequestHeader("Authorization") String jwt) throws Exception {
        User user = userService.findUserProfileByJwt(jwt);

        Wallet wallet = walleteService.getUserWallet(user);

        return new ResponseEntity<>(wallet, HttpStatus.OK);
    }

    @GetMapping("/api/wallet/transactions")
    public ResponseEntity<List<WalletTransaction>> getWalletTransaction(@RequestHeader("Authorization") String jwt) throws Exception {
        User user = userService.findUserProfileByJwt(jwt);

        Wallet wallet = walleteService.getUserWallet(user);

        List<WalletTransaction> transactions = walletTransactionService.getTransactions(wallet, null);

        return new ResponseEntity<>(transactions, HttpStatus.OK);
    }

    @PutMapping("/api/wallet/deposit/amount/{amount}")
    public ResponseEntity<PaymentResponse> depositMoney(@RequestHeader("Authorization") String jwt, @PathVariable Long amount) throws Exception {
        PaymentResponse res = new PaymentResponse();
        res.setPayment_url("Direct unverified deposits are disabled. Use /api/payment/{paymentMethod}/amount/{amount}.");
        return new ResponseEntity<>(res, HttpStatus.FORBIDDEN);
    }

    @PutMapping("/api/wallet/deposit")
    public ResponseEntity<Wallet> addMoneyToWallet(@RequestHeader("Authorization") String jwt, @RequestParam(name = "order_id") Long orderId, @RequestParam(name = "payment_id") String paymentId
    ) throws Exception {
        User user = userService.findUserProfileByJwt(jwt);
        Wallet wallet = walleteService.getUserWallet(user);

        PaymentOrder order = paymentService.getPaymentOrderById(orderId);
        if (!order.getUser().getId().equals(user.getId())) {
            return new ResponseEntity<>(HttpStatus.FORBIDDEN);
        }

        Boolean status = paymentService.ProccedPaymentOrder(order, paymentId);
        if (Boolean.TRUE.equals(status)) {
            wallet = walleteService.addBalanceToWallet(wallet, order.getAmount());
            notificationService.createNotification(
                    null,
                    user.getId(),
                    "DEPOSIT",
                    "Wallet Top-Up Successful",
                    "Added $" + order.getAmount() + " to your wallet.",
                    BigDecimal.valueOf(order.getAmount())
            );
        }

        return new ResponseEntity<>(wallet, HttpStatus.OK);
    }

    @PutMapping("/api/wallet/{walletId}/transfer")
    public ResponseEntity<Wallet> walletToWalletTransfer(@RequestHeader("Authorization") String jwt, @PathVariable Long walletId, @RequestBody WalletTransaction req
    ) throws Exception {
        User senderUser = userService.findUserProfileByJwt(jwt);

        Wallet reciverWallet = walleteService.findWalletById(walletId);

        Wallet wallet = walleteService.walletToWalletTransfer(senderUser, reciverWallet, req.getAmount());
        walletTransactionService.createTransaction(wallet, WalletTransactionType.WALLET_TRANSFER, reciverWallet.getId().toString(), req.getPurpose(), -req.getAmount());

        if (reciverWallet.getUser() != null) {
            notificationService.createNotification(
                    senderUser.getId(),
                    reciverWallet.getUser().getId(),
                    "WALLET_TRANSFER",
                    "Funds Received",
                    "You received $" + req.getAmount() + " from " + senderUser.getFullName()
                            + (req.getPurpose() != null && !req.getPurpose().isBlank() ? " (" + req.getPurpose() + ")" : ""),
                    BigDecimal.valueOf(req.getAmount())
            );
        }

        return new ResponseEntity<>(wallet, HttpStatus.OK);
    }


    @PutMapping("/api/wallet/order/{orderId}/pay")
    public ResponseEntity<Wallet> payOrderPayment(@PathVariable Long orderId, @RequestHeader("Authorization") String jwt) throws Exception {
        User user = userService.findUserProfileByJwt(jwt);
        Order order = orderService.getOrderById(orderId);
        if (!order.getUser().getId().equals(user.getId())) {
            return new ResponseEntity<>(HttpStatus.FORBIDDEN);
        }
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new IllegalStateException("Order has already been processed or cancelled.");
        }

        Wallet wallet = walleteService.payOrderPayment(order, user);
        return new ResponseEntity<>(wallet, HttpStatus.OK);
    }
}
