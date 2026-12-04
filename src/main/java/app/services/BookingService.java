package app.services;

import app.dao.BookingDAO;
import app.dao.LessonDAO;
import app.dao.StudentDAO;
import app.dto.BookingRequestDTO;
import app.entities.Booking;
import app.entities.Lesson;
import app.entities.Student;
import app.exceptions.ApiException;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class BookingService {

    private final BookingDAO bookingDAO;
    private final StudentDAO studentDAO;
    private final LessonDAO lessonDAO;

    public Booking createBooking(BookingRequestDTO request) {
        Booking booking = new Booking();

        setBookingDetails(booking, request);

        return bookingDAO.create(booking);
    }

    public Booking updateBooking(int id, BookingRequestDTO request) {
        Booking booking = getBooking(id);

        setBookingDetails(booking, request);

        return bookingDAO.update(booking);
    }

    public Booking getBooking(int id) {
        Booking booking = bookingDAO.getById(id);

        if (booking == null) {
            throw new ApiException(404, "Booking not found");
        }

        return booking;
    }

    private void setBookingDetails(Booking booking, BookingRequestDTO request) {
        Student student = studentDAO.getById(request.studentId());

        if (student == null) {
            throw new ApiException(404, "Student not found");
        }

        Lesson lesson = lessonDAO.getById(request.lessonId());

        if (lesson == null) {
            throw new ApiException(404, "Lesson not found");
        }

        boolean sameLesson = booking.getLesson() != null
                && booking.getLesson().getId() == request.lessonId();

        if (!sameLesson && bookingDAO.existsByLessonId(request.lessonId())) {
            throw new ApiException(400, "Lesson is already booked");
        }

        booking.setBookingTime(request.bookingTime());
        booking.setStudent(student);
        booking.setLesson(lesson);
    }
}