package com.gradetracker.service;

import com.gradetracker.model.Student;
import com.gradetracker.model.Student.SubjectGrade;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Core backend service managing students and grade analytics using ArrayLists and arrays.
 */
public class GradeTrackerService {
    private final ArrayList<Student> students = new ArrayList<>();
    private final AtomicInteger idGenerator = new AtomicInteger(1001);

    public static class ClassSummary {
        public final int totalStudents;
        public final int totalGrades;
        public final double classAverage;
        public final double highestScore;
        public final String highestStudentName;
        public final double lowestScore;
        public final String lowestStudentName;
        public final double passRate;
        public final int[] gradeDistribution; // [A, B, C, D, F]

        public ClassSummary(
                int totalStudents,
                int totalGrades,
                double classAverage,
                double highestScore,
                String highestStudentName,
                double lowestScore,
                String lowestStudentName,
                double passRate,
                int[] gradeDistribution) {
            this.totalStudents = totalStudents;
            this.totalGrades = totalGrades;
            this.classAverage = classAverage;
            this.highestScore = highestScore;
            this.highestStudentName = highestStudentName;
            this.lowestScore = lowestScore;
            this.lowestStudentName = lowestStudentName;
            this.passRate = passRate;
            this.gradeDistribution = gradeDistribution;
        }
    }

    public synchronized void seedSampleData() {
        if (!students.isEmpty()) {
            return;
        }
        addStudentWithGrades("Aarav Sharma", "CS-101", List.of(
                new SubjectGrade("Mathematics", 94),
                new SubjectGrade("Data Structures", 91),
                new SubjectGrade("Operating Systems", 88),
                new SubjectGrade("Web Engineering", 96)
        ));
        addStudentWithGrades("Maya Lin", "CS-102", List.of(
                new SubjectGrade("Mathematics", 85),
                new SubjectGrade("Data Structures", 89),
                new SubjectGrade("Operating Systems", 82),
                new SubjectGrade("Web Engineering", 90)
        ));
        addStudentWithGrades("Lucas Vance", "CS-103", List.of(
                new SubjectGrade("Mathematics", 72),
                new SubjectGrade("Data Structures", 68),
                new SubjectGrade("Operating Systems", 75),
                new SubjectGrade("Web Engineering", 79)
        ));
        addStudentWithGrades("Sofia Patel", "CS-104", List.of(
                new SubjectGrade("Mathematics", 98),
                new SubjectGrade("Data Structures", 95),
                new SubjectGrade("Operating Systems", 93),
                new SubjectGrade("Web Engineering", 97)
        ));
        addStudentWithGrades("Ethan Brooks", "CS-105", List.of(
                new SubjectGrade("Mathematics", 54),
                new SubjectGrade("Data Structures", 61),
                new SubjectGrade("Operating Systems", 58),
                new SubjectGrade("Web Engineering", 64)
        ));
    }

    public synchronized List<Student> getAllStudents() {
        return Collections.unmodifiableList(new ArrayList<>(students));
    }

    public synchronized Student getStudentById(int id) {
        for (Student s : students) {
            if (s.getId() == id) {
                return s;
            }
        }
        return null;
    }

