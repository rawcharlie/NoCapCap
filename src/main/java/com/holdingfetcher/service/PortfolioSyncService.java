package com.holdingfetcher.service;

import com.holdingfetcher.client.UpstoxClient;
import com.holdingfetcher.model.Portfolio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;

import java.nio.file.Path;

@Service
public class PortfolioSyncService {

    private static final Logger log = LoggerFactory.getLogger(PortfolioSyncService.class);

    private final UpstoxClient upstoxClient;
    private final ExcelExportService exportService;
    private final Path masterFilePath;

    public PortfolioSyncService(
            UpstoxClient upstoxClient,
            ExcelExportService exportService,
            @Value("${upstox.export.file-path:./exports/upstox_portfolio_master.xlsx}") String masterFilePath) {
        this.upstoxClient = upstoxClient;
        this.exportService = exportService;
        this.masterFilePath = Path.of(masterFilePath);
    }

    public void syncPortfolio() {
        try {
            log.info("Starting portfolio synchronization (Equities, Mutual Funds, Positions)...");
            Portfolio portfolio = upstoxClient.fetchCompletePortfolio();

            if (portfolio.isEmpty()) {
                log.warn("No portfolio holdings or positions returned from Upstox account.");
                return;
            }

            log.info("==================================================================");
            log.info("                    PORTFOLIO STATUS SUMMARY                      ");
            log.info("==================================================================");
            log.info("  Equities Count   : {} items", portfolio.equityHoldings().size());
            log.info("  Mutual Funds     : {} schemes", portfolio.mutualFunds().size());
            log.info("  Open Positions   : {} positions", portfolio.positions().size());
            log.info("  ----------------------------------------------------------------");
            log.info("  Total Invested   : ₹ {}", String.format("%,.2f", portfolio.totalInvested()));
            log.info("  Current Value    : ₹ {}", String.format("%,.2f", portfolio.totalCurrent()));
            log.info("  Overall P&L      : ₹ {}", String.format("%,.2f", portfolio.totalPnl()));
            double returnPct = portfolio.totalInvested() > 0 
                    ? (portfolio.totalPnl() / portfolio.totalInvested()) * 100 
                    : 0.0;
            log.info("  Overall Return   : {}{}%", portfolio.totalPnl() >= 0 ? "+" : "", String.format("%,.4f", returnPct));
            log.info("==================================================================");

            exportService.recordDailyPortfolio(portfolio, masterFilePath);
            log.info("Successfully updated day-wise record and detailed portfolio in: {}", masterFilePath.toAbsolutePath());
        } catch (HttpClientErrorException.Unauthorized e) {
            log.error("==================================================================");
            log.error("Authentication Failed (HTTP 401): Upstox Access Token is invalid or expired.");
            log.error("Upstox tokens expire daily. To update your token:");
            log.error("  1. Generate a new token in Upstox Developer Console (https://developer.upstox.com)");
            log.error("  2. Update 'upstox.api.access-token' in src/main/resources/application.properties");
            log.error("     OR run with: --upstox.api.access-token=\"YOUR_NEW_TOKEN\"");
            log.error("     OR set env:  $env:UPSTOX_ACCESS_TOKEN=\"YOUR_NEW_TOKEN\"");
            log.error("  3. (Optional) Test Excel generation with sample data by running with: --upstox.mock.enabled=true");
            log.error("==================================================================");
        } catch (Exception e) {
            log.error("Failed to sync portfolio: {}", e.getMessage());
        }
    }
}
