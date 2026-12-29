# API 명세

- 기본 주소: `http://localhost:8080`
- 요청과 응답 본문은 모두 JSON(UTF-8)이다.
- 인증은 없다. 학생은 경로의 `studentId`로 구분한다.
- 서버는 초기 데이터를 모두 만든 뒤에 포트를 연다. `GET /health`가 응답하면 모든 API를 쓸 수 있다.

| 메서드 | 경로 | 설명 |
| --- | --- | --- |
| GET | `/health` | 서버 상태 확인 |
| GET | `/departments` | 학과 목록 |
| GET | `/students` | 학생 목록 |
| GET | `/professors` | 교수 목록 |
| GET | `/courses` | 강좌 목록 (전체, 학과별) |
| GET | `/courses/{courseId}` | 강좌 한 건 |
| POST | `/students/{studentId}/enrollments` | 수강신청 |
| DELETE | `/students/{studentId}/enrollments/{courseId}` | 수강취소 |
| GET | `/students/{studentId}/timetable` | 이번 학기 시간표 |

## 공통 규칙

### 오류 응답

모든 오류는 같은 형식으로 응답한다. 화면의 안내 문구는 `code`로 구분한다.

```json
{ "code": "COURSE_FULL", "message": "정원이 마감되었습니다." }
```

| 상태 | `code` | 상황 |
| --- | --- | --- |
| 400 | `INVALID_REQUEST` | 본문이나 파라미터의 형식이 잘못됨 (숫자가 아닌 ID, `courseId` 누락, 범위를 벗어난 `page`와 `size`) |
| 404 | `NOT_FOUND` | 없는 주소 |
| 404 | `STUDENT_NOT_FOUND` | 없는 학생 |
| 404 | `COURSE_NOT_FOUND` | 없는 강좌 |
| 404 | `DEPARTMENT_NOT_FOUND` | 없는 학과 |
| 404 | `ENROLLMENT_NOT_FOUND` | 신청하지 않은 강좌를 취소함 |
| 409 | `ALREADY_ENROLLED` | 이미 신청한 강좌를 다시 신청함 |
| 409 | `CREDIT_LIMIT_EXCEEDED` | 신청하면 합이 18학점을 넘음 |
| 409 | `SCHEDULE_CONFLICT` | 이미 신청한 강좌와 시간이 겹침 |
| 409 | `COURSE_FULL` | 정원이 참 |
| 503 | `SERVER_BUSY` | 정해진 시간 안에 처리 차례가 오지 않음. `Retry-After` 헤더의 초만큼 기다린 뒤 다시 요청한다. |
| 500 | `INTERNAL_ERROR` | 예상하지 못한 서버 오류 |

지원하지 않는 메서드는 405, 지원하지 않는 본문 형식은 415로 응답하며 `code`는 `INVALID_REQUEST`이다.

### 페이지

`/students`, `/professors`, `/courses`는 ID 순서로 정렬한 결과를 페이지로 나눠 돌려준다.

| 파라미터 | 기본값 | 범위 | 설명 |
| --- | --- | --- | --- |
| `page` | 0 | 0~1000000 | 0부터 시작하는 페이지 번호 |
| `size` | 50 | 1~1000 | 한 페이지의 항목 수 |

```json
{ "content": [], "page": 0, "size": 50, "totalElements": 10000, "totalPages": 200 }
```

마지막 페이지를 넘어가면 오류가 아니라 빈 `content`를 돌려준다.

### 초기 데이터

서버를 시작할 때마다 같은 데이터가 만들어지므로 아래 ID를 시험에 그대로 쓸 수 있다. 서버를 다시 시작하면 처음 상태로 돌아간다.

| 자료 | ID |
| --- | --- |
| 학과 20개, 교수 200명, 강좌 600개, 학생 10,000명 | 각각 1부터 차례로 |
| 자리가 정확히 1명 남은 강좌 | 1~10 |
| 정원이 마감된 강좌 | 11 등 |
| 금요일 16:30-18:00이 겹치고 자리가 남은 두 강좌 | 13, 14 |
| 신청이 하나도 없는 학생 | 1~7000 |
| 신청이 있는 학생 | 7001~10000 |

이 문서의 응답 예시는 형식을 보이기 위한 것이며, 실제 값과 다를 수 있다.

---

## GET /health

**200**

```json
{ "status": "UP" }
```

## GET /departments

모든 학과를 ID 순서의 배열로 돌려준다. 페이지로 나누지 않는다.

**200**

```json
[ { "id": 1, "name": "컴퓨터공학과" } ]
```

## GET /students

**200**: `content`의 항목은 다음과 같다.

