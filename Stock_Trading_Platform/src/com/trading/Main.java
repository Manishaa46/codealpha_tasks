package com.trading;

import com.trading.model.Stock;
import com.trading.model.Transaction;
import com.trading.model.User.Holding;
import com.trading.service.PersistenceService;
import com.trading.service.TradingService;
import com.trading.web.ApiServer;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Scanner;

/**
 * Entry point for ApexTrade Stock Trading Platform.
 * Launches the Java REST backend + Web UI and offers a synchronized console menu.
 */
public class Main {

    public static void main(String[] args) throws IOException {
        boolean consoleOnly = false;
        boolean noBrowser = false;
        for (String arg : args) {
            if ("--console".equalsIgnoreCase(arg)) consoleOnly = true;
            if ("--no-browser".equalsIgnoreCase(arg)) noBrowser = true;
        }

        Path dataFile = Paths.get("data", "portfolio_state.txt").toAbsolutePath().normalize();
        PersistenceService persistence = new PersistenceService(dataFile);
        TradingService service = new TradingService(persistence);

        if (consoleOnly) {
            runConsoleMenu(service);
            return;
        }

        Path webRoot = resolveWebRoot();
        ApiServer server = new ApiServer(service, webRoot);
        int port = server.start(8090);
        String url = "http://localhost:" + port;

        System.out.println("==========================================");
        System.out.println("  ApexTrade Stock Trading Backend Running");
        System.out.println("  Web UI: " + url);
        System.out.println("  Portfolio File: " + dataFile);
        System.out.println("==========================================");

        if (!noBrowser && Desktop.isDesktopSupported()) {
            try {
                Desktop.getDesktop().browse(URI.create(url));
            } catch (Exception ignored) {
                System.out.println("Open this URL in your browser: " + url);
            }
        }

        runConsoleMenu(service);
        server.stop();
        System.out.println("Trading server stopped. Portfolio saved.");
    }

    private static Path resolveWebRoot() {
        Path direct = Paths.get("web").toAbsolutePath().normalize();
        if (Files.isDirectory(direct)) {
            return direct;
        }
        return Paths.get("e:/Desktop/Student_Grade_Tracker/Stock_Trading_Platform/web")
                .toAbsolutePath().normalize();
    }

    private static void runConsoleMenu(TradingService service) {
        Scanner scanner = new Scanner(System.in);
        while (true) {
            System.out.println("\n--- Trading Console Menu ---");
            System.out.println("1. View Market Prices");
            System.out.println("2. View Portfolio & Holdings");
            System.out.println("3. Buy Stock");
            System.out.println("4. Sell Stock");
            System.out.println("5. Simulate Next Market Tick");
            System.out.println("0. Exit");
            System.out.print("Choose an option: ");

            if (!scanner.hasNextLine()) {
                try {
                    Thread.sleep(60_000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
                continue;
            }

            String choice = scanner.nextLine().trim();
            switch (choice) {
                case "1" -> {
                    System.out.printf("%-8s %-18s %-10s %-10s%n", "SYMBOL", "COMPANY", "PRICE", "CHANGE");
                    for (Stock s : service.getMarketStocks()) {
                        System.out.printf("%-8s %-18s $%-9.2f %+.2f%%%n",
                                s.getSymbol(), s.getCompanyName(), s.getCurrentPrice(), s.getChangePercent());
                    }
                }
                case "2" -> {
                    System.out.printf("Cash: $%.2f | Holdings: $%.2f | Total Equity: $%.2f (Return: %+.2f%%)%n",
                            service.getUser().getCashBalance(),
                            service.calculateHoldingsValue(),
                            service.calculateTotalEquity(),
                            service.calculateTotalReturnPercent());
                    for (Holding h : service.getUser().getHoldings()) {
                        System.out.printf("  %s: %d shares @ avg $%.2f%n",
                                h.getSymbol(), h.getShares(), h.getAverageCost());
                    }
                }
                case "3" -> executeConsoleTrade(scanner, service, Transaction.Type.BUY);
                case "4" -> executeConsoleTrade(scanner, service, Transaction.Type.SELL);
                case "5" -> {
                    service.tickMarket();
                    System.out.println("Market ticked and portfolio snapshot saved.");
                }
                case "0" -> {
                    return;
                }
                default -> System.out.println("Invalid option.");
            }
        }
    }

    private static void executeConsoleTrade(Scanner scanner, TradingService service, Transaction.Type type) {
        System.out.print("Stock Symbol (e.g., AAPL): ");
        String symbol = scanner.nextLine().trim().toUpperCase();
        System.out.print("Shares: ");
        try {
            int shares = Integer.parseInt(scanner.nextLine().trim());
            Transaction tx = service.executeTrade(type, symbol, shares);
            System.out.printf("Executed %s %d %s @ $%.2f (Total: $%.2f)%n",
                    tx.getType(), tx.getShares(), tx.getSymbol(), tx.getPricePerShare(), tx.getTotalAmount());
        } catch (Exception e) {
            System.out.println("Order rejected: " + e.getMessage());
        }
    }
}
