package com.holdingfetcher.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record HoldingsResponse(
    String status,
    List<Holding> data
) {}
