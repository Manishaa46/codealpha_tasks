package com.gradetracker.test;

import com.gradetracker.model.Student;
import com.gradetracker.model.Student.SubjectGrade;
import com.gradetracker.service.GradeTrackerService;
import com.gradetracker.service.GradeTrackerService.ClassSummary;
import com.gradetracker.web.JsonUtil;

import java.util.List;
import java.util.Map;

/**
 * Self-contained test suite verifying Student, GradeTrackerService, and JsonUtil.
 */
public class GradeTrackerTest {

    public static void main(String[] args) {
        testStudentCalculations();
        testClassSummaryAndCrud();
        testValidation();
        testJsonRoundTrip();
        System.out.println("ALL TESTS PASSED (4/4 test groups).");
    }

    private static void testStudentCalculations() {
        Student s = new Student(1, "Test Student", "T-01");
        s.addGrade("Math", 80);
        s.addGrade("Science", 95);
        s.addGrade("English", 70);

        assertClose(81.6666, s.getAverage(), 0.01, "Student average");
        assertClose(95.0, s.getHighest(), 0.001, "Student highest");
        assertClose(70.0, s.getLowest(), 0.001, "Student lowest");
        assertEquals("B", s.getLetterGrade(), "Student letter grade");
        assertTrue(s.isPassing(), "Student passing");
    }

    private static void testClassSummaryAndCrud() {
        GradeTrackerService service = new GradeTrackerService();
        Student a = service.addStudentWithGrades("Alice", "R-1", List.of(
                new SubjectGrade("Math", 90),
                new SubjectGrade("CS", 100)
        ));
        Student b = service.addStudentWithGrades("Bob", "R-2", List.of(
                new SubjectGrade("Math", 50),
                new SubjectGrade("CS", 60)
        ));

        ClassSummary summary = service.getClassSummary();
        assertEquals(2, summary.totalStudents, "Total students");
        assertEquals(4, summary.totalGrades, "Total grades");
        assertClose(75.0, summary.classAverage, 0.01, "Class average");
        assertClose(100.0, summary.highestScore, 0.001, "Highest score");
        assertEquals("Alice", summary.highestStudentName, "Highest student");
        assertClose(50.0, summary.lowestScore, 0.001, "Lowest score");
        assertEquals("Bob", summary.lowestStudentName, "Lowest student");
        assertClose(50.0, summary.passRate, 0.01, "Pass rate");

        service.addGradeToStudent(b.getId(), "Physics", 80);
        assertEquals(3, service.getStudentById(b.getId()).getGrades().size(), "Added grade count");

        assertTrue(service.deleteStudent(a.getId()), "Delete student");
        assertEquals(1, service.getAllStudents().size(), "Remaining students");
        assertTrue(service.generateTextReport().contains("Bob"), "Report contains Bob");
    }

    private static void testValidation() {
        GradeTrackerService service = new GradeTrackerService();
        boolean threw = false;
        try {
            service.addStudentWithGrades("Bad", "R-3", List.of(new SubjectGrade("Math", 105)));
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assertTrue(threw, "Score > 100 must throw");
    }

    private static void testJsonRoundTrip() {
        String payload = "{\"name\":\"Priya\",\"rollNumber\":\"CS-109\",\"grades\":[{\"subject\":\"Java\",\"score\":92.5}]}";
        Map<String, Object> parsed = JsonUtil.parseObject(payload);
        assertEquals("Priya", String.valueOf(parsed.get("name")), "JSON name");
        List<SubjectGrade> grades = JsonUtil.parseGradesList(parsed.get("grades"));
        assertEquals(1, grades.size(), "Parsed grades size");
        assertClose(92.5, grades.get(0).getScore(), 0.001, "Parsed score");
    }

    private static void assertClose(double expected, double actual, double eps, String label) {
        if (Math.abs(expected - actual) > eps) {
            throw new AssertionError(label + ": expected " + expected + " but got " + actual);
        }
    }

    private static void assertEquals(Object expected, Object actual, String label) {
        if (!expected.equals(actual)) {
            throw new AssertionError(label + ": expected " + expected + " but got " + actual);
        }
    }

    private static void assertTrue(boolean cond, String label) {
        if (!cond) {
            throw new AssertionError(label + ": expected true");
        }
    }
}
