package com.trading.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Represents a tradable stock with live price and intraday history.
 */
public class Stock {
    private final String symbol;
    private final String companyName;
    private final String sector;
    private double currentPrice;
    private double previousPrice;
    private double openPrice;
    private double dayHigh;
    private double dayLow;
    private final double volatility;
    private final ArrayList<Double> priceHistory = new ArrayList<>();

    public Stock(String symbol, String companyName, String sector, double initialPrice, double volatility) {
        this.symbol = symbol.toUpperCase();
        this.companyName = companyName;
        this.sector = sector;
        this.currentPrice = initialPrice;
        this.previousPrice = initialPrice;
        this.openPrice = initialPrice;
        this.dayHigh = initialPrice;
        this.dayLow = initialPrice;
        this.volatility = volatility;
        this.priceHistory.add(initialPrice);
    }

    public void updatePrice(double newPrice) {
        double clamped = Math.max(1.0, Math.round(newPrice * 100.0) / 100.0);
        this.previousPrice = this.currentPrice;
        this.currentPrice = clamped;
        if (clamped > dayHigh) dayHigh = clamped;
        if (clamped < dayLow) dayLow = clamped;
        priceHistory.add(clamped);
        if (priceHistory.size() > 30) {
            priceHistory.remove(0);
        }
    }

    public String getSymbol() { return symbol; }
    public String getCompanyName() { return companyName; }
    public String getSector() { return sector; }
    public double getCurrentPrice() { return currentPrice; }
    public double getPreviousPrice() { return previousPrice; }
    public double getOpenPrice() { return openPrice; }
    public double getDayHigh() { return dayHigh; }
    public double getDayLow() { return dayLow; }
    public double getVolatility() { return volatility; }

    public double getChangeAmount() {
        return currentPrice - openPrice;
    }

    public double getChangePercent() {
        return openPrice == 0 ? 0.0 : ((currentPrice - openPrice) / openPrice) * 100.0;
    }

    public List<Double> getPriceHistory() {
        return Collections.unmodifiableList(priceHistory);
    }
}
