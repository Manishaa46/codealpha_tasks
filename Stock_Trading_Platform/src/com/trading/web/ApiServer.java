package com.trading.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.trading.model.Transaction;
import com.trading.service.TradingService;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Embedded Java HTTP server serving the Stock Trading Web UI and REST API.
 */
public class ApiServer {
    private final TradingService tradingService;
    private final Path webRoot;
    private HttpServer server;
    private int port;

    public ApiServer(TradingService tradingService, Path webRoot) {
        this.tradingService = tradingService;
        this.webRoot = webRoot;
    }

    public int start(int preferredPort) throws IOException {
        IOException lastEx = null;
        for (int p = preferredPort; p < preferredPort + 20; p++) {
            try {
                server = HttpServer.create(new InetSocketAddress("127.0.0.1", p), 0);
                this.port = p;
                break;
            } catch (IOException ex) {
                lastEx = ex;
            }
        }
        if (server == null) {
            throw lastEx != null ? lastEx : new IOException("Unable to bind HTTP server.");
        }

        server.createContext("/api/market/tick", this::handleMarketTick);
        server.createContext("/api/market", this::handleMarket);
        server.createContext("/api/portfolio/reset", this::handleReset);
        server.createContext("/api/portfolio", this::handlePortfolio);
        server.createContext("/api/transactions", this::handleTransactions);
        server.createContext("/api/trade", this::handleTrade);
        server.createContext("/", this::handleStatic);
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();
        return port;
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    private void handleMarket(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, JsonUtil.errorJson("Method not allowed."));
            return;
        }
        sendJson(ex, 200, JsonUtil.stocksToJson(tradingService.getMarketStocks()));
    }

    private void handleMarketTick(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, JsonUtil.errorJson("Method not allowed."));
            return;
        }
        tradingService.tickMarket();
        sendJson(ex, 200, JsonUtil.stocksToJson(tradingService.getMarketStocks()));
    }

    private void handlePortfolio(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, JsonUtil.errorJson("Method not allowed."));
            return;
        }
        sendJson(ex, 200, JsonUtil.portfolioToJson(tradingService));
    }

    private void handleTransactions(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, JsonUtil.errorJson("Method not allowed."));
            return;
        }
        sendJson(ex, 200, JsonUtil.transactionsToJson(tradingService.getUser().getTransactions()));
    }

    private void handleTrade(HttpExchange ex) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(ex.getRequestMethod())) {
            sendResponse(ex, 204, "", "text/plain");
            return;
        }
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, JsonUtil.errorJson("Method not allowed."));
            return;
        }
        try {
            Map<String, String> body = JsonUtil.parseFlatObject(readBody(ex));
            Transaction.Type type = Transaction.Type.valueOf(body.getOrDefault("type", "").toUpperCase());
            String symbol = body.getOrDefault("symbol", "");
            int shares = Integer.parseInt(body.getOrDefault("shares", "0"));
            Transaction tx = tradingService.executeTrade(type, symbol, shares);
            sendJson(ex, 201, JsonUtil.transactionToJson(tx));
        } catch (IllegalArgumentException e) {
            sendJson(ex, 400, JsonUtil.errorJson(e.getMessage()));
        } catch (Exception e) {
            sendJson(ex, 500, JsonUtil.errorJson("Trade failed: " + e.getMessage()));
        }
    }

    private void handleReset(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, JsonUtil.errorJson("Method not allowed."));
            return;
        }
        tradingService.resetPortfolio();
        sendJson(ex, 200, JsonUtil.portfolioToJson(tradingService));
    }

    private void handleStatic(HttpExchange ex) throws IOException {
        String reqPath = ex.getRequestURI().getPath();
        if ("/".equals(reqPath)) {
            reqPath = "/index.html";
        }
        Path target = webRoot.resolve(reqPath.substring(1)).normalize();
        if (!target.startsWith(webRoot) || !Files.exists(target) || Files.isDirectory(target)) {
            sendResponse(ex, 404, "Not Found", "text/plain");
            return;
        }
        byte[] bytes = Files.readAllBytes(target);
        ex.getResponseHeaders().set("Content-Type", contentTypeFor(target.getFileName().toString()));
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String contentTypeFor(String name) {
        if (name.endsWith(".html")) return "text/html; charset=utf-8";
        if (name.endsWith(".css")) return "text/css; charset=utf-8";
        if (name.endsWith(".js")) return "application/javascript; charset=utf-8";
        return "application/octet-stream";
    }

    private static String readBody(HttpExchange ex) throws IOException {
        try (InputStream is = ex.getRequestBody()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static void sendJson(HttpExchange ex, int status, String json) throws IOException {
        sendResponse(ex, status, json, "application/json; charset=utf-8");
    }

    private static void sendResponse(HttpExchange ex, int status, String body, String contentType) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", contentType);
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        ex.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
        if (status == 204) {
            ex.sendResponseHeaders(204, -1);
            return;
        }
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}
