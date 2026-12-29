package com.mukies.enrollment.enrollment;

import jakarta.validation.constraints.NotNull;

public record EnrollmentRequest(@NotNull(message = "필수입니다.") Long courseId) {
}
