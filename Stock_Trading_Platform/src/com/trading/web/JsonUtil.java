package com.trading.web;

import com.trading.model.Stock;
import com.trading.model.Transaction;
import com.trading.model.User;
import com.trading.model.User.Holding;
import com.trading.model.User.PortfolioSnapshot;
import com.trading.service.TradingService;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Zero-dependency JSON serializer and flat-object parser for the Trading API.
 */
public final class JsonUtil {
    private JsonUtil() {}

    public static String escape(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    public static String stocksToJson(List<Stock> stocks) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < stocks.size(); i++) {
            if (i > 0) sb.append(",");
            Stock s = stocks.get(i);
            sb.append("{")
              .append("\"symbol\":\"").append(escape(s.getSymbol())).append("\",")
              .append("\"companyName\":\"").append(escape(s.getCompanyName())).append("\",")
              .append("\"sector\":\"").append(escape(s.getSector())).append("\",")
              .append("\"currentPrice\":").append(fmt(s.getCurrentPrice())).append(",")
              .append("\"openPrice\":").append(fmt(s.getOpenPrice())).append(",")
              .append("\"dayHigh\":").append(fmt(s.getDayHigh())).append(",")
              .append("\"dayLow\":").append(fmt(s.getDayLow())).append(",")
              .append("\"changeAmount\":").append(fmt(s.getChangeAmount())).append(",")
              .append("\"changePercent\":").append(fmt(s.getChangePercent())).append(",")
              .append("\"history\":[");
            List<Double> hist = s.getPriceHistory();
            for (int j = 0; j < hist.size(); j++) {
                if (j > 0) sb.append(",");
                sb.append(fmt(hist.get(j)));
            }
            sb.append("]}");
        }
        sb.append("]");
        return sb.toString();
    }

    public static String portfolioToJson(TradingService service) {
        User u = service.getUser();
        double holdingsValue = service.calculateHoldingsValue();
        double totalEquity = service.calculateTotalEquity();
        double returnAmt = service.calculateTotalReturnAmount();
        double returnPct = service.calculateTotalReturnPercent();

        StringBuilder sb = new StringBuilder("{");
        sb.append("\"userId\":\"").append(escape(u.getUserId())).append("\",");
        sb.append("\"name\":\"").append(escape(u.getName())).append("\",");
        sb.append("\"initialDeposit\":").append(fmt(u.getInitialDeposit())).append(",");
        sb.append("\"cashBalance\":").append(fmt(u.getCashBalance())).append(",");
        sb.append("\"holdingsValue\":").append(fmt(holdingsValue)).append(",");
        sb.append("\"totalEquity\":").append(fmt(totalEquity)).append(",");
        sb.append("\"totalReturnAmount\":").append(fmt(returnAmt)).append(",");
        sb.append("\"totalReturnPercent\":").append(fmt(returnPct)).append(",");

        sb.append("\"holdings\":[");
        List<Holding> holdings = u.getHoldings();
        for (int i = 0; i < holdings.size(); i++) {
            if (i > 0) sb.append(",");
            Holding h = holdings.get(i);
            Stock st = service.getStock(h.getSymbol());
            double currPrice = st != null ? st.getCurrentPrice() : h.getAverageCost();
            double marketVal = currPrice * h.getShares();
            double costBasis = h.getAverageCost() * h.getShares();
            double pnl = marketVal - costBasis;
            double pnlPct = costBasis == 0 ? 0.0 : (pnl / costBasis) * 100.0;

            sb.append("{")
              .append("\"symbol\":\"").append(escape(h.getSymbol())).append("\",")
              .append("\"companyName\":\"").append(escape(st != null ? st.getCompanyName() : h.getSymbol())).append("\",")
              .append("\"shares\":").append(h.getShares()).append(",")
              .append("\"averageCost\":").append(fmt(h.getAverageCost())).append(",")
              .append("\"currentPrice\":").append(fmt(currPrice)).append(",")
              .append("\"marketValue\":").append(fmt(marketVal)).append(",")
              .append("\"unrealizedPnl\":").append(fmt(pnl)).append(",")
              .append("\"unrealizedPnlPct\":").append(fmt(pnlPct))
              .append("}");
        }
        sb.append("],");

        sb.append("\"performanceHistory\":[");
        List<PortfolioSnapshot> snaps = u.getPerformanceHistory();
        for (int i = 0; i < snaps.size(); i++) {
            if (i > 0) sb.append(",");
            PortfolioSnapshot snap = snaps.get(i);
            sb.append("{")
              .append("\"label\":\"").append(escape(snap.getLabel())).append("\",")
              .append("\"cashBalance\":").append(fmt(snap.getCashBalance())).append(",")
              .append("\"holdingsValue\":").append(fmt(snap.getHoldingsValue())).append(",")
              .append("\"totalValue\":").append(fmt(snap.getTotalValue()))
              .append("}");
        }
        sb.append("]}");
        return sb.toString();
    }

    public static String transactionsToJson(List<Transaction> txs) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < txs.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(transactionToJson(txs.get(i)));
        }
        sb.append("]");
        return sb.toString();
    }

    public static String transactionToJson(Transaction tx) {
        return "{"
                + "\"id\":\"" + escape(tx.getId()) + "\","
                + "\"type\":\"" + tx.getType().name() + "\","
                + "\"symbol\":\"" + escape(tx.getSymbol()) + "\","
                + "\"shares\":" + tx.getShares() + ","
                + "\"pricePerShare\":" + fmt(tx.getPricePerShare()) + ","
                + "\"totalAmount\":" + fmt(tx.getTotalAmount()) + ","
                + "\"timestamp\":\"" + escape(tx.getTimestamp()) + "\""
                + "}";
    }

    public static String errorJson(String msg) {
        return "{\"error\":\"" + escape(msg) + "\"}";
    }

    /**
     * Parses a flat JSON object like {"type":"BUY","symbol":"AAPL","shares":5}.
     */
    public static Map<String, String> parseFlatObject(String json) {
        Map<String, String> map = new LinkedHashMap<>();
        if (json == null) return map;
        String trimmed = json.trim();
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) {
            throw new IllegalArgumentException("Expected JSON object.");
        }
        String inner = trimmed.substring(1, trimmed.length() - 1).trim();
        if (inner.isEmpty()) return map;

        String[] pairs = inner.split(",");
        for (String pair : pairs) {
            int colon = pair.indexOf(':');
            if (colon < 0) continue;
            String k = stripQuotes(pair.substring(0, colon).trim());
            String v = stripQuotes(pair.substring(colon + 1).trim());
            map.put(k, v);
        }
        return map;
    }

    private static String stripQuotes(String s) {
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }

    private static String fmt(double val) {
        return String.format(Locale.US, "%.2f", val);
    }
}
