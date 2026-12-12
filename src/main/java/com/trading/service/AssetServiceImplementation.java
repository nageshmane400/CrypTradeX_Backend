package com.trading.service;

import com.trading.modal.Asset;
import com.trading.modal.Coin;
import com.trading.modal.User;
import com.trading.repository.AssetsRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class AssetServiceImplementation implements  AssetService {
    private final AssetsRepository assetRepository;

    @Autowired
    public AssetServiceImplementation(AssetsRepository assetRepository) {
        this.assetRepository = assetRepository;
    }

    @Override
    public Asset createAsset(User user, Coin coin, double quantity) {
        Asset asset = new Asset();

        asset.setQuantity(quantity);
        asset.setBuyPrice(coin.getCurrentPrice());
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

        Asset oldAsset=getAssetById(assetId);
        if(oldAsset==null){
            throw new Exception("Asset not found...");
        }
        oldAsset.setQuantity(quantity+ oldAsset.getQuantity());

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

}
