package app.api;

import app.dao.InstructorDAOImpl;
import app.entities.Instructor;
import app.testutils.ApiTest;
import io.restassured.response.ValidatableResponse;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mindrot.jbcrypt.BCrypt;

import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;

public class BookingApiTest extends ApiTest {

    private static final String TEST_PASSWORD = "Test1234";
    private static final String BOOKING_TIME = "2027-03-15T14:00:00";

    private String testInstructorEmail;
    private int testInstructorId;

    private record TestStudent(int id, String token) {
    }

    @BeforeAll
    void createInstructorForTests() {
        testInstructorEmail = "booking-instructor-" + UUID.randomUUID() + "@test.dk";

        Instructor instructor = new Instructor(
                "Booking Test Instructor",
                testInstructorEmail,
                "22222222"
        );

        instructor.setPassword(BCrypt.hashpw(TEST_PASSWORD, BCrypt.gensalt()));
        Instructor savedInstructor = new InstructorDAOImpl(emf).create(instructor);
        testInstructorId = savedInstructor.getId();
    }

    @Test
    void createBookingWithoutJWTTest() {
        given()
                .contentType("application/json")
                .body(bookingBody(2, 4))
                .when()
                .post("/api/bookings")
                .then()
                .statusCode(401);
    }

    @Test
    void createBookingWithInvalidJWTTest() {
        given()
                .contentType("application/json")
                .header("Authorization", "Bearer ugyldigt.token.her")
                .body(bookingBody(2, 4))
                .when()
                .post("/api/bookings")
                .then()
                .statusCode(401);
    }

    @Test
    void createBookingWithValidJWTTest() {
        TestStudent student = createStudent();
        int lessonId = createLesson();

        postBooking(student.token(), student.id(), lessonId)
                .statusCode(201)
                .body("studentId", equalTo(student.id()))
                .body("lessonId", equalTo(lessonId));
    }

    @Test
    void cannotBookTheSameLessonTwiceTest() {
        TestStudent firstStudent = createStudent();
        TestStudent secondStudent = createStudent();
        int lessonId = createLesson();

        postBooking(firstStudent.token(), firstStudent.id(), lessonId)
                .statusCode(201);

        postBooking(secondStudent.token(), secondStudent.id(), lessonId)
                .statusCode(400)
                .body("message", equalTo("Lesson is already booked"));

        getMyBookings(secondStudent.token())
                .statusCode(200)
                .body("size()", equalTo(0));
    }

    @Test
    void createBookingForMissingLessonReturns404Test() {
        TestStudent student = createStudent();

        postBooking(student.token(), student.id(), Integer.MAX_VALUE)
                .statusCode(404)
                .body("message", equalTo("Lesson not found"));
    }

    @Test
    void createBookingForMissingStudentReturns404Test() {
        String instructorToken = instructorToken();
        int lessonId = createLesson();

        postBooking(instructorToken, Integer.MAX_VALUE, lessonId)
                .statusCode(404)
                .body("message", equalTo("Student not found"));
    }

    @Test
    void studentCanOnlySeeOwnBookingsTest() {
        TestStudent studentA = createStudent();
        TestStudent studentB = createStudent();
        int lessonId = createLesson();

        int bookingId = createBooking(studentA, lessonId);

        getMyBookings(studentA.token())
                .statusCode(200)
                .body("size()", equalTo(1))
                .body("[0].id", equalTo(bookingId))
                .body("[0].studentId", equalTo(studentA.id()))
                .body("[0].lessonId", equalTo(lessonId));

        getMyBookings(studentB.token())
                .statusCode(200)
                .body("size()", equalTo(0));
    }

    @Test
    void getMyBookingsWithoutJWTReturns401Test() {
        given()
                .when()
                .get("/api/bookings/me")
                .then()
                .statusCode(401);
    }

    @Test
    void instructorCannotUseStudentBookingsPageTest() {
        getMyBookings(instructorToken())
                .statusCode(403);
    }

    @Test
    void studentCannotCreateBookingForAnotherStudentTest() {
        TestStudent studentA = createStudent();
        TestStudent studentB = createStudent();
        int lessonId = createLesson();

        postBooking(studentA.token(), studentB.id(), lessonId)
                .statusCode(403);

        getMyBookings(studentB.token())
                .statusCode(200)
                .body("size()", equalTo(0));
    }

