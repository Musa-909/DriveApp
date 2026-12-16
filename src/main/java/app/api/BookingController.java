package app.api;

import app.dao.BookingDAO;
import app.dto.BookingRequestDTO;
import app.dto.BookingResponseDTO;
import app.entities.Booking;
import app.entities.Role;
import app.security.Filter;
import app.services.BookingService;
import io.javalin.http.Context;
import lombok.RequiredArgsConstructor;

import java.util.List;

@RequiredArgsConstructor
public class BookingController {

    private final BookingDAO bookingDAO;
    private final BookingService bookingService;
    private final Filter filter = new Filter();

    public void getAll(Context ctx) {
        filter.authorize(ctx, Role.INSTRUCTOR);

        List<BookingResponseDTO> bookings = bookingDAO.getAll()
                .stream()
                .map(this::toResponse)
                .toList();

        ctx.status(200);
        ctx.json(bookings);
    }

    public void getMyBookings(Context ctx) {
        filter.authorize(ctx, Role.STUDENT);

        int studentId = ctx.attribute("userId");

        List<BookingResponseDTO> bookings = bookingDAO.getByStudentId(studentId)
                .stream()
                .map(this::toResponse)
                .toList();

        ctx.status(200);
        ctx.json(bookings);
    }

    public void getById(Context ctx) {
        int id = getId(ctx);
        Booking booking = bookingService.getBooking(id);

        filter.authorizeStudent(ctx, booking.getStudent().getId());

        ctx.status(200);
        ctx.json(toResponse(booking));
    }

    public void create(Context ctx) {
        BookingRequestDTO request = getValidatedRequest(ctx);

        filter.authorizeStudent(ctx, request.studentId());

        Booking savedBooking = bookingService.createBooking(request);

        ctx.status(201);
        ctx.json(toResponse(savedBooking));
    }

    public void update(Context ctx) {
        filter.authorize(ctx, Role.INSTRUCTOR);

        int id = getId(ctx);
        BookingRequestDTO request = getValidatedRequest(ctx);
        Booking updatedBooking = bookingService.updateBooking(id, request);

        ctx.status(200);
        ctx.json(toResponse(updatedBooking));
    }

    public void delete(Context ctx) {
        int id = getId(ctx);
        Booking booking = bookingService.getBooking(id);

        filter.authorizeStudent(ctx, booking.getStudent().getId());

        bookingDAO.delete(id);
        ctx.status(204);
    }

    private int getId(Context ctx) {
        return ctx.pathParamAsClass("id", Integer.class)
                .check(id -> id > 0, "Id must be greater than 0")
                .get();
    }

    private BookingRequestDTO getValidatedRequest(Context ctx) {
        return ctx.bodyValidator(BookingRequestDTO.class)
                .check(request -> request.bookingTime() != null, "Booking time is required")
                .check(request -> request.studentId() > 0, "Student id must be greater than 0")
                .check(request -> request.lessonId() > 0, "Lesson id must be greater than 0")
                .get();
    }

    private BookingResponseDTO toResponse(Booking booking) {
        return new BookingResponseDTO(
                booking.getId(),
                booking.getBookingTime(),
                booking.getStudent().getId(),
                booking.getLesson().getId(),
                booking.getLesson().getLessonTime(),
                booking.getLesson().getDurationMinutes(),
                booking.getLesson().getLessonType(),
                booking.getLesson().getInstructor() != null ? booking.getLesson().getInstructor().getName() : null,
                booking.getStudent().getName()
        );
    }
}