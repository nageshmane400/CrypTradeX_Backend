package com.trading.service;

import com.trading.domain.OrderType;
import com.trading.domain.WalletTransactionType;
import com.trading.exception.WalletException;
import com.trading.modal.Order;
import com.trading.modal.User;
import com.trading.modal.Wallet;
import com.trading.modal.WalletTransaction;
import com.trading.repository.WalletRepository;
import com.trading.repository.WalletTransactionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

@Service

public class WalleteServiceImplementation implements WalletService {

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private WalletTransactionRepository walletTransactionRepository;


    public Wallet genrateWallete(User user) {
        Wallet wallet = new Wallet();
        wallet.setUser(user);
        return walletRepository.save(wallet);
    }

    @Override
    public Wallet getUserWallet(User user) throws WalletException {

        Wallet wallet = walletRepository.findByUserId(user.getId());
        if (wallet != null) {
            return wallet;
        }

        wallet = genrateWallete(user);
        return wallet;
    }


    @Override
    public Wallet findWalletById(Long id) throws WalletException {
        Optional<Wallet> wallet = walletRepository.findById(id);
        if (wallet.isPresent()) {
            return wallet.get();
        }
        throw new WalletException("Wallet not found with id " + id);
    }

    @Override
    @Transactional
    public Wallet walletToWalletTransfer(User sender, Wallet receiverWallet, Long amount) throws WalletException {
        if (amount == null || amount <= 0) {
            throw new WalletException("Transfer amount must be greater than 0.");
        }
        Wallet senderWallet = getUserWallet(sender);
        if (senderWallet.getId().equals(receiverWallet.getId())) {
            throw new WalletException("Cannot transfer to the same wallet.");
        }

        if (senderWallet.getBalance().compareTo(BigDecimal.valueOf(amount)) < 0) {
            throw new WalletException("Insufficient balance...");
        }

        BigDecimal senderBalance = senderWallet.getBalance().subtract(BigDecimal.valueOf(amount));
        senderWallet.setBalance(senderBalance);
        walletRepository.save(senderWallet);

        BigDecimal receiverBalance = receiverWallet.getBalance().add(BigDecimal.valueOf(amount));
        receiverWallet.setBalance(receiverBalance);
        walletRepository.save(receiverWallet);

        return senderWallet;
    }

    @Override
    @Transactional
    public Wallet payOrderPayment(Order order, User user) throws WalletException {
        Wallet wallet = getUserWallet(user);

        WalletTransaction walletTransaction = new WalletTransaction();
        walletTransaction.setWallet(wallet);
        walletTransaction.setPurpose(order.getOrderType() + " " + order.getOrderItem().getCoin().getId());

        walletTransaction.setDate(LocalDate.now());
        walletTransaction.setTransferId(order.getOrderItem().getCoin().getSymbol());

        if (order.getOrderType().equals(OrderType.BUY)) {
            walletTransaction.setType(WalletTransactionType.BUY_ASSET);
            walletTransaction.setAmount(-order.getPrice().longValue());
            BigDecimal newBalance = wallet.getBalance().subtract(order.getPrice());

            if (newBalance.compareTo(BigDecimal.ZERO) < 0) {
                throw new WalletException("Insufficient funds for this transaction.");
            }
            wallet.setBalance(newBalance);
        } else if (order.getOrderType().equals(OrderType.SELL)) {
            walletTransaction.setType(WalletTransactionType.SELL_ASSET);
            walletTransaction.setAmount(order.getPrice().longValue());
            BigDecimal newBalance = wallet.getBalance().add(order.getPrice());
            wallet.setBalance(newBalance);
        }

        walletTransactionRepository.save(walletTransaction);
        walletRepository.save(wallet);
        return wallet;
    }

    @Override
    @Transactional
    public Wallet addBalanceToWallet(Wallet wallet, Long money) throws Exception {
        BigDecimal newBalance = wallet.getBalance().add(BigDecimal.valueOf(money));

        if (newBalance.compareTo(BigDecimal.ZERO) < 0) {
            throw new WalletException("Insufficient funds for this transaction.");
        }

        wallet.setBalance(newBalance);
        walletRepository.save(wallet);
        return wallet;
    }

    @Override
    @Transactional
    public Wallet reserveFundsForOrder(Order order, User user) throws WalletException {
        Wallet wallet = getUserWallet(user);
        BigDecimal newBalance = wallet.getBalance().subtract(order.getPrice());
        if (newBalance.compareTo(BigDecimal.ZERO) < 0) {
            throw new WalletException("Insufficient funds to place this order.");
        }
        wallet.setBalance(newBalance);
        walletRepository.save(wallet);

        WalletTransaction tx = new WalletTransaction();
        tx.setWallet(wallet);
        tx.setType(WalletTransactionType.BUY_ASSET);
        tx.setPurpose("RESERVED " + order.getExecutionType() + " BUY " + order.getOrderItem().getCoin().getId());
        tx.setDate(LocalDate.now());
        tx.setTransferId(order.getOrderItem().getCoin().getSymbol());
        tx.setAmount(-order.getPrice().longValue());
        walletTransactionRepository.save(tx);
        return wallet;
    }

    @Override
    @Transactional
    public Wallet refundReservedFunds(Order order) throws WalletException {
        return creditAmountToWallet(
                order.getUser(),
                order.getPrice(),
                "CANCELLED " + order.getExecutionType() + " BUY " + order.getOrderItem().getCoin().getId(),
                order.getOrderItem().getCoin().getSymbol(),
                WalletTransactionType.ADD_MONEY
        );
    }

    @Override
    @Transactional
    public Wallet creditAmountToWallet(
            User user,
            BigDecimal amount,
            String purpose,
            String transferId,
            WalletTransactionType type
    ) throws WalletException {
        Wallet wallet = getUserWallet(user);
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return wallet;
        }
        wallet.setBalance(wallet.getBalance().add(amount));
        walletRepository.save(wallet);

        WalletTransaction tx = new WalletTransaction();
        tx.setWallet(wallet);
        tx.setType(type);
        tx.setPurpose(purpose);
        tx.setDate(LocalDate.now());
        tx.setTransferId(transferId);
        tx.setAmount(amount.longValue());
        walletTransactionRepository.save(tx);
        return wallet;
    }


}
