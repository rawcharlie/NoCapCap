package com.holdingfetcher.model;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MutualFundHolding(
    @JsonProperty("fund") @JsonAlias({"fund_name", "scheme_name", "trading_symbol"}) String fundName,
    @JsonProperty("folio") String folio,
    @JsonProperty("instrument_key") @JsonAlias("isin") String isin,
    @JsonProperty("quantity") @JsonAlias("units") double quantity,
    @JsonProperty("average_price") @JsonAlias("cost_price") double averagePrice,
    @JsonProperty("last_price") @JsonAlias({"last_nav", "nav"}) double lastPrice,
    @JsonProperty("pnl") double pnl,
    @JsonProperty("last_price_date") @JsonAlias("last_nav_date") String lastPriceDate
) {
    public double investedValue() {
        return quantity * averagePrice;
    }

    public double currentValue() {
        return quantity * lastPrice;
    }
}
