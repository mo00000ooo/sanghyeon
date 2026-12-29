package com.mukies.enrollment.enrollment;

import static com.mukies.enrollment.support.TestFixtures.time;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.mukies.enrollment.course.Course;
import com.mukies.enrollment.course.CourseRepository;
import com.mukies.enrollment.course.CourseTime;
import com.mukies.enrollment.department.Department;
import com.mukies.enrollment.student.Student;
import com.mukies.enrollment.support.TestFixtures;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.DayOfWeek;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 실제 HTTP 요청을 동시에 보내, 어떤 순서로 처리되어도 3장의 조건(I)이 지켜지는지 확인한다. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(TestFixtures.class)
class EnrollmentConcurrencyTest {

    @LocalServerPort
    int port;
    @Autowired
    TestFixtures fixtures;
    @Autowired
    CourseRepository courses;
    @Autowired
    EnrollmentRepository enrollments;
    @Autowired
    EntityManager em;
    @Autowired
    PlatformTransactionManager transactionManager;

    final HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    Department department;

    @BeforeEach
    void setUp() {
        department = fixtures.department("컴퓨터공학과");
    }

    @Test
    void 한_자리_남은_강좌에_100명이_동시에_신청하면_1명만_성공한다() throws Exception {
        Course course = course(3, 30, slot(0));
        for (Student student : students(29)) {
            assertThat(send(enroll(student, course)).status()).isEqualTo(201);
        }

        List<Reply> replies = sendTogether(students(100).stream().map(s -> enroll(s, course)).toList());

        assertReplies(replies, 201, 1, "COURSE_FULL", 99);
        assertSeats(course, 30);
    }

    @Test
    void 정원이_30명인_강좌에_100명이_동시에_신청하면_30명만_성공한다() throws Exception {
        Course course = course(3, 30, slot(0));

        List<Reply> replies = sendTogether(students(100).stream().map(s -> enroll(s, course)).toList());

        assertReplies(replies, 201, 30, "COURSE_FULL", 70);
        assertSeats(course, 30);
    }

    @Test
    void 십오_학점인_학생이_3학점_강좌를_동시에_신청하면_18학점까지만_성공한다() throws Exception {
        Student student = fixtures.student(department);
        assertThat(send(enroll(student, course(15, 30, slot(0)))).status()).isEqualTo(201);
        List<Course> targets = IntStream.rangeClosed(1, 10).mapToObj(i -> course(3, 30, slot(i))).toList();

        List<Reply> replies = sendTogether(targets.stream().map(c -> enroll(student, c)).toList());

        assertReplies(replies, 201, 1, "CREDIT_LIMIT_EXCEEDED", 9);
        assertThat(enrollments.findByStudentId(student.getId()))
                .extracting(e -> e.getCourse().getCredits()).containsExactlyInAnyOrder(15, 3);
        assertOnlyOneSeatTaken(targets);
    }

    @Test
    void 한_학생이_시간이_겹치는_강좌를_동시에_신청하면_1개만_성공한다() throws Exception {
        Student student = fixtures.student(department);
        List<Course> targets = IntStream.range(0, 10).mapToObj(i -> course(1, 30, slot(0))).toList();

        List<Reply> replies = sendTogether(targets.stream().map(c -> enroll(student, c)).toList());

        assertReplies(replies, 201, 1, "SCHEDULE_CONFLICT", 9);
        assertThat(enrollments.findByStudentId(student.getId())).hasSize(1);
        assertOnlyOneSeatTaken(targets);
    }

    @Test
    void 한_학생이_같은_강좌를_동시에_여러_번_신청하면_1번만_성공한다() throws Exception {
        Student student = fixtures.student(department);
        Course course = course(3, 30, slot(0));

        List<Reply> replies = sendTogether(Collections.nCopies(20, enroll(student, course)));

        assertReplies(replies, 201, 1, "ALREADY_ENROLLED", 19);
        assertSeats(course, 1);
    }

