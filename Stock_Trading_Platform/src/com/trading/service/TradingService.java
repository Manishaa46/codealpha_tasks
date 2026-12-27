package com.trading.service;

import com.trading.model.Stock;
import com.trading.model.Transaction;
import com.trading.model.User;
import com.trading.model.User.Holding;

import java.io.IOException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Core stock trading engine managing market data simulation, buy/sell execution,
 * portfolio valuation, and File I/O persistence.
 */
public class TradingService {
    private static final double DEFAULT_STARTING_CASH = 10_000.00;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final Map<String, Stock> market = new LinkedHashMap<>();
    private final User user;
    private final PersistenceService persistence;
    private final Random random = new Random();
    private final AtomicInteger txCounter = new AtomicInteger(5001);

    public TradingService(PersistenceService persistence) {
        this.persistence = persistence;
        this.user = new User("TRADER-1", "Alex Mercer", DEFAULT_STARTING_CASH);
        seedMarketStocks();
        loadOrInitPortfolio();
    }

    private void seedMarketStocks() {
        addStock(new Stock("AAPL", "Apple Inc.", "Technology", 192.50, 0.016));
        addStock(new Stock("MSFT", "Microsoft Corp.", "Technology", 428.80, 0.015));
        addStock(new Stock("NVDA", "NVIDIA Corp.", "Semiconductors", 134.20, 0.028));
        addStock(new Stock("GOOGL", "Alphabet Inc.", "Technology", 178.40, 0.018));
        addStock(new Stock("AMZN", "Amazon.com Inc.", "Consumer", 189.60, 0.019));
        addStock(new Stock("TSLA", "Tesla Inc.", "Automotive", 246.30, 0.032));
        addStock(new Stock("JPM", "JPMorgan Chase", "Financials", 211.75, 0.012));
        addStock(new Stock("NFLX", "Netflix Inc.", "Media", 685.10, 0.022));
    }

    private void addStock(Stock stock) {
        market.put(stock.getSymbol(), stock);
    }

    private void loadOrInitPortfolio() {
        if (persistence != null) {
            try {
                boolean loaded = persistence.load(user);
                if (loaded) {
                    txCounter.set(5001 + user.getTransactions().size());
                    if (user.getPerformanceHistory().isEmpty()) {
                        user.recordSnapshot(nowLabel(), calculateHoldingsValue());
                    }
                    return;
                }
            } catch (IOException ignored) {
                // Fall back to fresh portfolio
            }
        }
        user.recordSnapshot(nowLabel(), 0.0);
        saveQuietly();
    }

    public synchronized List<Stock> getMarketStocks() {
        return Collections.unmodifiableList(new ArrayList<>(market.values()));
    }

    public synchronized Stock getStock(String symbol) {
        if (symbol == null) return null;
        return market.get(symbol.trim().toUpperCase());
    }

    public synchronized User getUser() {
        return user;
    }

    public synchronized double calculateHoldingsValue() {
        double sum = 0.0;
        for (Holding h : user.getHoldings()) {
            Stock st = market.get(h.getSymbol());
            if (st != null) {
                sum += h.getShares() * st.getCurrentPrice();
            }
        }
        return Math.round(sum * 100.0) / 100.0;
    }

    public synchronized double calculateTotalEquity() {
        return Math.round((user.getCashBalance() + calculateHoldingsValue()) * 100.0) / 100.0;
    }

    public synchronized double calculateTotalReturnAmount() {
        return Math.round((calculateTotalEquity() - user.getInitialDeposit()) * 100.0) / 100.0;
    }

    public synchronized double calculateTotalReturnPercent() {
        if (user.getInitialDeposit() == 0) return 0.0;
        return (calculateTotalReturnAmount() / user.getInitialDeposit()) * 100.0;
    }

    /**
     * Advances the market by one simulated tick and records a portfolio performance snapshot.
     */
    public synchronized void tickMarket() {
        for (Stock stock : market.values()) {
            double pctMove = (random.nextGaussian() * stock.getVolatility());
            // Clamp extreme single-tick spikes
            pctMove = Math.max(-0.06, Math.min(0.06, pctMove));
            double nextPrice = stock.getCurrentPrice() * (1.0 + pctMove);
            stock.updatePrice(nextPrice);
        }
        user.recordSnapshot(nowLabel(), calculateHoldingsValue());
        saveQuietly();
    }

    /**
     * Executes a BUY or SELL order for the given symbol and share count.
     */
    public synchronized Transaction executeTrade(Transaction.Type type, String symbol, int shares) {
        if (shares <= 0) {
            throw new IllegalArgumentException("Share quantity must be at least 1.");
        }
        Stock stock = getStock(symbol);
        if (stock == null) {
            throw new IllegalArgumentException("Unknown stock symbol: " + symbol);
        }

        double price = stock.getCurrentPrice();
        double orderTotal = Math.round(price * shares * 100.0) / 100.0;

        if (type == Transaction.Type.BUY) {
            if (user.getCashBalance() < orderTotal) {
                throw new IllegalArgumentException(String.format(
                        "Insufficient cash. Need $%.2f, available $%.2f.", orderTotal, user.getCashBalance()));
            }
            user.setCashBalance(user.getCashBalance() - orderTotal);
            Holding existing = user.getHoldingsMap().get(stock.getSymbol());
            if (existing == null) {
                user.getHoldingsMap().put(stock.getSymbol(), new Holding(stock.getSymbol(), shares, price));
            } else {
                existing.addShares(shares, price);
            }
        } else {
            Holding existing = user.getHoldingsMap().get(stock.getSymbol());
            if (existing == null || existing.getShares() < shares) {
                int owned = existing == null ? 0 : existing.getShares();
                throw new IllegalArgumentException(String.format(
                        "Insufficient shares of %s. Requested %d, owned %d.",
                        stock.getSymbol(), shares, owned));
            }
            existing.removeShares(shares);
            if (existing.getShares() == 0) {
                user.getHoldingsMap().remove(stock.getSymbol());
            }
            user.setCashBalance(user.getCashBalance() + orderTotal);
        }

        Transaction tx = new Transaction(
                "TX-" + txCounter.getAndIncrement(),
                type,
                stock.getSymbol(),
                shares,
                price,
                nowLabel()
        );
        user.addTransaction(tx);
        user.recordSnapshot(nowLabel(), calculateHoldingsValue());
        saveQuietly();
        return tx;
    }

    public synchronized void resetPortfolio() {
        user.clearState(DEFAULT_STARTING_CASH);
        user.recordSnapshot(nowLabel(), 0.0);
        saveQuietly();
    }

    private void saveQuietly() {
        if (persistence != null) {
            try {
                persistence.save(user);
            } catch (IOException ignored) {
                // Keep in-memory state functional even if disk write fails
            }
        }
    }

    private static String nowLabel() {
        return LocalTime.now().format(TIME_FMT);
    }
}
