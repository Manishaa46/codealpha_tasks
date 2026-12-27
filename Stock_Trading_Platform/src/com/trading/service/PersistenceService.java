package com.trading.service;

import com.trading.model.Transaction;
import com.trading.model.User;
import com.trading.model.User.Holding;
import com.trading.model.User.PortfolioSnapshot;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * File I/O persistence layer that saves and restores portfolio cash, holdings,
 * transactions, and performance history snapshots.
 */
public class PersistenceService {
    private final Path dataFile;

    public PersistenceService(Path dataFile) {
        this.dataFile = dataFile;
    }

    public Path getDataFile() {
        return dataFile;
    }

    public synchronized void save(User user) throws IOException {
        if (dataFile.getParent() != null) {
            Files.createDirectories(dataFile.getParent());
        }
        List<String> lines = new ArrayList<>();
        lines.add("USER|" + user.getUserId() + "|" + sanitize(user.getName()) + "|"
                + String.format(Locale.US, "%.2f", user.getCashBalance()));

        for (Holding h : user.getHoldings()) {
            lines.add("HOLDING|" + h.getSymbol() + "|" + h.getShares() + "|"
                    + String.format(Locale.US, "%.4f", h.getAverageCost()));
        }
        for (Transaction tx : user.getTransactions()) {
            lines.add("TX|" + tx.getId() + "|" + tx.getType().name() + "|" + tx.getSymbol() + "|"
                    + tx.getShares() + "|" + String.format(Locale.US, "%.2f", tx.getPricePerShare()) + "|"
                    + sanitize(tx.getTimestamp()));
        }
        for (PortfolioSnapshot snap : user.getPerformanceHistory()) {
            lines.add("SNAP|" + sanitize(snap.getLabel()) + "|"
                    + String.format(Locale.US, "%.2f", snap.getCashBalance()) + "|"
                    + String.format(Locale.US, "%.2f", snap.getHoldingsValue()));
        }
        Files.write(dataFile, lines, StandardCharsets.UTF_8);
    }

    public synchronized boolean load(User user) throws IOException {
        if (!Files.exists(dataFile)) {
            return false;
        }
        List<String> lines = Files.readAllLines(dataFile, StandardCharsets.UTF_8);
        if (lines.isEmpty()) {
            return false;
        }
        user.clearState(user.getInitialDeposit());
        for (String line : lines) {
            if (line.trim().isEmpty()) continue;
            String[] parts = line.split("\\|", -1);
            switch (parts[0]) {
                case "USER" -> {
                    if (parts.length >= 4) {
                        user.setCashBalance(Double.parseDouble(parts[3]));
                    }
                }
                case "HOLDING" -> {
                    if (parts.length >= 4) {
                        String sym = parts[1];
                        int shares = Integer.parseInt(parts[2]);
                        double avgCost = Double.parseDouble(parts[3]);
                        user.getHoldingsMap().put(sym, new Holding(sym, shares, avgCost));
                    }
                }
                case "TX" -> {
                    if (parts.length >= 7) {
                        Transaction tx = new Transaction(
                                parts[1],
                                Transaction.Type.valueOf(parts[2]),
                                parts[3],
                                Integer.parseInt(parts[4]),
                                Double.parseDouble(parts[5]),
                                parts[6]
                        );
                        user.appendTransactionInOrder(tx);
                    }
                }
                case "SNAP" -> {
                    if (parts.length >= 4) {
                        double cash = Double.parseDouble(parts[2]);
                        double holdVal = Double.parseDouble(parts[3]);
                        user.setCashBalance(cash);
                        user.recordSnapshot(parts[1], holdVal);
                    }
                }
                default -> { }
            }
        }
        // Ensure USER cashBalance is authoritative after SNAP replay
        for (String line : lines) {
            if (line.startsWith("USER|")) {
                String[] parts = line.split("\\|", -1);
                if (parts.length >= 4) {
                    user.setCashBalance(Double.parseDouble(parts[3]));
                }
                break;
            }
        }
        return true;
    }

    private static String sanitize(String s) {
        return s == null ? "" : s.replace("|", "/").replace("\n", " ").replace("\r", "");
    }
}