    @Test
    void 같은_취소를_동시에_여러_번_보내면_1번만_성공한다() throws Exception {
        Course course = course(3, 30, slot(0));
        List<Student> enrolled = students(5);
        for (Student student : enrolled) {
            assertThat(send(enroll(student, course)).status()).isEqualTo(201);
        }

        List<Reply> replies = sendTogether(Collections.nCopies(20, cancel(enrolled.getFirst(), course)));

        assertReplies(replies, 204, 1, "ENROLLMENT_NOT_FOUND", 19);
        assertSeats(course, 4);
    }

    @Test
    void 신청과_취소가_섞여도_교착_없이_끝나고_인원이_맞다() throws Exception {
        int capacity = 10;
        List<Course> targets = IntStream.range(0, 4).mapToObj(i -> course(3, capacity, slot(i))).toList();
        List<Student> students = students(40);
        // 절반은 이미 신청한 상태로 시작해, 취소로 생긴 자리를 다른 학생과 다투게 한다.
        for (int i = 0; i < 20; i++) {
            assertThat(send(enroll(students.get(i), targets.get(i % 4))).status()).isEqualTo(201);
        }
        List<HttpRequest> requests = new ArrayList<>();
        for (Student student : students) {
            for (Course course : targets) {
                requests.add(enroll(student, course));
                requests.add(cancel(student, course));
            }
        }
        Collections.shuffle(requests);

        List<Reply> replies = sendTogether(requests);

        assertThat(replies).allSatisfy(reply -> assertThat(reply.outcome())
                .isIn("201", "204", "COURSE_FULL", "ALREADY_ENROLLED", "ENROLLMENT_NOT_FOUND"));
        long expected = 20 + count(replies, "201") - count(replies, "204");
        assertThat(targets.stream().mapToLong(c -> enrollments.countByCourseId(c.getId())).sum()).isEqualTo(expected);
        assertThat(targets).allSatisfy(course -> {
            int enrolled = enrolledOf(course);
            assertThat(enrolled).isBetween(0, capacity);
            assertThat(enrollments.countByCourseId(course.getId())).isEqualTo(enrolled);
        });
    }

    @Test
    void 강좌_락을_제때_얻지_못하면_503과_재시도_시간을_돌려준다() throws Exception {
        Student student = fixtures.student(department);
        Course course = course(3, 30, slot(0));

        assertBusyWhileLocked(Course.class, course.getId(), student, course);
    }

    @Test
    void 학생_락을_제때_얻지_못하면_503과_재시도_시간을_돌려준다() throws Exception {
        Student student = fixtures.student(department);
        Course course = course(3, 30, slot(0));

        assertBusyWhileLocked(Student.class, student.getId(), student, course);
    }

    /** 락을 기다리는 요청이 DB 연결 20개를 모두 쓰면, 나머지는 락이 아니라 연결을 기다리다 503을 받는다. */
    @Test
    void 강좌가_잠긴_동안_몰린_신청은_모두_503으로_끝나고_인원이_그대로다() throws Exception {
        Course course = course(3, 30, slot(0));
        List<HttpRequest> requests = students(100).stream().map(s -> enroll(s, course)).toList();

        whileLocked(Course.class, course.getId(), () -> {
            assertThat(sendTogether(requests)).extracting(Reply::outcome).containsOnly("SERVER_BUSY");
        });

        assertSeats(course, 0);
    }

    /** 다른 트랜잭션이 행을 잠근 동안에는 503이고, 락이 풀리면 같은 요청이 성공하는지 확인한다. */
    private void assertBusyWhileLocked(Class<?> type, Long id, Student student, Course course)
            throws Exception {
        whileLocked(type, id, () -> {
            HttpResponse<String> response = exchange(enroll(student, course));
            assertThat(response.statusCode()).isEqualTo(503);
            assertThat(Reply.of(response).outcome()).isEqualTo("SERVER_BUSY");
            assertThat(response.headers().firstValue("Retry-After")).hasValue("1");
            assertSeats(course, 0);
        });
        assertThat(send(enroll(student, course)).status()).isEqualTo(201);
        assertSeats(course, 1);
    }

