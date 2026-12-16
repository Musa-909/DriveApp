package app.dto;

import app.entities.LessonType;

import java.time.LocalDateTime;

public record BookingResponseDTO(
        int id,
        LocalDateTime bookingTime,
        int studentId,
        int lessonId,
        LocalDateTime lessonTime,
        int durationMinutes,
        LessonType lessonType,
        String instructorName,
        String studentName
) {
}