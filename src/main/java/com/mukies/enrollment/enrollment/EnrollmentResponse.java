package com.mukies.enrollment.enrollment;

/** totalCredits는 이번 신청을 포함한 학점의 합이다. */
public record EnrollmentResponse(Long studentId, Long courseId, String courseName, int credits, int totalCredits) {
}
