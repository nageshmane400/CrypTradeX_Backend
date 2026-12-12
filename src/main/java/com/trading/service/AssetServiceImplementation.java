package com.trading.service;

import com.trading.modal.Asset;
import com.trading.modal.Coin;
import com.trading.modal.User;
import com.trading.repository.AssetsRepository;
import com.trading.response.PortfolioAnalyticsResponse;
import com.trading.response.PortfolioAnalyticsResponse.AssetHoldingAnalytics;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Service
public class AssetServiceImplementation implements  AssetService {
    private final AssetsRepository assetRepository;

    @Autowired
    public AssetServiceImplementation(AssetsRepository assetRepository) {
        this.assetRepository = assetRepository;
    }

    @Override
    public Asset createAsset(User user, Coin coin, double quantity) {
        return createAsset(user, coin, quantity, coin.getCurrentPrice());
    }

    @Override
    public Asset createAsset(User user, Coin coin, double quantity, double buyPrice) {
        Asset asset = new Asset();

        asset.setQuantity(quantity);
        asset.setBuyPrice(buyPrice);
        asset.setCoin(coin);
        asset.setUser(user);

        return assetRepository.save(asset);
    }


    public Asset buyAsset(User user, Coin coin, Long quantity) {
        return createAsset(user,coin,quantity);
    }

    public Asset getAssetById(Long assetId) {
        return assetRepository.findById(assetId)
                .orElseThrow(() -> new IllegalArgumentException("Asset not found"));
    }

    @Override
    public Asset getAssetByUserAndId(Long userId, Long assetId) {
        return assetRepository.findByIdAndUserId(assetId,userId);
    }

    @Override
    public List<Asset> getUsersAssets(Long userId) {
        return assetRepository.findByUserId(userId);
    }



    @Override
    public Asset updateAsset(Long assetId, double quantity) throws Exception {
        return updateAsset(assetId, quantity, null);
    }

    @Override
    public Asset updateAsset(Long assetId, double quantity, Double purchasePrice) throws Exception {
        Asset oldAsset = getAssetById(assetId);
        if (oldAsset == null) {
            throw new Exception("Asset not found...");
        }

        double existingQty = Math.max(0.0, oldAsset.getQuantity());
        if (quantity > 0) {
            double newTotalQty = existingQty + quantity;
            double effectiveBuyPrice = (purchasePrice != null && purchasePrice > 0)
                    ? purchasePrice
                    : (oldAsset.getCoin() != null && oldAsset.getCoin().getCurrentPrice() > 0
                        ? oldAsset.getCoin().getCurrentPrice()
                        : oldAsset.getBuyPrice());
            double weightedBuyPrice = newTotalQty > 0
                    ? ((existingQty * oldAsset.getBuyPrice()) + (quantity * effectiveBuyPrice)) / newTotalQty
                    : effectiveBuyPrice;
            oldAsset.setBuyPrice(weightedBuyPrice);
            oldAsset.setQuantity(newTotalQty);
        } else {
            oldAsset.setQuantity(Math.max(0.0, existingQty + quantity));
        }

        return assetRepository.save(oldAsset);
    }

    @Override
    public Asset lockAssetQuantity(Long assetId, double quantity) throws Exception {
        Asset asset = getAssetById(assetId);
        if (quantity <= 0 || asset.getAvailableQuantity() < quantity) {
            throw new Exception("Insufficient available asset quantity to lock");
        }
        asset.setLockedQuantity(asset.getSafeLockedQuantity() + quantity);
        return assetRepository.save(asset);
    }

    @Override
    public Asset unlockAssetQuantity(Long assetId, double quantity) throws Exception {
        Asset asset = getAssetById(assetId);
        double nextLocked = Math.max(0.0, asset.getSafeLockedQuantity() - quantity);
        asset.setLockedQuantity(nextLocked);
        return assetRepository.save(asset);
    }

    @Override
    public void consumeLockedAsset(Long assetId, double quantity, double currentPrice) throws Exception {
        Asset asset = getAssetById(assetId);
        double nextLocked = Math.max(0.0, asset.getSafeLockedQuantity() - quantity);
        double nextQuantity = Math.max(0.0, asset.getQuantity() - quantity);
        asset.setLockedQuantity(nextLocked);
        asset.setQuantity(nextQuantity);
        Asset saved = assetRepository.save(asset);
        if (saved.getSafeLockedQuantity() <= 0 && saved.getQuantity() * currentPrice <= 1) {
            deleteAsset(saved.getId());
        }
    }

    @Override
    public Asset findAssetByUserIdAndCoinId(Long userId, String coinId) throws Exception {
        return assetRepository.findByUserIdAndCoinId(userId,coinId);
    }


    public void deleteAsset(Long assetId) {
        assetRepository.deleteById(assetId);
    }

    @Override
    public PortfolioAnalyticsResponse buildPortfolioAnalytics(List<Asset> assets, Map<String, Double> livePrices) {
        List<AssetHoldingAnalytics> holdings = new ArrayList<>();
        double totalValue = 0.0;
        double totalInvested = 0.0;

        if (assets != null) {
            for (Asset asset : assets) {
                if (asset == null || asset.getCoin() == null || asset.getQuantity() <= 0) {
                    continue;
                }
                Coin coin = asset.getCoin();
                double currentPrice = (livePrices != null && livePrices.containsKey(coin.getId()))
                        ? livePrices.get(coin.getId())
                        : coin.getCurrentPrice();

                double qty = asset.getQuantity();
                double avgBuyPrice = asset.getBuyPrice() > 0 ? asset.getBuyPrice() : currentPrice;
                double investedValue = qty * avgBuyPrice;
                double currentValue = qty * currentPrice;
                double pnl = currentValue - investedValue;
                double pnlPercent = investedValue > 0 ? (pnl / investedValue) * 100.0 : 0.0;

                totalValue += currentValue;
                totalInvested += investedValue;

                holdings.add(new AssetHoldingAnalytics(
                        asset.getId(),
                        coin.getId(),
                        coin.getName(),
                        coin.getSymbol(),
                        coin.getImage(),
                        qty,
                        asset.getSafeLockedQuantity(),
                        avgBuyPrice,
                        currentPrice,
                        coin.getPriceChange24h(),
                        coin.getPriceChangePercentage24h(),
                        investedValue,
                        currentValue,
                        pnl,
                        pnlPercent,
                        0.0
                ));
            }
        }

        for (AssetHoldingAnalytics holding : holdings) {
            double allocation = totalValue > 0 ? (holding.getCurrentValue() / totalValue) * 100.0 : 0.0;
            holding.setAllocationPercent(allocation);
        }

        holdings.sort(Comparator.comparingDouble(AssetHoldingAnalytics::getCurrentValue).reversed());

        double totalPnl = totalValue - totalInvested;
        double totalPnlPercent = totalInvested > 0 ? (totalPnl / totalInvested) * 100.0 : 0.0;

        return new PortfolioAnalyticsResponse(
                totalValue,
                totalInvested,
                totalPnl,
                totalPnlPercent,
                holdings
        );
    }

}
