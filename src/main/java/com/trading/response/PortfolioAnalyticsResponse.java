package com.trading.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PortfolioAnalyticsResponse {
    private double totalValue;
    private double totalInvested;
    private double unrealizedPnl;
    private double unrealizedPnlPercent;
    private List<AssetHoldingAnalytics> holdings;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AssetHoldingAnalytics {
        private Long assetId;
        private String coinId;
        private String name;
        private String symbol;
        private String image;
        private double quantity;
        private double lockedQuantity;
        private double avgBuyPrice;
        private double currentPrice;
        private double priceChange24h;
        private double priceChangePercentage24h;
        private double investedValue;
        private double currentValue;
        private double unrealizedPnl;
        private double unrealizedPnlPercent;
        private double allocationPercent;
    }
}
