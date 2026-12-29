package com.mukies.enrollment.enrollment;

import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/students/{studentId}")
public class EnrollmentController {

    private final EnrollmentService service;

    EnrollmentController(EnrollmentService service) {
        this.service = service;
    }

    @PostMapping("/enrollments")
    public ResponseEntity<EnrollmentResponse> enroll(
            @PathVariable Long studentId, @Valid @RequestBody EnrollmentRequest request) {
        EnrollmentResponse response = service.enroll(studentId, request.courseId());
        URI location = URI.create("/students/" + studentId + "/enrollments/" + request.courseId());
        return ResponseEntity.created(location).body(response);
    }

    @DeleteMapping("/enrollments/{courseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable Long studentId, @PathVariable Long courseId) {
        service.cancel(studentId, courseId);
    }

    @GetMapping("/timetable")
    public TimetableResponse timetable(@PathVariable Long studentId) {
        return service.timetable(studentId);
    }
}
