package com.gradetracker;

import com.gradetracker.model.Student;
import com.gradetracker.model.Student.SubjectGrade;
import com.gradetracker.service.GradeTrackerService;
import com.gradetracker.web.ApiServer;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/**
 * Entry point for Student Grade Tracker.
 * Launches the interactive Java HTTP backend + Web UI, and also offers a console menu.
 */
public class Main {

    public static void main(String[] args) throws IOException {
        boolean consoleOnly = false;
        boolean noBrowser = false;
        for (String arg : args) {
            if ("--console".equalsIgnoreCase(arg)) consoleOnly = true;
            if ("--no-browser".equalsIgnoreCase(arg)) noBrowser = true;
        }

        GradeTrackerService service = new GradeTrackerService();
        service.seedSampleData();

        if (consoleOnly) {
            runConsoleMenu(service);
            return;
        }

        Path webRoot = resolveWebRoot();
        ApiServer server = new ApiServer(service, webRoot);
        int port = server.start(8080);
        String url = "http://localhost:" + port;

        System.out.println("==========================================");
        System.out.println("  Student Grade Tracker Backend Running");
        System.out.println("  Web UI: " + url);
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
        System.out.println("Server stopped. Goodbye!");
    }

    private static Path resolveWebRoot() {
        Path direct = Paths.get("web").toAbsolutePath().normalize();
        if (Files.isDirectory(direct)) {
            return direct;
        }
        return Paths.get("e:/Desktop/Student_Grade_Tracker/web").toAbsolutePath().normalize();
    }

    private static void runConsoleMenu(GradeTrackerService service) {
        Scanner scanner = new Scanner(System.in);
        while (true) {
            System.out.println("\n--- Console Menu (synced live with Web UI) ---");
            System.out.println("1. View Summary Report");
            System.out.println("2. Add Student & Grades");
            System.out.println("3. Delete Student");
            System.out.println("0. Exit");
            System.out.print("Choose an option: ");

            if (!scanner.hasNextLine()) {
                // Non-interactive stdin (e.g., background server): keep running until terminated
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
                case "1" -> System.out.println("\n" + service.generateTextReport());
                case "2" -> addStudentInteractive(scanner, service);
                case "3" -> deleteStudentInteractive(scanner, service);
                case "0" -> {
                    return;
                }
                default -> System.out.println("Invalid option. Please enter 0, 1, 2, or 3.");
            }
        }
    }

    private static void addStudentInteractive(Scanner scanner, GradeTrackerService service) {
        System.out.print("Student Name: ");
        String name = scanner.nextLine().trim();
        System.out.print("Roll Number: ");
        String roll = scanner.nextLine().trim();

        List<SubjectGrade> grades = new ArrayList<>();
        while (true) {
            System.out.print("Subject name (or press Enter to finish): ");
            String subject = scanner.nextLine().trim();
            if (subject.isEmpty()) break;
            System.out.print("Score (0-100): ");
            try {
                double score = Double.parseDouble(scanner.nextLine().trim());
                grades.add(new SubjectGrade(subject, score));
            } catch (NumberFormatException e) {
                System.out.println("Invalid number, please try again.");
            }
        }
        try {
            Student s = service.addStudentWithGrades(name, roll, grades);
            System.out.printf("Added %s (ID: %d, Avg: %.2f)%n", s.getName(), s.getId(), s.getAverage());
        } catch (IllegalArgumentException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private static void deleteStudentInteractive(Scanner scanner, GradeTrackerService service) {
        System.out.print("Enter Student ID to delete: ");
        try {
            int id = Integer.parseInt(scanner.nextLine().trim());
            System.out.println(service.deleteStudent(id) ? "Student deleted." : "Student ID not found.");
        } catch (NumberFormatException e) {
            System.out.println("Invalid ID.");
        }
    }
}