    public synchronized Student addStudentWithGrades(String name, String rollNumber, List<SubjectGrade> grades) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Student name cannot be empty.");
        }
        String cleanRoll = (rollNumber == null || rollNumber.trim().isEmpty())
                ? "STU-" + idGenerator.get()
                : rollNumber.trim();
        Student student = new Student(idGenerator.getAndIncrement(), name.trim(), cleanRoll);
        if (grades != null) {
            student.setGrades(grades);
        }
        students.add(student);
        return student;
    }

    public synchronized Student updateStudent(int id, String name, String rollNumber, List<SubjectGrade> grades) {
        Student student = getStudentById(id);
        if (student == null) {
            return null;
        }
        if (name != null && !name.trim().isEmpty()) {
            student.setName(name.trim());
        }
        if (rollNumber != null && !rollNumber.trim().isEmpty()) {
            student.setRollNumber(rollNumber.trim());
        }
        if (grades != null) {
            student.setGrades(grades);
        }
        return student;
    }

    public synchronized Student addGradeToStudent(int id, String subject, double score) {
        Student student = getStudentById(id);
        if (student == null) {
            return null;
        }
        if (subject == null || subject.trim().isEmpty()) {
            throw new IllegalArgumentException("Subject name cannot be empty.");
        }
        student.addGrade(subject, score);
        return student;
    }

    public synchronized boolean deleteStudent(int id) {
        for (int i = 0; i < students.size(); i++) {
            if (students.get(i).getId() == id) {
                students.remove(i);
                return true;
            }
        }
        return false;
    }

    public synchronized void clearAll() {
        students.clear();
    }

    /**
     * Computes aggregate class statistics across all students and scores.
     */
    public synchronized ClassSummary getClassSummary() {
        int totalStudents = students.size();
        int[] distribution = new int[5]; // [A, B, C, D, F]

        if (totalStudents == 0) {
            return new ClassSummary(0, 0, 0.0, 0.0, "N/A", 0.0, "N/A", 0.0, distribution);
        }

        double totalScoreSum = 0.0;
        int totalGrades = 0;
        double highestScore = -1.0;
        String highestStudentName = "N/A";
        double lowestScore = 101.0;
        String lowestStudentName = "N/A";
        int gradedStudents = 0;
        int passingStudents = 0;

        for (Student s : students) {
            double[] scores = s.getScoresArray();
            if (scores.length > 0) {
                gradedStudents++;
                if (s.isPassing()) {
                    passingStudents++;
                }
                switch (s.getLetterGrade()) {
                    case "A" -> distribution[0]++;
                    case "B" -> distribution[1]++;
                    case "C" -> distribution[2]++;
                    case "D" -> distribution[3]++;
                    default -> distribution[4]++;
                }
            }

            for (double score : scores) {
                totalScoreSum += score;
                totalGrades++;
                if (score > highestScore) {
                    highestScore = score;
                    highestStudentName = s.getName();
                }
                if (score < lowestScore) {
                    lowestScore = score;
                    lowestStudentName = s.getName();
                }
            }
        }

        double classAverage = totalGrades > 0 ? totalScoreSum / totalGrades : 0.0;
        if (totalGrades == 0) {
            highestScore = 0.0;
            lowestScore = 0.0;
        }
        double passRate = gradedStudents > 0 ? (passingStudents * 100.0) / gradedStudents : 0.0;

        return new ClassSummary(
                totalStudents,
                totalGrades,
                classAverage,
                highestScore,
                highestStudentName,
                lowestScore,
                lowestStudentName,
                passRate,
                distribution
        );
    }

    /**
     * Generates a formatted plain-text summary report of all students.
     */
    public synchronized String generateTextReport() {
        ClassSummary summary = getClassSummary();
        StringBuilder sb = new StringBuilder();
        sb.append("================================================================================\n");
        sb.append("                        STUDENT GRADE TRACKER - SUMMARY REPORT                  \n");
        sb.append("================================================================================\n");
        sb.append(String.format("Total Students : %d%n", summary.totalStudents));
        sb.append(String.format("Total Scores   : %d%n", summary.totalGrades));
        sb.append(String.format("Class Average  : %.2f%%%n", summary.classAverage));
        sb.append(String.format("Highest Score  : %.2f (%s)%n", summary.highestScore, summary.highestStudentName));
        sb.append(String.format("Lowest Score   : %.2f (%s)%n", summary.lowestScore, summary.lowestStudentName));
        sb.append(String.format("Pass Rate      : %.1f%%%n", summary.passRate));
        sb.append("--------------------------------------------------------------------------------\n");
        sb.append(String.format("%-6s %-22s %-10s %-8s %-8s %-8s %-6s%n",
                "ID", "Student Name", "Roll No", "Avg", "High", "Low", "Grade"));
        sb.append("--------------------------------------------------------------------------------\n");

        List<Student> sorted = new ArrayList<>(students);
        sorted.sort(Comparator.comparingDouble(Student::getAverage).reversed());

        for (Student s : sorted) {
            sb.append(String.format("%-6d %-22s %-10s %-8.2f %-8.2f %-8.2f %-6s%n",
                    s.getId(),
                    truncate(s.getName(), 21),
                    truncate(s.getRollNumber(), 9),
                    s.getAverage(),
                    s.getHighest(),
                    s.getLowest(),
                    s.getLetterGrade()));
        }
        sb.append("================================================================================\n");
        return sb.toString();
    }

    private static String truncate(String text, int maxLen) {
        if (text.length() <= maxLen) {
            return text;
        }
        return text.substring(0, maxLen - 1) + "…";
    }
}
