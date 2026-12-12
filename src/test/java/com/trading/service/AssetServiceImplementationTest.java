package com.trading.service;

import com.trading.modal.Asset;
import com.trading.modal.Coin;
import com.trading.repository.AssetsRepository;
import com.trading.response.PortfolioAnalyticsResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssetServiceImplementationTest {

    @Mock
    private AssetsRepository assetRepository;

    @InjectMocks
    private AssetServiceImplementation assetService;

    @Test
    void updateAssetCalculatesWeightedAverageBuyPriceAcrossBuysAndPreservesOnSell() throws Exception {
        Coin btc = new Coin();
        btc.setId("bitcoin");
        btc.setCurrentPrice(60000.0);

        Asset existing = new Asset();
        existing.setId(1L);
        existing.setCoin(btc);
        existing.setQuantity(1.0);
        existing.setBuyPrice(50000.0);

        when(assetRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(assetRepository.save(any(Asset.class))).thenAnswer(inv -> inv.getArgument(0));

        // Buy 1 more BTC at $70,000 -> weighted avg should be ($50k + $70k) / 2 = $60,000
        Asset afterSecondBuy = assetService.updateAsset(1L, 1.0, 70000.0);
        assertEquals(2.0, afterSecondBuy.getQuantity(), 0.0001);
        assertEquals(60000.0, afterSecondBuy.getBuyPrice(), 0.0001);

        // Partial sell of 0.5 BTC -> quantity becomes 1.5, weighted buyPrice stays $60,000
        Asset afterSell = assetService.updateAsset(1L, -0.5, null);
        assertEquals(1.5, afterSell.getQuantity(), 0.0001);
        assertEquals(60000.0, afterSell.getBuyPrice(), 0.0001);
    }

    @Test
    void buildPortfolioAnalyticsComputesTotalValuePnlAndAllocations() {
        Coin btc = new Coin();
        btc.setId("bitcoin");
        btc.setName("Bitcoin");
        btc.setSymbol("btc");
        btc.setCurrentPrice(50000.0);

        Coin eth = new Coin();
        eth.setId("ethereum");
        eth.setName("Ethereum");
        eth.setSymbol("eth");
        eth.setCurrentPrice(3000.0);

        Asset btcAsset = new Asset();
        btcAsset.setId(1L);
        btcAsset.setCoin(btc);
        btcAsset.setQuantity(1.0);
        btcAsset.setBuyPrice(40000.0);

        Asset ethAsset = new Asset();
        ethAsset.setId(2L);
        ethAsset.setCoin(eth);
        ethAsset.setQuantity(10.0);
        ethAsset.setBuyPrice(2500.0);

        // Live prices: BTC = $60,000, ETH = $2,000 -> totalValue = $60k + $20k = $80k, invested = $40k + $25k = $65k
        PortfolioAnalyticsResponse analytics = assetService.buildPortfolioAnalytics(
                List.of(btcAsset, ethAsset),
                Map.of("bitcoin", 60000.0, "ethereum", 2000.0)
        );

        assertEquals(80000.0, analytics.getTotalValue(), 0.01);
        assertEquals(65000.0, analytics.getTotalInvested(), 0.01);
        assertEquals(15000.0, analytics.getUnrealizedPnl(), 0.01);
        assertEquals(23.0769, analytics.getUnrealizedPnlPercent(), 0.01);
        assertEquals(2, analytics.getHoldings().size());
        assertEquals("bitcoin", analytics.getHoldings().get(0).getCoinId());
        assertEquals(75.0, analytics.getHoldings().get(0).getAllocationPercent(), 0.01);
        assertEquals(25.0, analytics.getHoldings().get(1).getAllocationPercent(), 0.01);
    }
}
