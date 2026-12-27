package com.gradetracker.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Represents a student and their list of grades/scores.
 * Uses an ArrayList to store and manage subject scores dynamically.
 */
public class Student {
    private final int id;
    private String name;
    private String rollNumber;
    private final ArrayList<SubjectGrade> grades;

    public static class SubjectGrade {
        private String subject;
        private double score;

        public SubjectGrade(String subject, double score) {
            this.subject = subject;
            this.score = score;
        }

        public String getSubject() {
            return subject;
        }

        public void setSubject(String subject) {
            this.subject = subject;
        }

        public double getScore() {
            return score;
        }

        public void setScore(double score) {
            this.score = score;
        }
    }

    public Student(int id, String name, String rollNumber) {
        this.id = id;
        this.name = name;
        this.rollNumber = rollNumber;
        this.grades = new ArrayList<>();
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getRollNumber() {
        return rollNumber;
    }

    public void setRollNumber(String rollNumber) {
        this.rollNumber = rollNumber;
    }

    public List<SubjectGrade> getGrades() {
        return Collections.unmodifiableList(grades);
    }

    public void addGrade(String subject, double score) {
        validateScore(score);
        grades.add(new SubjectGrade(subject.trim(), score));
    }

    public void setGrades(List<SubjectGrade> newGrades) {
        grades.clear();
        if (newGrades != null) {
            for (SubjectGrade g : newGrades) {
                validateScore(g.getScore());
                grades.add(new SubjectGrade(g.getSubject().trim(), g.getScore()));
            }
        }
    }

    public boolean removeGradeAt(int index) {
        if (index < 0 || index >= grades.size()) {
            return false;
        }
        grades.remove(index);
        return true;
    }

    /**
     * Returns raw scores as a primitive double array for array-based calculations.
     */
    public double[] getScoresArray() {
        double[] arr = new double[grades.size()];
        for (int i = 0; i < grades.size(); i++) {
            arr[i] = grades.get(i).getScore();
        }
        return arr;
    }

    public double getAverage() {
        double[] scores = getScoresArray();
        if (scores.length == 0) {
            return 0.0;
        }
        double sum = 0.0;
        for (double s : scores) {
            sum += s;
        }
        return sum / scores.length;
    }

    public double getHighest() {
        double[] scores = getScoresArray();
        if (scores.length == 0) {
            return 0.0;
        }
        double max = scores[0];
        for (int i = 1; i < scores.length; i++) {
            if (scores[i] > max) {
                max = scores[i];
            }
        }
        return max;
    }

    public double getLowest() {
        double[] scores = getScoresArray();
        if (scores.length == 0) {
            return 0.0;
        }
        double min = scores[0];
        for (int i = 1; i < scores.length; i++) {
            if (scores[i] < min) {
                min = scores[i];
            }
        }
        return min;
    }

    public String getLetterGrade() {
        if (grades.isEmpty()) {
            return "N/A";
        }
        double avg = getAverage();
        if (avg >= 90.0) return "A";
        if (avg >= 80.0) return "B";
        if (avg >= 70.0) return "C";
        if (avg >= 60.0) return "D";
        return "F";
    }

    public boolean isPassing() {
        return !grades.isEmpty() && getAverage() >= 60.0;
    }

    private static void validateScore(double score) {
        if (Double.isNaN(score) || score < 0.0 || score > 100.0) {
            throw new IllegalArgumentException("Score must be between 0 and 100.");
        }
    }
}
