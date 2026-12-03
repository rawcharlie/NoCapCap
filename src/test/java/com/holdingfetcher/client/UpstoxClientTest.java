package com.holdingfetcher.client;

import com.holdingfetcher.model.Holding;
import com.holdingfetcher.model.MutualFundHolding;
import com.holdingfetcher.model.Portfolio;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withUnauthorizedRequest;

class UpstoxClientTest {

    @Test
    void testFetchHoldings_missingToken() {
        UpstoxClient client = new UpstoxClient("https://api.upstox.com/v2", "", false);
        assertThrows(IllegalStateException.class, client::fetchHoldings);
    }

    @Test
    void testConstructor_validToken() {
        UpstoxClient client = new UpstoxClient("https://api.upstox.com/v2", "valid-token-123", "false");
        assertNotNull(client);
    }

    @Test
    void testFetchHoldings_mockMode() {
        UpstoxClient client = new UpstoxClient((RestClient) null, "", true);
        List<Holding> holdings = client.fetchHoldings();
        assertNotNull(holdings);
        assertFalse(holdings.isEmpty());
        assertEquals("RELIANCE", holdings.get(0).tradingSymbol());
    }

    @Test
    void testFetchMutualFunds_mockMode() {
        UpstoxClient client = new UpstoxClient((RestClient) null, "", true);
        List<MutualFundHolding> mfHoldings = client.fetchMutualFunds();
        assertNotNull(mfHoldings);
        assertFalse(mfHoldings.isEmpty());
        assertTrue(mfHoldings.get(0).fundName().contains("Parag Parikh"));
    }

    @Test
    void testFetchCompletePortfolio_mockMode() {
        UpstoxClient client = new UpstoxClient((RestClient) null, "", true);
        Portfolio portfolio = client.fetchCompletePortfolio();
        assertNotNull(portfolio);
        assertFalse(portfolio.equityHoldings().isEmpty());
        assertFalse(portfolio.mutualFunds().isEmpty());
        assertFalse(portfolio.positions().isEmpty());
        assertTrue(portfolio.totalInvested() > 0);
        assertTrue(portfolio.totalCurrent() > 0);
    }

    @Test
    void testFetchMutualFunds_apiSuccess() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.upstox.com/v2");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        UpstoxClient client = new UpstoxClient(builder.build(), "valid-token");

        String responseJson = """
            {
              "status": "success",
              "data": [
                {
                  "fund": "Nippon India Small Cap Fund Direct Growth",
                  "folio": "3108290881",
                  "instrument_key": "INF204K01K15",
                  "quantity": 11.5,
                  "average_price": 100.0,
                  "last_price": 172.45,
                  "pnl": 833.17,
                  "last_price_date": "2026-03-06"
                }
              ]
            }
            """;

        server.expect(requestTo("https://api.upstox.com/v2/mf/holdings"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer valid-token"))
                .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

        List<MutualFundHolding> mfList = client.fetchMutualFunds();
        server.verify();

        assertEquals(1, mfList.size());
        MutualFundHolding mf = mfList.get(0);
        assertEquals("Nippon India Small Cap Fund Direct Growth", mf.fundName());
        assertEquals("3108290881", mf.folio());
        assertEquals(11.5, mf.quantity());
    }

    @Test
    void testFetchHoldings_success() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.upstox.com/v2");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        UpstoxClient client = new UpstoxClient(builder.build(), "valid-token");

        String responseJson = """
            {
              "status": "success",
              "data": [
                {
                  "trading_symbol": "RELIANCE",
                  "company_name": "Reliance Industries Ltd",
                  "isin": "INE002A01018",
                  "exchange": "NSE",
                  "quantity": 5,
                  "average_price": 2800.0,
                  "last_price": 2950.0,
                  "pnl": 750.0,
                  "day_change_percentage": 1.2
                }
              ]
            }
            """;

        server.expect(requestTo("https://api.upstox.com/v2/portfolio/long-term-holdings"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer valid-token"))
                .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

        List<Holding> holdings = client.fetchHoldings();
        server.verify();

        assertEquals(1, holdings.size());
        assertEquals("RELIANCE", holdings.get(0).tradingSymbol());
    }

    @Test
    void testFetchHoldings_unauthorized() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.upstox.com/v2");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        UpstoxClient client = new UpstoxClient(builder.build(), "expired-token");

        server.expect(requestTo("https://api.upstox.com/v2/portfolio/long-term-holdings"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer expired-token"))
                .andRespond(withUnauthorizedRequest());

        assertThrows(HttpClientErrorException.Unauthorized.class, client::fetchHoldings);
        server.verify();
    }
}
