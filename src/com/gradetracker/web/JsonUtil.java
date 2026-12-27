package com.gradetracker.web;

import com.gradetracker.model.Student;
import com.gradetracker.model.Student.SubjectGrade;
import com.gradetracker.service.GradeTrackerService.ClassSummary;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Lightweight zero-dependency JSON parser and serializer for the Grade Tracker API.
 */
public final class JsonUtil {

    private JsonUtil() {}

    public static String escape(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }

    public static String studentToJson(Student s) {
        StringBuilder sb = new StringBuilder();
        sb.append("{");
        sb.append("\"id\":").append(s.getId()).append(",");
        sb.append("\"name\":\"").append(escape(s.getName())).append("\",");
        sb.append("\"rollNumber\":\"").append(escape(s.getRollNumber())).append("\",");
        sb.append("\"average\":").append(String.format(Locale.US, "%.2f", s.getAverage())).append(",");
        sb.append("\"highest\":").append(String.format(Locale.US, "%.2f", s.getHighest())).append(",");
        sb.append("\"lowest\":").append(String.format(Locale.US, "%.2f", s.getLowest())).append(",");
        sb.append("\"letterGrade\":\"").append(escape(s.getLetterGrade())).append("\",");
        sb.append("\"passing\":").append(s.isPassing()).append(",");
        sb.append("\"grades\":[");
        List<SubjectGrade> grades = s.getGrades();
        for (int i = 0; i < grades.size(); i++) {
            if (i > 0) sb.append(",");
            SubjectGrade g = grades.get(i);
            sb.append("{\"subject\":\"").append(escape(g.getSubject())).append("\",")
              .append("\"score\":").append(String.format(Locale.US, "%.2f", g.getScore())).append("}");
        }
        sb.append("]}");
        return sb.toString();
    }

