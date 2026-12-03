package com.holdingfetcher.client;

import com.holdingfetcher.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.Collections;
import java.util.List;

@Component
public class UpstoxClient {

    private static final Logger log = LoggerFactory.getLogger(UpstoxClient.class);

    private final RestClient restClient;
    private final String accessToken;
    private final boolean mockEnabled;

    @Autowired
    public UpstoxClient(
            @Value("${upstox.api.base-url:https://api.upstox.com/v2}") String baseUrl,
            @Value("${upstox.api.access-token:}") String accessToken,
            @Value("${upstox.mock.enabled:false}") String mockEnabledStr) {
        this(baseUrl, accessToken != null ? accessToken.trim() : "", parseBooleanSafe(mockEnabledStr));
    }

    public UpstoxClient(String baseUrl, String accessToken, boolean mockEnabled) {
        this(RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build(), accessToken, mockEnabled);
    }

    public UpstoxClient(RestClient restClient, String accessToken) {
        this(restClient, accessToken, false);
    }

    public UpstoxClient(RestClient restClient, String accessToken, boolean mockEnabled) {
        this.restClient = restClient;
        this.accessToken = accessToken;
        this.mockEnabled = mockEnabled;
    }

    public static boolean parseBooleanSafe(String value) {
        if (value == null) return false;
        String clean = value.replaceAll("[^a-zA-Z]", "").trim();
        return Boolean.parseBoolean(clean);
    }

