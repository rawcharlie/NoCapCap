package com.holdingfetcher.model;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Holding(
    @JsonProperty("trading_symbol") @JsonAlias("tradingsymbol") String tradingSymbol,
    @JsonProperty("company_name") String companyName,
    @JsonProperty("isin") String isin,
    @JsonProperty("exchange") String exchange,
    @JsonProperty("quantity") int quantity,
    @JsonProperty("average_price") double averagePrice,
    @JsonProperty("last_price") double lastPrice,
    @JsonProperty("pnl") double pnl,
    @JsonProperty("day_change_percentage") double dayChangePercentage
) {}