    public static String studentsToJson(List<Student> students) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < students.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(studentToJson(students.get(i)));
        }
        sb.append("]");
        return sb.toString();
    }

    public static String summaryToJson(ClassSummary c) {
        return "{"
                + "\"totalStudents\":" + c.totalStudents + ","
                + "\"totalGrades\":" + c.totalGrades + ","
                + "\"classAverage\":" + String.format(Locale.US, "%.2f", c.classAverage) + ","
                + "\"highestScore\":" + String.format(Locale.US, "%.2f", c.highestScore) + ","
                + "\"highestStudentName\":\"" + escape(c.highestStudentName) + "\","
                + "\"lowestScore\":" + String.format(Locale.US, "%.2f", c.lowestScore) + ","
                + "\"lowestStudentName\":\"" + escape(c.lowestStudentName) + "\","
                + "\"passRate\":" + String.format(Locale.US, "%.1f", c.passRate) + ","
                + "\"gradeDistribution\":["
                + c.gradeDistribution[0] + ","
                + c.gradeDistribution[1] + ","
                + c.gradeDistribution[2] + ","
                + c.gradeDistribution[3] + ","
                + c.gradeDistribution[4]
                + "]"
                + "}";
    }

    public static String errorJson(String message) {
        return "{\"error\":\"" + escape(message) + "\"}";
    }

    // --- Recursive-descent JSON parser ---

    public static Map<String, Object> parseObject(String json) {
        Object val = new Parser(json).parseValue();
        if (!(val instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException("Expected JSON object.");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> typed = (Map<String, Object>) map;
        return typed;
    }

    public static List<SubjectGrade> parseGradesList(Object raw) {
        if (raw == null) {
            return List.of();
        }
        if (!(raw instanceof List<?> list)) {
            throw new IllegalArgumentException("Expected 'grades' array.");
        }
        List<SubjectGrade> result = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> map)) {
                throw new IllegalArgumentException("Each grade must be an object.");
            }
            Object subjObj = map.get("subject");
            Object scoreObj = map.get("score");
            if (subjObj == null || scoreObj == null) {
                throw new IllegalArgumentException("Grade must include 'subject' and 'score'.");
            }
            String subject = String.valueOf(subjObj).trim();
            if (subject.isEmpty()) {
                throw new IllegalArgumentException("Subject name cannot be empty.");
            }
            double score = toDouble(scoreObj);
            result.add(new SubjectGrade(subject, score));
        }
        return result;
    }

    public static double toDouble(Object obj) {
        if (obj instanceof Number n) {
            return n.doubleValue();
        }
        return Double.parseDouble(String.valueOf(obj));
    }

    private static final class Parser {
        private final String src;
        private int pos;

        Parser(String src) {
            this.src = src == null ? "" : src;
        }

        Object parseValue() {
            skipWhitespace();
            if (pos >= src.length()) {
                throw new IllegalArgumentException("Unexpected end of JSON.");
            }
            char c = src.charAt(pos);
            return switch (c) {
                case '{' -> parseObject();
                case '[' -> parseArray();
                case '"' -> parseString();
                case 't', 'f' -> parseBoolean();
                case 'n' -> parseNull();
                default -> parseNumber();
            };
        }

        Map<String, Object> parseObject() {
            expect('{');
            Map<String, Object> map = new LinkedHashMap<>();
            skipWhitespace();
            if (peek('}')) {
                pos++;
                return map;
            }
            while (true) {
                skipWhitespace();
                String key = parseString();
                skipWhitespace();
                expect(':');
                Object val = parseValue();
                map.put(key, val);
                skipWhitespace();
                if (peek('}')) {
                    pos++;
                    break;
                }
                expect(',');
            }
            return map;
        }

        List<Object> parseArray() {
            expect('[');
            List<Object> list = new ArrayList<>();
            skipWhitespace();
            if (peek(']')) {
                pos++;
                return list;
            }
            while (true) {
                list.add(parseValue());
                skipWhitespace();
                if (peek(']')) {
                    pos++;
                    break;
                }
                expect(',');
            }
            return list;
        }

        String parseString() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (pos < src.length()) {
                char c = src.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\') {
                    if (pos >= src.length()) {
                        throw new IllegalArgumentException("Unterminated escape in string.");
                    }
                    char esc = src.charAt(pos++);
                    switch (esc) {
                        case '"', '\\', '/' -> sb.append(esc);
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'u' -> {
                            String hex = src.substring(pos, Math.min(pos + 4, src.length()));
                            sb.append((char) Integer.parseInt(hex, 16));
                            pos += 4;
                        }
                        default -> throw new IllegalArgumentException("Invalid escape: \\" + esc);
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Unterminated JSON string.");
        }

        Boolean parseBoolean() {
            if (src.startsWith("true", pos)) {
                pos += 4;
                return Boolean.TRUE;
            }
            if (src.startsWith("false", pos)) {
                pos += 5;
                return Boolean.FALSE;
            }
            throw new IllegalArgumentException("Invalid boolean.");
        }

        Object parseNull() {
            if (src.startsWith("null", pos)) {
                pos += 4;
                return null;
            }
            throw new IllegalArgumentException("Invalid null.");
        }

        Number parseNumber() {
            int start = pos;
            if (peek('-')) pos++;
            while (pos < src.length() && Character.isDigit(src.charAt(pos))) pos++;
            boolean isFloat = false;
            if (peek('.')) {
                isFloat = true;
                pos++;
                while (pos < src.length() && Character.isDigit(src.charAt(pos))) pos++;
            }
            if (peek('e') || peek('E')) {
                isFloat = true;
                pos++;
                if (peek('+') || peek('-')) pos++;
                while (pos < src.length() && Character.isDigit(src.charAt(pos))) pos++;
            }
            String numStr = src.substring(start, pos);
            if (numStr.isEmpty()) {
                throw new IllegalArgumentException("Expected number at position " + start);
            }
            return isFloat ? Double.parseDouble(numStr) : Double.parseDouble(numStr);
        }

        void skipWhitespace() {
            while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) {
                pos++;
            }
        }

        boolean peek(char c) {
            return pos < src.length() && src.charAt(pos) == c;
        }

        void expect(char c) {
            if (pos >= src.length() || src.charAt(pos) != c) {
                throw new IllegalArgumentException("Expected '" + c + "' at position " + pos);
            }
            pos++;
        }
    }
}