    @Test
    void studentCannotReadOrDeleteAnotherStudentsBookingTest() {
        TestStudent owner = createStudent();
        TestStudent otherStudent = createStudent();
        int bookingId = createBooking(owner, createLesson());

        given()
                .auth().oauth2(otherStudent.token())
                .when()
                .get("/api/bookings/" + bookingId)
                .then()
                .statusCode(403);

        given()
                .auth().oauth2(otherStudent.token())
                .when()
                .delete("/api/bookings/" + bookingId)
                .then()
                .statusCode(403);

        given()
                .auth().oauth2(owner.token())
                .when()
                .get("/api/bookings/" + bookingId)
                .then()
                .statusCode(200)
                .body("id", equalTo(bookingId));
    }

    @Test
    void onlyInstructorCanListAllBookingsTest() {
        TestStudent student = createStudent();
        int bookingId = createBooking(student, createLesson());

        given()
                .auth().oauth2(student.token())
                .when()
                .get("/api/bookings")
                .then()
                .statusCode(403);

        given()
                .auth().oauth2(instructorToken())
                .when()
                .get("/api/bookings")
                .then()
                .statusCode(200)
                .body("id", hasItem(bookingId));
    }

    @Test
    void onlyInstructorCanUpdateBookingTest() {
        TestStudent student = createStudent();
        int bookingId = createBooking(student, createLesson());
        int newLessonId = createLesson();

        Map<String, Object> updatedBooking = bookingBody(student.id(), newLessonId);

        given()
                .contentType("application/json")
                .auth().oauth2(student.token())
                .body(updatedBooking)
                .when()
                .put("/api/bookings/" + bookingId)
                .then()
                .statusCode(403);

        given()
                .contentType("application/json")
                .auth().oauth2(instructorToken())
                .body(updatedBooking)
                .when()
                .put("/api/bookings/" + bookingId)
                .then()
                .statusCode(200)
                .body("id", equalTo(bookingId))
                .body("lessonId", equalTo(newLessonId));

        getMyBookings(student.token())
                .statusCode(200)
                .body("[0].lessonId", equalTo(newLessonId));
    }

    @Test
    void studentCanCancelOwnBookingAndLessonCanBeBookedAgainTest() {
        TestStudent firstStudent = createStudent();
        TestStudent secondStudent = createStudent();
        int lessonId = createLesson();
        int bookingId = createBooking(firstStudent, lessonId);

        given()
                .auth().oauth2(firstStudent.token())
                .when()
                .delete("/api/bookings/" + bookingId)
                .then()
                .statusCode(204);

        getMyBookings(firstStudent.token())
                .statusCode(200)
                .body("size()", equalTo(0));

        postBooking(secondStudent.token(), secondStudent.id(), lessonId)
                .statusCode(201)
                .body("studentId", equalTo(secondStudent.id()))
                .body("lessonId", equalTo(lessonId));
    }

    private TestStudent createStudent() {
        String email = "booking-student-" + UUID.randomUUID() + "@test.dk";

        int studentId = given()
                .contentType("application/json")
                .body(Map.of(
                        "name", "Booking Test Student",
                        "email", email,
                        "phoneNumber", "12345678",
                        "password", TEST_PASSWORD
                ))
                .when()
                .post("/api/students")
                .then()
                .statusCode(201)
                .extract()
                .path("id");

        String token = login("/api/students/login", email);
        return new TestStudent(studentId, token);
    }

    private String instructorToken() {
        return login("/api/instructors/login", testInstructorEmail);
    }

    private String login(String endpoint, String email) {
        return given()
                .contentType("application/json")
                .body(Map.of(
                        "email", email,
                        "password", TEST_PASSWORD
                ))
                .when()
                .post(endpoint)
                .then()
                .statusCode(200)
                .extract()
                .path("token");
    }

    private int createLesson() {
        return given()
                .contentType("application/json")
                .auth().oauth2(instructorToken())
                .body(Map.of(
                        "lessonTime", BOOKING_TIME,
                        "durationMinutes", 60,
                        "lessonType", "PRACTICAL",
                        "instructorId", testInstructorId
                ))
                .when()
                .post("/api/lessons")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
    }

    private Map<String, Object> bookingBody(int studentId, int lessonId) {
        return Map.of(
                "bookingTime", BOOKING_TIME,
                "studentId", studentId,
                "lessonId", lessonId
        );
    }

    private ValidatableResponse postBooking(String token, int studentId, int lessonId) {
        return given()
                .contentType("application/json")
                .auth().oauth2(token)
                .body(bookingBody(studentId, lessonId))
                .when()
                .post("/api/bookings")
                .then();
    }

    private int createBooking(TestStudent student, int lessonId) {
        return postBooking(student.token(), student.id(), lessonId)
                .statusCode(201)
                .extract()
                .path("id");
    }

    private ValidatableResponse getMyBookings(String token) {
        return given()
                .auth().oauth2(token)
                .when()
                .get("/api/bookings/me")
                .then();
    }
}