package com.trading.service;

import com.trading.modal.Asset;
import com.trading.modal.Coin;
import com.trading.modal.User;
import com.trading.response.PortfolioAnalyticsResponse;

import java.util.List;
import java.util.Map;

public interface AssetService {
    Asset createAsset(User user, Coin coin, double quantity);

    Asset createAsset(User user, Coin coin, double quantity, double buyPrice);

    Asset getAssetById(Long assetId);

    Asset getAssetByUserAndId(Long userId,Long assetId);

    List<Asset> getUsersAssets(Long userId);

    Asset updateAsset(Long assetId,double quantity) throws Exception;

    Asset updateAsset(Long assetId, double quantity, Double purchasePrice) throws Exception;

    Asset lockAssetQuantity(Long assetId, double quantity) throws Exception;

    Asset unlockAssetQuantity(Long assetId, double quantity) throws Exception;

    void consumeLockedAsset(Long assetId, double quantity, double currentPrice) throws Exception;

    Asset findAssetByUserIdAndCoinId(Long userId,String coinId) throws Exception;

    void deleteAsset(Long assetId);

    PortfolioAnalyticsResponse buildPortfolioAnalytics(List<Asset> assets, Map<String, Double> livePrices);
}
