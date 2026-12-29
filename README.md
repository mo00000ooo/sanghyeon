# 대학교 수강신청 시스템

정원이 1명 남은 강좌에 100명이 동시에 신청해도 **정확히 1명만 성공하는** 수강신청 서버입니다.

- Java 21, Spring Boot 4.1, Spring Data JPA, H2 인메모리 DB
- DB를 따로 설치하지 않아도 되고, 초기 데이터는 서버를 시작할 때 만들어집니다.

## 빌드와 실행

JDK 21이 필요합니다. JDK 17 이상이 설치되어 있으면 Gradle이 JDK 21을 자동으로 내려받습니다. Gradle은 설치하지 않아도 됩니다. Windows에서는 `./gradlew` 대신 `gradlew.bat`을 씁니다.

```bash
./gradlew build      # 빌드와 전체 테스트
./gradlew bootRun    # 서버 실행
```

서버는 **http://localhost:8080** 에서 실행됩니다. 포트를 바꾸려면 `./gradlew bootRun --args='--server.port=9090'`으로 실행합니다.

```bash
curl http://localhost:8080/health    # {"status":"UP"}
```

초기 데이터를 모두 만든 뒤에 포트를 열기 때문에, `/health`가 응답하면 모든 API를 바로 쓸 수 있습니다.

## 동시 신청 확인하기

1번 강좌는 자리가 1명 남아 있고, 1~7,000번 학생은 신청한 강좌가 없습니다. 학생 100명이 동시에 신청하면 201은 1건, 409는 99건이 나옵니다.

```bash
seq 1 100 | xargs -P 100 -I{} curl -s -o /dev/null -w '%{http_code}\n' \
  -X POST http://localhost:8080/students/{}/enrollments \
  -H 'Content-Type: application/json' -d '{"courseId": 1}' | sort | uniq -c
```

1,000건을 동시에 보내는 부하 시험은 서버를 새로 띄운 뒤 실행합니다(Python 3 필요).

```bash
python3 scripts/load_test.py
```

## 문서

| 경로 | 내용 |
| --- | --- |
| [docs/REQUIREMENTS.md](docs/REQUIREMENTS.md) | 요구사항 분석, 결정과 이유, 동시성 제어 전략 |
| [docs/API.md](docs/API.md) | API 명세와 시험에 쓸 수 있는 ID |
| [CLAUDE.md](CLAUDE.md) | AI 에이전트 지침 |
| [prompts/](prompts/README.md) | AI 활용 과정 안내와 프롬프트 기록 |

코드는 `src/main/java/com/mukies/enrollment`에 있고, 신청과 동시성 제어는 `enrollment/EnrollmentService.java`에서 시작해 읽으면 됩니다.
