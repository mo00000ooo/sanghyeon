"""동시에 1,000건을 보내 정원이 지켜지는지와 응답 시간을 확인한다(Q-09).

초기 데이터를 바꾸므로 서버를 새로 띄운 뒤 한 번만 실행한다.
사용법: python3 scripts/load_test.py [서버 주소]
"""
import http.client
import json
import resource
import sys
import threading
import time
from collections import Counter
from urllib.parse import urlparse

HOST = urlparse(sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080").netloc
REQUESTS = 1000


def call(method, path, body=None):
    connection = http.client.HTTPConnection(HOST, timeout=30)
    try:
        connection.request(method, path, json.dumps(body) if body else None, {"Content-Type": "application/json"})
        response = connection.getresponse()
        text = response.read()
        return response.status, json.loads(text) if text else {}
    finally:
        connection.close()


def send_together(targets):
    """(학생, 강좌) 목록을 한꺼번에 신청하고 결과별 건수와 응답 시간을 돌려준다."""
    barrier = threading.Barrier(len(targets))
    results = []

    def run(student, course):
        barrier.wait()
        started = time.perf_counter()
        try:
            status, body = call("POST", f"/students/{student}/enrollments", {"courseId": course})
            outcome = body.get("code", status)
        except OSError as e:
            outcome = type(e).__name__
        results.append((outcome, time.perf_counter() - started))

    threads = [threading.Thread(target=run, args=target) for target in targets]
    for thread in threads:
        thread.start()
    for thread in threads:
        thread.join()
    return Counter(outcome for outcome, _ in results), sorted(seconds for _, seconds in results)


def check(name, targets):
    courses = {course for _, course in targets}
    before = {course: call("GET", f"/courses/{course}")[1] for course in courses}
    outcomes, seconds = send_together(targets)
    after = {course: call("GET", f"/courses/{course}")[1] for course in courses}

    increased = sum(after[c]["enrolled"] - before[c]["enrolled"] for c in courses)
    print(f"{name}: {dict(outcomes)}")
    print(f"  중앙값 {seconds[len(seconds) // 2]:.2f}초, 99% {seconds[int(len(seconds) * 0.99)]:.2f}초, 최대 {seconds[-1]:.2f}초")
    assert increased == outcomes[201], f"늘어난 인원 {increased}명과 성공 {outcomes[201]}건이 다르다"
    assert all(after[c]["enrolled"] <= after[c]["capacity"] for c in courses), "정원을 넘은 강좌가 있다"
    return outcomes


if __name__ == "__main__":
    _, hard = resource.getrlimit(resource.RLIMIT_NOFILE)
    resource.setrlimit(resource.RLIMIT_NOFILE, (4096 if hard == resource.RLIM_INFINITY else min(4096, hard), hard))

    # 신청이 없는 학생은 ID가 1~7,000번이고, 1~10번 강좌는 자리가 1명 남아 있다.
    outcomes = check("1자리 남은 강좌 하나에 집중", [(i + 1, 1) for i in range(REQUESTS)])
    assert outcomes[201] == 1, f"1건이 아니라 {outcomes[201]}건 성공했다"
    check("여러 강좌에 분산", [(i + 1001, i % 500 + 11) for i in range(REQUESTS)])
    print("통과")
