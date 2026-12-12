package com.trading.controller;

import com.trading.exception.UserException;
import com.trading.modal.Asset;
import com.trading.modal.User;
import com.trading.response.PortfolioAnalyticsResponse;
import com.trading.service.AssetService;
import com.trading.service.CoinService;
import com.trading.service.UserService;
import jdk.jshell.spi.ExecutionControl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/assets")
public class AssetController {
    private final AssetService assetService;
    @Autowired
    private UserService userService;
    @Autowired
    private CoinService coinService;

    @Autowired
    public AssetController(AssetService assetService) {
        this.assetService = assetService;
    }

    @GetMapping("/{assetId}")
    public ResponseEntity<Asset> getAssetById(
            @PathVariable Long assetId,
            @RequestHeader("Authorization") String jwt
    ) throws UserException {
        User user = userService.findUserProfileByJwt(jwt);
        Asset asset = assetService.getAssetByUserAndId(user.getId(), assetId);
        if (asset == null) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok().body(asset);
    }

    @GetMapping("/coin/{coinId}/user")
    public ResponseEntity<Asset> getAssetByUserIdAndCoinId(
            @PathVariable String coinId,
            @RequestHeader("Authorization") String jwt
    ) throws Exception {

        User user=userService.findUserProfileByJwt(jwt);
        Asset asset = assetService.findAssetByUserIdAndCoinId(user.getId(), coinId);
        return ResponseEntity.ok().body(asset);
    }

    @GetMapping()
    public ResponseEntity<List<Asset>> getAssetsForUser(
            @RequestHeader("Authorization") String jwt
    ) throws ExecutionControl.UserException, UserException {
        User user=userService.findUserProfileByJwt(jwt);
        List<Asset> assets = assetService.getUsersAssets(user.getId());
        return ResponseEntity.ok().body(assets);
    }

    @GetMapping("/analytics")
    public ResponseEntity<PortfolioAnalyticsResponse> getPortfolioAnalytics(
            @RequestHeader("Authorization") String jwt
    ) throws UserException {
        User user = userService.findUserProfileByJwt(jwt);
        List<Asset> assets = assetService.getUsersAssets(user.getId());
        List<String> coinIds = assets.stream()
                .filter(asset -> asset.getCoin() != null && asset.getQuantity() > 0)
                .map(asset -> asset.getCoin().getId())
                .distinct()
                .toList();
        Map<String, Double> livePrices = coinIds.isEmpty()
                ? Map.of()
                : coinService.getLivePrices(coinIds);
        PortfolioAnalyticsResponse analytics = assetService.buildPortfolioAnalytics(assets, livePrices);
        return ResponseEntity.ok(analytics);
    }
}