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

파라미터나 본문이 잘못되면(`INVALID_REQUEST`) 어느 값이 왜 잘못되었는지 `detail`에 함께 알려 준다. 다른 오류에는 `detail`이 없다.

```json
{ "code": "INVALID_REQUEST", "message": "요청 형식이 올바르지 않습니다.", "detail": "size: 1000 이하여야 합니다." }
```

| 잘못된 값 | `detail` |
| --- | --- |
| 정수가 아닌 파라미터 | `page: 정수여야 합니다.` |
| 범위를 벗어난 파라미터 | `size: 1000 이하여야 합니다.` (여러 개이면 이름 순서로 쉼표로 잇는다. 정수가 아닌 값이 함께 있으면 그 값만 알려 준다) |
| 본문에 `courseId`가 없음 | `courseId: 필수입니다.` |
| 깨진 JSON, 정수가 아닌 `courseId` | `본문이 올바른 JSON이 아니거나 값의 형식이 다릅니다.` |

| 상태 | `code` | `message` | 상황 |
| --- | --- | --- | --- |
| 400 | `INVALID_REQUEST` | 요청 형식이 올바르지 않습니다. | 본문이나 파라미터의 형식이 잘못됨 (숫자가 아닌 ID, `courseId` 누락, 범위를 벗어난 `page`와 `size`) |
| 404 | `NOT_FOUND` | 요청한 주소를 찾을 수 없습니다. | 없는 주소 |
| 404 | `STUDENT_NOT_FOUND` | 학생을 찾을 수 없습니다. | 없는 학생 |
| 404 | `COURSE_NOT_FOUND` | 강좌를 찾을 수 없습니다. | 없는 강좌 |
| 404 | `DEPARTMENT_NOT_FOUND` | 학과를 찾을 수 없습니다. | 없는 학과 |
| 404 | `ENROLLMENT_NOT_FOUND` | 신청한 강좌가 아닙니다. | 신청하지 않은 강좌를 취소함 |
| 405 | `METHOD_NOT_ALLOWED` | 지원하지 않는 메서드입니다. | 주소는 있지만 지원하지 않는 메서드. `Allow` 헤더에 지원하는 메서드가 있다. |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | 본문은 application/json이어야 합니다. | 지원하지 않는 본문 형식 |
| 409 | `ALREADY_ENROLLED` | 이미 신청한 강좌입니다. | 이미 신청한 강좌를 다시 신청함 |
| 409 | `CREDIT_LIMIT_EXCEEDED` | 최대 18학점까지 신청할 수 있습니다. | 신청하면 합이 18학점을 넘음 |
| 409 | `SCHEDULE_CONFLICT` | 이미 신청한 강좌와 강의 시간이 겹칩니다. | 이미 신청한 강좌와 시간이 겹침 |
| 409 | `COURSE_FULL` | 정원이 마감되었습니다. | 정원이 참 |
| 503 | `SERVER_BUSY` | 신청이 몰려 처리하지 못했습니다. 잠시 후 다시 시도해 주세요. | 정해진 시간 안에 처리 차례가 오지 않음. `Retry-After` 헤더의 초만큼 기다린 뒤 다시 요청한다. |
| 500 | `INTERNAL_ERROR` | 서버 오류가 발생했습니다. | 예상하지 못한 서버 오류 |

- 503은 `/health`를 제외한 모든 API에서 나올 수 있다. 엔드포인트별 오류 목록에는 가능성이 큰 신청과 취소에만 적었다.
- ID가 정수이면 0이나 음수여도 형식 오류가 아니라 없는 자료로 보아 404로 응답한다. 숫자가 아니거나 64비트 정수의 범위를 넘으면 400이다.
- 한 요청이 여러 오류에 해당하면 400, 404, 409 순서로 확인해 처음 걸린 하나만 돌려준다. 404는 학생, 강좌, 신청 순서로 확인한다.
- 503은 차례를 최대 5초 기다린 뒤에 나오며, `Retry-After`는 `1`이다.
- `Accept` 헤더와 관계없이 언제나 JSON으로 응답한다.
- `/courses/%zz`처럼 URL 자체가 잘못된 요청은 애플리케이션에 닿기 전에 웹 서버가 400으로 거절하므로, 본문이 이 형식이 아니다. 서버 내부용 주소인 `/error`와 `TRACE` 메서드도 이 형식을 따르지 않는다.

### 다른 주소에서 호출하기 (CORS)

모든 주소의 화면에서 `GET`, `POST`, `DELETE`를 호출할 수 있다. 브라우저의 스크립트에서 `Location`과 `Retry-After` 헤더를 읽을 수 있다. 쿠키는 쓰지 않는다.

### 페이지

`/students`, `/professors`, `/courses`는 ID 순서로 정렬한 결과를 페이지로 나눠 돌려준다.

| 파라미터 | 기본값 | 범위 | 설명 |
| --- | --- | --- | --- |
| `page` | 0 | 0~1000000 | 0부터 시작하는 페이지 번호 |
| `size` | 50 | 1~1000 | 한 페이지의 항목 수 |

```json
{ "content": [], "page": 0, "size": 50, "totalElements": 10000, "totalPages": 200 }
```

마지막 페이지를 넘어가면 오류가 아니라 빈 `content`를 돌려준다. `page=`처럼 값을 비우면 생략한 것으로 보고 기본값을 쓴다.

### 초기 데이터

서버를 시작할 때마다 같은 데이터가 만들어지므로 아래 ID를 시험에 그대로 쓸 수 있다. 서버를 다시 시작하면 처음 상태로 돌아간다.

| 자료 | ID |
| --- | --- |
| 학과 20개, 교수 200명, 강좌 600개, 학생 10,000명 | 각각 1부터 차례로 |
| 자리가 정확히 1명 남은 강좌 | 1~10 (이 밖에 158, 289 등도 있다) |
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
{ "id": 1, "studentNumber": "20270001", "name": "김예진", "grade": 1, "departmentId": 20, "departmentName": "시각디자인학과" }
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
| `departmentId` | 아니오 | 이 학과의 강좌만 조회한다. 생략하거나 값을 비우면 전체를 조회한다. |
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

`courseId`는 필수이며 정수여야 한다. `1.5` 같은 소수와 `"1"` 같은 문자열은 400이다. 정의하지 않은 필드는 무시하고, `courseId`가 두 번 들어 있으면 마지막 값을 쓴다.

**201**: `Location` 헤더에 `/students/{studentId}/enrollments/{courseId}`가 들어 있다. 이 신청을 취소할 때 쓰는 주소이며, `GET`은 지원하지 않는다(405). 신청한 강좌는 시간표로 조회한다.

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