    private interface Action {

        void run() throws Exception;
    }

    private void whileLocked(Class<?> type, Long id, Action action) throws Exception {
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
            Future<?> holder = executor.submit(() -> new TransactionTemplate(transactionManager)
                    .executeWithoutResult(tx -> {
                        em.find(type, id, LockModeType.PESSIMISTIC_WRITE);
                        locked.countDown();
                        await(release);
                    }));
            try {
                await(locked);
                action.run();
            } finally {
                release.countDown();
            }
            holder.get();
        }
    }

    /** 모든 스레드가 준비된 뒤에 한꺼번에 출발시킨다. */
    private List<Reply> sendTogether(List<HttpRequest> requests) throws Exception {
        CountDownLatch ready = new CountDownLatch(requests.size());
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(requests.size())) {
            List<Future<Reply>> futures = requests.stream()
                    .map(request -> executor.submit(() -> {
                        ready.countDown();
                        await(start);
                        return send(request);
                    }))
                    .toList();
            await(ready);
            start.countDown();

            List<Reply> replies = new ArrayList<>();
            for (Future<Reply> future : futures) {
                replies.add(future.get());
            }
            return replies;
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            assertThat(latch.await(10, TimeUnit.SECONDS)).isTrue();
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private Reply send(HttpRequest request) throws Exception {
        return Reply.of(exchange(request));
    }

    private HttpResponse<String> exchange(HttpRequest request) throws Exception {
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest enroll(Student student, Course course) {
        return request("/students/%d/enrollments".formatted(student.getId()))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"courseId\": %d}".formatted(course.getId())))
                .build();
    }

    private HttpRequest cancel(Student student, Course course) {
        return request("/students/%d/enrollments/%d".formatted(student.getId(), course.getId())).DELETE().build();
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).timeout(Duration.ofSeconds(20));
    }

    private List<Student> students(int count) {
        return Stream.generate(() -> fixtures.student(department)).limit(count).toList();
    }

    private Course course(int credits, int capacity, CourseTime... times) {
        return fixtures.course(department, credits, capacity, times);
    }

    /** 번호가 다르면 서로 겹치지 않는 강의 시간. */
    private static CourseTime slot(int index) {
        String[][] hours = {{"09:00", "10:30"}, {"10:30", "12:00"}, {"13:00", "14:30"}};
        String[] hour = hours[index / 5];
        return time(DayOfWeek.of(index % 5 + 1), hour[0], hour[1]);
    }

    private void assertReplies(List<Reply> replies, int success, int successes, String failure, int failures) {
        assertThat(count(replies, String.valueOf(success))).isEqualTo(successes);
        assertThat(count(replies, failure)).isEqualTo(failures);
        assertThat(replies).hasSize(successes + failures);
    }

    private static long count(List<Reply> replies, String outcome) {
        return replies.stream().filter(reply -> reply.outcome().equals(outcome)).count();
    }

    /** 현재 인원이 기대한 값이고 실제 신청 건수와도 같은지 확인한다(I-02). */
    private void assertSeats(Course course, int expected) {
        assertThat(enrolledOf(course)).isEqualTo(expected);
        assertThat(enrollments.countByCourseId(course.getId())).isEqualTo(expected);
    }

    private void assertOnlyOneSeatTaken(List<Course> targets) {
        assertThat(targets.stream().mapToInt(this::enrolledOf).sum()).isEqualTo(1);
        assertThat(targets).allSatisfy(course -> assertSeats(course, enrolledOf(course)));
    }

    private int enrolledOf(Course course) {
        return courses.findById(course.getId()).orElseThrow().getEnrolled();
    }

    /** outcome은 성공이면 상태 코드, 실패면 오류 코드다. */
    private record Reply(int status, String outcome) {

        static Reply of(HttpResponse<String> response) {
            int status = response.statusCode();
            return new Reply(status, status < 400 ? String.valueOf(status) : JsonPath.read(response.body(), "$.code"));
        }
    }
}
