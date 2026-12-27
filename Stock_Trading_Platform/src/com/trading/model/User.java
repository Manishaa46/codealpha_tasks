package com.trading.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Represents a trader/user with cash balance, stock holdings, transactions, and performance snapshots.
 */
public class User {
    public static class Holding {
        private final String symbol;
        private int shares;
        private double averageCost;

        public Holding(String symbol, int shares, double averageCost) {
            this.symbol = symbol.toUpperCase();
            this.shares = shares;
            this.averageCost = averageCost;
        }

        public String getSymbol() { return symbol; }
        public int getShares() { return shares; }
        public double getAverageCost() { return averageCost; }

        public void addShares(int addedShares, double buyPrice) {
            double totalCost = (this.shares * this.averageCost) + (addedShares * buyPrice);
            this.shares += addedShares;
            this.averageCost = totalCost / this.shares;
        }

        public void removeShares(int soldShares) {
            if (soldShares > this.shares) {
                throw new IllegalArgumentException("Insufficient shares for " + symbol);
            }
            this.shares -= soldShares;
        }
    }

    public static class PortfolioSnapshot {
        private final String label;
        private final double cashBalance;
        private final double holdingsValue;
        private final double totalValue;

        public PortfolioSnapshot(String label, double cashBalance, double holdingsValue) {
            this.label = label;
            this.cashBalance = Math.round(cashBalance * 100.0) / 100.0;
            this.holdingsValue = Math.round(holdingsValue * 100.0) / 100.0;
            this.totalValue = Math.round((cashBalance + holdingsValue) * 100.0) / 100.0;
        }

        public String getLabel() { return label; }
        public double getCashBalance() { return cashBalance; }
        public double getHoldingsValue() { return holdingsValue; }
        public double getTotalValue() { return totalValue; }
    }

    private final String userId;
    private final String name;
    private final double initialDeposit;
    private double cashBalance;
    private final Map<String, Holding> holdings = new LinkedHashMap<>();
    private final ArrayList<Transaction> transactions = new ArrayList<>();
    private final ArrayList<PortfolioSnapshot> performanceHistory = new ArrayList<>();

    public User(String userId, String name, double initialDeposit) {
        this.userId = userId;
        this.name = name;
        this.initialDeposit = initialDeposit;
        this.cashBalance = initialDeposit;
    }

    public String getUserId() { return userId; }
    public String getName() { return name; }
    public double getInitialDeposit() { return initialDeposit; }
    public double getCashBalance() { return cashBalance; }

    public void setCashBalance(double cashBalance) {
        this.cashBalance = Math.round(cashBalance * 100.0) / 100.0;
    }

    public Map<String, Holding> getHoldingsMap() {
        return holdings;
    }

    public List<Holding> getHoldings() {
        return Collections.unmodifiableList(new ArrayList<>(holdings.values()));
    }

    public List<Transaction> getTransactions() {
        return Collections.unmodifiableList(transactions);
    }

    public void addTransaction(Transaction tx) {
        transactions.add(0, tx); // newest first
    }

    public void appendTransactionInOrder(Transaction tx) {
        transactions.add(tx);
    }

    public List<PortfolioSnapshot> getPerformanceHistory() {
        return Collections.unmodifiableList(performanceHistory);
    }

    public void recordSnapshot(String label, double holdingsValue) {
        performanceHistory.add(new PortfolioSnapshot(label, cashBalance, holdingsValue));
        if (performanceHistory.size() > 40) {
            performanceHistory.remove(0);
        }
    }

    public void clearState(double resetCash) {
        this.cashBalance = resetCash;
        this.holdings.clear();
        this.transactions.clear();
        this.performanceHistory.clear();
    }
}
