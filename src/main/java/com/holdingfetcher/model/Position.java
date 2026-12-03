package com.holdingfetcher.model;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Position(
    @JsonProperty("trading_symbol") @JsonAlias("tradingsymbol") String tradingSymbol,
    @JsonProperty("exchange") String exchange,
    @JsonProperty("product") String product,
    @JsonProperty("quantity") int quantity,
    @JsonProperty("average_price") @JsonAlias({"buy_price", "price"}) double averagePrice,
    @JsonProperty("last_price") double lastPrice,
    @JsonProperty("pnl") double pnl,
    @JsonProperty("realised") double realised,
    @JsonProperty("unrealised") double unrealised
) {
    public double value() {
        return Math.abs(quantity) * lastPrice;
    }
}
