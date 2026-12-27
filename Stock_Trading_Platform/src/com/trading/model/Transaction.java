package com.trading.model;

/**
 * Represents a single buy or sell transaction executed by a user.
 */
public class Transaction {
    public enum Type {
        BUY, SELL
    }

    private final String id;
    private final Type type;
    private final String symbol;
    private final int shares;
    private final double pricePerShare;
    private final double totalAmount;
    private final String timestamp;

    public Transaction(String id, Type type, String symbol, int shares, double pricePerShare, String timestamp) {
        this.id = id;
        this.type = type;
        this.symbol = symbol.toUpperCase();
        this.shares = shares;
        this.pricePerShare = pricePerShare;
        this.totalAmount = Math.round(shares * pricePerShare * 100.0) / 100.0;
        this.timestamp = timestamp;
    }

    public String getId() { return id; }
    public Type getType() { return type; }
    public String getSymbol() { return symbol; }
    public int getShares() { return shares; }
    public double getPricePerShare() { return pricePerShare; }
    public double getTotalAmount() { return totalAmount; }
    public String getTimestamp() { return timestamp; }
}
