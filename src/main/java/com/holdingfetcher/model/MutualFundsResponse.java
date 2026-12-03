package com.holdingfetcher.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MutualFundsResponse(
    String status,
    List<MutualFundHolding> data
) {}