```json
{ "id": 1, "studentNumber": "20240001", "name": "김민준", "grade": 3, "departmentId": 1, "departmentName": "컴퓨터공학과" }
```

**오류**: 400 `INVALID_REQUEST`

## GET /professors

**200**: `content`의 항목은 다음과 같다.

```json
{ "id": 1, "name": "이서연", "departmentId": 1, "departmentName": "컴퓨터공학과" }
```

**오류**: 400 `INVALID_REQUEST`

## GET /courses

| 파라미터 | 필수 | 설명 |
| --- | --- | --- |
| `departmentId` | 아니오 | 이 학과의 강좌만 조회한다. 생략하면 전체를 조회한다. |
| `page`, `size` | 아니오 | 공통 규칙의 페이지를 따른다. |

예: `GET /courses?departmentId=1&page=0&size=20`

**200**: `content`의 항목은 다음과 같다.

```json
{
  "id": 1,
  "name": "자료구조",
  "credits": 3,
  "capacity": 30,
  "enrolled": 25,
  "schedule": "월 09:00-10:30, 수 09:00-10:30",
  "departmentId": 1,
  "departmentName": "컴퓨터공학과",
  "professorId": 1,
  "professorName": "이서연"
}
```

`schedule`은 `요일 시작-종료`를 쉼표로 이은 문자열이며, 요일과 시작 시각 순서로 정렬한다.

**오류**: 400 `INVALID_REQUEST`, 404 `DEPARTMENT_NOT_FOUND`

## GET /courses/{courseId}

**200**: `GET /courses`의 항목 하나와 같은 형식이다.

**오류**: 400 `INVALID_REQUEST`, 404 `COURSE_NOT_FOUND`

## POST /students/{studentId}/enrollments

```json
{ "courseId": 1 }
```

**201**: `Location` 헤더에 `/students/{studentId}/enrollments/{courseId}`가 들어 있다.

```json
{ "studentId": 1, "courseId": 1, "courseName": "자료구조", "credits": 3, "totalCredits": 15 }
```

`totalCredits`는 이번 신청을 포함해 학생이 신청한 학점의 합이다.

**오류**: 아래 순서로 검사하고, 처음 걸린 사유 하나만 돌려준다.

| 순서 | 상태 | `code` |
| --- | --- | --- |
| 1 | 400 | `INVALID_REQUEST` |
| 2 | 404 | `STUDENT_NOT_FOUND` |
| 3 | 404 | `COURSE_NOT_FOUND` |
| 4 | 409 | `ALREADY_ENROLLED` |
| 5 | 409 | `CREDIT_LIMIT_EXCEEDED` |
| 6 | 409 | `SCHEDULE_CONFLICT` |
| 7 | 409 | `COURSE_FULL` |

처리 차례를 기다리다 시간을 넘기면 503 `SERVER_BUSY`를 돌려준다. 오류로 응답한 요청은 데이터를 바꾸지 않는다.

- 합이 정확히 18학점이면 신청된다.
- 10:30에 끝나는 강좌와 10:30에 시작하는 강좌는 겹치지 않는다.

## DELETE /students/{studentId}/enrollments/{courseId}

**204**: 본문이 없다. 강좌의 `enrolled`가 1 줄어들고, 같은 강좌를 다시 신청할 수 있다.

**오류**: 400 `INVALID_REQUEST`, 404 `STUDENT_NOT_FOUND`, 404 `COURSE_NOT_FOUND`, 404 `ENROLLMENT_NOT_FOUND`, 503 `SERVER_BUSY`

같은 취소를 두 번 보내면 두 번째는 404 `ENROLLMENT_NOT_FOUND`이고, `enrolled`는 한 번만 줄어든다.

## GET /students/{studentId}/timetable

**200**: `entries`는 요일과 시작 시각 순서로 정렬한다. 일주일에 두 번 있는 강좌는 항목이 두 개이다.

```json
{
  "studentId": 1,
  "studentName": "김민준",
  "semester": "2027학년도 1학기",
  "totalCredits": 3,
  "entries": [
    { "day": "월", "start": "09:00", "end": "10:30", "courseId": 1, "courseName": "자료구조", "credits": 3, "professorName": "이서연" },
    { "day": "수", "start": "09:00", "end": "10:30", "courseId": 1, "courseName": "자료구조", "credits": 3, "professorName": "이서연" }
  ]
}
```

신청한 강좌가 없으면 `totalCredits`는 0, `entries`는 빈 배열이다.

**오류**: 400 `INVALID_REQUEST`, 404 `STUDENT_NOT_FOUND`
