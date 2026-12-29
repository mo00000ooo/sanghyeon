package com.mukies.enrollment.course;

import com.mukies.enrollment.common.ApiException;
import com.mukies.enrollment.common.ErrorCode;
import com.mukies.enrollment.common.PageQuery;
import com.mukies.enrollment.common.PageResponse;
import com.mukies.enrollment.department.DepartmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CourseService {

    private final CourseRepository courses;
    private final DepartmentRepository departments;

    CourseService(CourseRepository courses, DepartmentRepository departments) {
        this.courses = courses;
        this.departments = departments;
    }

    /** departmentId가 없으면 전체를 조회한다. */
    public PageResponse<CourseResponse> findAll(Long departmentId, PageQuery query) {
        if (departmentId == null) {
            return PageResponse.of(courses.findAll(query.toPageable()), CourseResponse::of);
        }
        // 빈 목록만 돌려주면 강좌가 없는 학과와 구분할 수 없다(Q-18).
        if (!departments.existsById(departmentId)) {
            throw new ApiException(ErrorCode.DEPARTMENT_NOT_FOUND);
        }
        return PageResponse.of(courses.findByDepartmentId(departmentId, query.toPageable()), CourseResponse::of);
    }

    public CourseResponse find(Long courseId) {
        return courses.findById(courseId)
                .map(CourseResponse::of)
                .orElseThrow(() -> new ApiException(ErrorCode.COURSE_NOT_FOUND));
    }
}
