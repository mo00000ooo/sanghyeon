"""실행: python3 scripts/test_export_prompts.py"""
import json

from export_prompts import read_turns, render

T = "2026-12-29T10:00:00.000Z"


def user(content, **extra):
    return {"type": "user", "timestamp": T, "message": {"content": content}, **extra}


def assistant(*content):
    return {"type": "assistant", "timestamp": T, "message": {"content": list(content)}}


def text(value):
    return {"type": "text", "text": value}


HUMAN = {"origin": {"kind": "human"}}
TOOL_RESULT = [{"type": "tool_result", "content": "도구 출력"}]

entries = [
    user("<system-reminder>숨길 내용</system-reminder>첫 질문 me@example.com", **HUMAN),
    assistant(text("확인하겠습니다."), {"type": "tool_use", "name": "Bash", "input": {}}),
    user(TOOL_RESULT),
    # 작업 도중에 보낸 메시지
    {"type": "attachment", "timestamp": T, "attachment": {
        "type": "queued_command", "commandMode": "prompt", "prompt": "도중에 보낸 말", **HUMAN}},
    assistant({"type": "tool_use", "name": "Agent", "input": {"prompt": "하위 지시"}}),
    user(TOOL_RESULT),
    assistant(text("첫 답변")),
    # 사람이 입력하지 않은 메시지
    user("<task-notification>알림</task-notification>", origin={"kind": "task-notification"}),
    user("스킬 본문", isMeta=True),
    user("이전 대화 요약", isCompactSummary=True),
    assistant(text("알림 뒤의 답변")),
    user("<command-name>/review</command-name>\n<command-args>src</command-args>"),
    user(TOOL_RESULT, toolUseResult={"questions": [], "answers": {"어느 DB를 쓸까요?": "H2"}}),
    user([text("마지막 질문"), {"type": "image"}], **HUMAN),
]
lines = [json.dumps(e) for e in entries] + ['{"type": "assis']  # 쓰다 만 마지막 줄

turns = read_turns(lines, last_answer="아직 저장되지 않은 답변")
assert [t["prompt"] for t in turns] == [
    "첫 질문 [이메일]", "도중에 보낸 말", "/review src", "마지막 질문\n\n[이미지 1장 첨부]"]
assert turns[1]["body"] == [
    ("하위 작업에 보낸 프롬프트", "하위 지시"), ("AI 답변", "첫 답변"), ("AI 답변", "알림 뒤의 답변")]
assert turns[2]["body"] == [("AI의 질문에 고른 답", "- 어느 DB를 쓸까요?\n  - **H2**")]
assert turns[3]["body"] == [("AI 답변", "아직 저장되지 않은 답변")]

# 이미 저장된 답변은 훅 입력값과 겹쳐도 한 번만 남는다
saved = lines[:-1] + [json.dumps(assistant(text("저장된 답변")))]
assert read_turns(saved, last_answer="저장된 답변")[-1]["body"] == [("AI 답변", "저장된 답변")]

output = render("abcdef1234", turns)
for hidden in ("숨길 내용", "도구 출력", "스킬 본문", "이전 대화 요약", "확인하겠습니다", "me@example.com"):
    assert hidden not in output, hidden
print("통과")