    /**
     * Fetches long-term equity holdings from Upstox.
     */
    public List<Holding> fetchHoldings() {
        if (mockEnabled || "mock".equalsIgnoreCase(accessToken) || "demo".equalsIgnoreCase(accessToken)) {
            log.info("Mock mode active: Using sample Upstox equity holdings dataset.");
            return getMockHoldings();
        }

        validateAccessToken();

        try {
            HoldingsResponse response = restClient.get()
                    .uri("/portfolio/long-term-holdings")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(HoldingsResponse.class);

            if (response == null || !"success".equalsIgnoreCase(response.status()) || response.data() == null) {
                log.warn("Upstox API returned non-success status or empty equity holdings.");
                return Collections.emptyList();
            }

            return response.data();
        } catch (HttpClientErrorException.Unauthorized e) {
            log.error("Authentication failed: Invalid or expired Upstox access token (HTTP 401).");
            throw e;
        } catch (RestClientResponseException e) {
            log.error("Upstox API error fetching equity holdings (HTTP {}): {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw e;
        } catch (ResourceAccessException e) {
            log.error("Network error while connecting to Upstox API: {}", e.getMessage());
            throw e;
        }
    }

    /**
     * Fetches Mutual Fund holdings from Upstox (/v2/mf/holdings).
     */
    public List<MutualFundHolding> fetchMutualFunds() {
        if (mockEnabled || "mock".equalsIgnoreCase(accessToken) || "demo".equalsIgnoreCase(accessToken)) {
            log.info("Mock mode active: Using sample Upstox mutual funds dataset.");
            return getMockMutualFunds();
        }

        validateAccessToken();

        try {
            MutualFundsResponse response = restClient.get()
                    .uri("/mf/holdings")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(MutualFundsResponse.class);

            if (response == null || !"success".equalsIgnoreCase(response.status()) || response.data() == null) {
                log.warn("Upstox API returned non-success status or empty mutual fund holdings.");
                return Collections.emptyList();
            }

            return response.data();
        } catch (HttpClientErrorException.Unauthorized e) {
            log.error("Authentication failed: Invalid or expired Upstox access token (HTTP 401).");
            throw e;
        } catch (RestClientResponseException e) {
            log.error("Upstox API error fetching mutual funds (HTTP {}): {}", e.getStatusCode(), e.getResponseBodyAsString());
            return Collections.emptyList();
        } catch (ResourceAccessException e) {
            log.error("Network error fetching mutual funds: {}", e.getMessage());
            throw e;
        }
    }

    /**
     * Fetches short-term / intraday / F&O positions from Upstox (/v2/portfolio/short-term-positions).
     */
    public List<Position> fetchPositions() {
        if (mockEnabled || "mock".equalsIgnoreCase(accessToken) || "demo".equalsIgnoreCase(accessToken)) {
            log.info("Mock mode active: Using sample Upstox positions dataset.");
            return getMockPositions();
        }

        validateAccessToken();

        try {
            PositionsResponse response = restClient.get()
                    .uri("/portfolio/short-term-positions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(PositionsResponse.class);

            if (response == null || !"success".equalsIgnoreCase(response.status()) || response.data() == null) {
                return Collections.emptyList();
            }

            return response.data();
        } catch (HttpClientErrorException.Unauthorized e) {
            log.error("Authentication failed: Invalid or expired Upstox access token (HTTP 401).");
            throw e;
        } catch (RestClientResponseException e) {
            log.warn("Upstox API error fetching positions (HTTP {}): {}", e.getStatusCode(), e.getResponseBodyAsString());
            return Collections.emptyList();
        } catch (ResourceAccessException e) {
            log.error("Network error fetching positions: {}", e.getMessage());
            throw e;
        }
    }

    /**
     * Fetches complete portfolio including equities, mutual funds, and open positions.
     */
    public Portfolio fetchCompletePortfolio() {
        log.info("Fetching complete portfolio (Equities, Mutual Funds, Positions)...");
        List<Holding> equityHoldings = fetchHoldings();
        List<MutualFundHolding> mutualFunds = fetchMutualFunds();
        List<Position> positions = fetchPositions();

        return new Portfolio(equityHoldings, mutualFunds, positions);
    }

    private void validateAccessToken() {
        if (accessToken == null || accessToken.isBlank()) {
            throw new IllegalStateException("UPSTOX_ACCESS_TOKEN is missing. Set it via application.properties, environment variable, or command line argument: --upstox.api.access-token=\"YOUR_TOKEN\"");
        }
    }

    private List<Holding> getMockHoldings() {
        return List.of(
            new Holding("RELIANCE", "Reliance Industries Ltd", "INE002A01018", "NSE", 15, 2450.00, 2950.50, 7507.50, 1.25),
            new Holding("TCS", "Tata Consultancy Services Ltd", "INE467B01029", "NSE", 10, 3500.00, 3850.00, 3500.00, -0.45),
            new Holding("HDFCBANK", "HDFC Bank Ltd", "INE040A01034", "NSE", 25, 1520.00, 1680.00, 4000.00, 0.80),
            new Holding("INFY", "Infosys Ltd", "INE009A01021", "NSE", 30, 1420.00, 1540.00, 3600.00, -1.10),
            new Holding("ITC", "ITC Ltd", "INE154A01025", "NSE", 100, 410.00, 465.00, 5500.00, 0.35),
            new Holding("TATAMOTORS", "Tata Motors Ltd", "INE155A01022", "NSE", 50, 720.00, 980.00, 13000.00, 2.10)
        );
    }

    private List<MutualFundHolding> getMockMutualFunds() {
        return List.of(
            new MutualFundHolding("Parag Parikh Flexi Cap Fund - Direct Plan - Growth", "1234567/89", "INF879O01027", 124.582, 52.40, 78.65, 3270.28, "2026-11-27"),
            new MutualFundHolding("Mirae Asset Large Cap Fund - Direct Plan - Growth", "9876543/21", "INF769K01EZ3", 215.340, 75.20, 98.40, 4995.89, "2026-11-27"),
            new MutualFundHolding("Nippon India Small Cap Fund - Direct Plan - Growth", "3108290/81", "INF204K01K15", 350.125, 95.50, 148.20, 18451.59, "2026-11-27"),
            new MutualFundHolding("HDFC Mid-Cap Opportunities Fund - Direct - Growth", "4567890/12", "INF179K01BE2", 180.750, 110.00, 165.80, 10085.85, "2026-11-27")
        );
    }

    private List<Position> getMockPositions() {
        return List.of(
            new Position("NIFTY26NOV24500CE", "NFO", "D", 50, 120.50, 145.00, 1225.00, 0.0, 1225.00)
        );
    }
}
