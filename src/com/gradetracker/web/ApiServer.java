package com.gradetracker.web;

import com.gradetracker.model.Student;
import com.gradetracker.model.Student.SubjectGrade;
import com.gradetracker.service.GradeTrackerService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Embedded Java HTTP server serving the interactive web UI and REST API.
 */
public class ApiServer {
    private final GradeTrackerService service;
    private final Path webRoot;
    private HttpServer server;
    private int port;

    public ApiServer(GradeTrackerService service, Path webRoot) {
        this.service = service;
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

        server.createContext("/api/students", this::handleStudents);
        server.createContext("/api/summary", this::handleSummary);
        server.createContext("/api/report", this::handleReport);
        server.createContext("/api/seed", this::handleSeed);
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

    public int getPort() {
        return port;
    }

    private void handleStudents(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod();
        String path = ex.getRequestURI().getPath();

        try {
            if ("OPTIONS".equalsIgnoreCase(method)) {
                sendResponse(ex, 204, "", "text/plain");
                return;
            }

            if ("/api/students".equals(path) || "/api/students/".equals(path)) {
                if ("GET".equalsIgnoreCase(method)) {
                    sendJson(ex, 200, JsonUtil.studentsToJson(service.getAllStudents()));
                } else if ("POST".equalsIgnoreCase(method)) {
                    Map<String, Object> body = JsonUtil.parseObject(readBody(ex));
                    String name = body.get("name") == null ? "" : String.valueOf(body.get("name"));
                    String roll = body.get("rollNumber") == null ? "" : String.valueOf(body.get("rollNumber"));
                    List<SubjectGrade> grades = JsonUtil.parseGradesList(body.get("grades"));
                    Student created = service.addStudentWithGrades(name, roll, grades);
                    sendJson(ex, 201, JsonUtil.studentToJson(created));
                } else if ("DELETE".equalsIgnoreCase(method)) {
                    service.clearAll();
                    sendJson(ex, 200, "{\"cleared\":true}");
                } else {
                    sendJson(ex, 405, JsonUtil.errorJson("Method not allowed."));
                }
                return;
            }

            // Routes: /api/students/{id} or /api/students/{id}/grades
            String remainder = path.substring("/api/students/".length());
            String[] parts = remainder.split("/");
            int id = Integer.parseInt(parts[0]);

            if (parts.length == 2 && "grades".equals(parts[1]) && "POST".equalsIgnoreCase(method)) {
                Map<String, Object> body = JsonUtil.parseObject(readBody(ex));
                String subject = body.get("subject") == null ? "" : String.valueOf(body.get("subject"));
                double score = JsonUtil.toDouble(body.get("score"));
                Student updated = service.addGradeToStudent(id, subject, score);
                if (updated == null) {
                    sendJson(ex, 404, JsonUtil.errorJson("Student not found."));
                } else {
                    sendJson(ex, 200, JsonUtil.studentToJson(updated));
                }
                return;
            }

            if (parts.length == 1) {
                if ("GET".equalsIgnoreCase(method)) {
                    Student s = service.getStudentById(id);
                    if (s == null) {
                        sendJson(ex, 404, JsonUtil.errorJson("Student not found."));
                    } else {
                        sendJson(ex, 200, JsonUtil.studentToJson(s));
                    }
                } else if ("PUT".equalsIgnoreCase(method)) {
                    Map<String, Object> body = JsonUtil.parseObject(readBody(ex));
                    String name = body.get("name") == null ? null : String.valueOf(body.get("name"));
                    String roll = body.get("rollNumber") == null ? null : String.valueOf(body.get("rollNumber"));
                    List<SubjectGrade> grades = body.containsKey("grades")
                            ? JsonUtil.parseGradesList(body.get("grades"))
                            : null;
                    Student updated = service.updateStudent(id, name, roll, grades);
                    if (updated == null) {
                        sendJson(ex, 404, JsonUtil.errorJson("Student not found."));
                    } else {
                        sendJson(ex, 200, JsonUtil.studentToJson(updated));
                    }
                } else if ("DELETE".equalsIgnoreCase(method)) {
                    if (service.deleteStudent(id)) {
                        sendJson(ex, 200, "{\"deleted\":true}");
                    } else {
                        sendJson(ex, 404, JsonUtil.errorJson("Student not found."));
                    }
                } else {
                    sendJson(ex, 405, JsonUtil.errorJson("Method not allowed."));
                }
                return;
            }

            sendJson(ex, 404, JsonUtil.errorJson("Endpoint not found."));
        } catch (NumberFormatException nfe) {
            sendJson(ex, 400, JsonUtil.errorJson("Invalid numeric value."));
        } catch (IllegalArgumentException iae) {
            sendJson(ex, 400, JsonUtil.errorJson(iae.getMessage()));
        } catch (Exception e) {
            sendJson(ex, 500, JsonUtil.errorJson("Server error: " + e.getMessage()));
        }
    }

    private void handleSummary(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, JsonUtil.errorJson("Method not allowed."));
            return;
        }
        sendJson(ex, 200, JsonUtil.summaryToJson(service.getClassSummary()));
    }

    private void handleReport(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, JsonUtil.errorJson("Method not allowed."));
            return;
        }
        sendResponse(ex, 200, service.generateTextReport(), "text/plain; charset=utf-8");
    }

    private void handleSeed(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, JsonUtil.errorJson("Method not allowed."));
            return;
        }
        service.seedSampleData();
        sendJson(ex, 200, JsonUtil.studentsToJson(service.getAllStudents()));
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
        if (name.endsWith(".svg")) return "image/svg+xml";
        if (name.endsWith(".png")) return "image/png";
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
        ex.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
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
