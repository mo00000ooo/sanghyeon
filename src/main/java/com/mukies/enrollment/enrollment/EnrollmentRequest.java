package com.mukies.enrollment.enrollment;

import jakarta.validation.constraints.NotNull;

public record EnrollmentRequest(@NotNull Long courseId) {
}
