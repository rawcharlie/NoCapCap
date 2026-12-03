package com.holdingfetcher.model;

import java.util.Collections;
import java.util.List;

public record Portfolio(
    List<Holding> equityHoldings,
    List<MutualFundHolding> mutualFunds,
    List<Position> positions
) {
    public Portfolio {
        equityHoldings = equityHoldings != null ? equityHoldings : Collections.emptyList();
        mutualFunds = mutualFunds != null ? mutualFunds : Collections.emptyList();
        positions = positions != null ? positions : Collections.emptyList();
    }

    public double totalEquityInvested() {
        return equityHoldings.stream().mapToDouble(h -> h.quantity() * h.averagePrice()).sum();
    }

    public double totalEquityCurrent() {
        return equityHoldings.stream().mapToDouble(h -> h.quantity() * h.lastPrice()).sum();
    }

    public double totalEquityPnl() {
        return equityHoldings.stream().mapToDouble(Holding::pnl).sum();
    }

    public double totalMfInvested() {
        return mutualFunds.stream().mapToDouble(MutualFundHolding::investedValue).sum();
    }

    public double totalMfCurrent() {
        return mutualFunds.stream().mapToDouble(MutualFundHolding::currentValue).sum();
    }

    public double totalMfPnl() {
        return mutualFunds.stream().mapToDouble(MutualFundHolding::pnl).sum();
    }

    public double totalPositionsPnl() {
        return positions.stream().mapToDouble(Position::pnl).sum();
    }

    public double totalInvested() {
        return totalEquityInvested() + totalMfInvested();
    }

    public double totalCurrent() {
        return totalEquityCurrent() + totalMfCurrent();
    }

    public double totalPnl() {
        return (totalCurrent() - totalInvested()) + totalPositionsPnl();
    }

    public double totalApiPnl() {
        return totalEquityPnl() + totalMfPnl() + totalPositionsPnl();
    }

    public boolean isEmpty() {
        return equityHoldings.isEmpty() && mutualFunds.isEmpty() && positions.isEmpty();
    }
}
