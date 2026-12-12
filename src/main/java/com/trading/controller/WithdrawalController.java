package com.trading.controller;

import com.trading.domain.WalletTransactionType;
import com.trading.modal.User;
import com.trading.modal.Wallet;
import com.trading.modal.WalletTransaction;
import com.trading.modal.Withdrawal;
import com.trading.service.NotificationService;
import com.trading.service.UserService;
import com.trading.service.WalletService;
import com.trading.service.WalletTransactionService;
import com.trading.service.WithdrawalService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
public class WithdrawalController {

    @Autowired
    private WithdrawalService withdrawalService;

    @Autowired
    private WalletService walletService;

    @Autowired
    private UserService userService;

    @Autowired
    private WalletTransactionService walletTransactionService;

    @Autowired
    private NotificationService notificationService;

    @PostMapping("/api/withdrawal/{amount}")
    @Transactional
    public ResponseEntity<?> withdrawalRequest(
            @PathVariable Long amount,
            @RequestHeader("Authorization")String jwt) throws Exception {
        if (amount == null || amount <= 0) {
            return new ResponseEntity<>("Withdrawal amount must be greater than 0", HttpStatus.BAD_REQUEST);
        }
        User user=userService.findUserProfileByJwt(jwt);
        Wallet userWallet=walletService.getUserWallet(user);

        walletService.addBalanceToWallet(userWallet, -amount);
        Withdrawal withdrawal=withdrawalService.requestWithdrawal(amount,user);

        walletTransactionService.createTransaction(
                userWallet,
                WalletTransactionType.WITHDRAWAL,null,
                "bank account withdrawal",
                -withdrawal.getAmount()
        );

        return new ResponseEntity<>(withdrawal, HttpStatus.OK);
    }

    @PatchMapping("/api/admin/withdrawal/{id}/proceed/{accept}")
    @Transactional
    public ResponseEntity<?> proceedWithdrawal(
            @PathVariable Long id,
            @PathVariable boolean accept,
            @RequestHeader("Authorization")String jwt) throws Exception {
        User admin = userService.findUserProfileByJwt(jwt);

        Withdrawal withdrawal=withdrawalService.procedWithdrawal(id,accept);

        if(!accept){
            Wallet requesterWallet=walletService.getUserWallet(withdrawal.getUser());
            walletService.addBalanceToWallet(requesterWallet, withdrawal.getAmount());
            notificationService.createNotification(
                    admin.getId(),
                    withdrawal.getUser().getId(),
                    "WITHDRAWAL",
                    "Withdrawal Declined",
                    "Your withdrawal request of $" + withdrawal.getAmount() + " was declined and refunded to your wallet.",
                    BigDecimal.valueOf(withdrawal.getAmount())
            );
        } else {
            notificationService.createNotification(
                    admin.getId(),
                    withdrawal.getUser().getId(),
                    "WITHDRAWAL",
                    "Withdrawal Approved",
                    "Your withdrawal request of $" + withdrawal.getAmount() + " has been approved.",
                    BigDecimal.valueOf(withdrawal.getAmount())
            );
        }

        return new ResponseEntity<>(withdrawal, HttpStatus.OK);
    }

    @GetMapping("/api/withdrawal")
    public ResponseEntity<List<Withdrawal>> getWithdrawalHistory(

            @RequestHeader("Authorization")String jwt) throws Exception {
        User user=userService.findUserProfileByJwt(jwt);

        List<Withdrawal> withdrawal=withdrawalService.getUsersWithdrawalHistory(user);

        return new ResponseEntity<>(withdrawal, HttpStatus.OK);
    }

    @GetMapping("/api/admin/withdrawal")
    public ResponseEntity<List<Withdrawal>> getAllWithdrawalRequest(

            @RequestHeader("Authorization")String jwt) throws Exception {
        User user=userService.findUserProfileByJwt(jwt);

        List<Withdrawal> withdrawal=withdrawalService.getAllWithdrawalRequest();

        return new ResponseEntity<>(withdrawal, HttpStatus.OK);
    }
}