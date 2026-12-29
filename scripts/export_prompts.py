#!/usr/bin/env python3
"""Claude Code 대화 기록에서 사람이 입력한 프롬프트와 AI의 답변을 뽑아 prompts/에 저장한다.

Stop, SessionEnd 훅이 실행하며, 실행할 때마다 대화 전체를 다시 읽어 파일을 새로 만든다.
그래서 훅이 한 번 빠져도 다음 실행 때 채워진다.

직접 실행: python3 scripts/export_prompts.py --all  (이 프로젝트의 모든 세션을 다시 만든다)
"""
import json
import re
import sys
from datetime import datetime, timedelta, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
KST = timezone(timedelta(hours=9))

# 공개 레포에 올라가므로 이메일, 비밀값, 홈 경로를 가린다.
# ponytail: 접두사가 알려진 비밀값만 가린다. 푸시하기 전에 사람이 한 번 훑어본다.
MASKS = [
    (re.compile(r"[\w.+-]+@(?!users\.noreply\.github\.com|anthropic\.com)(?:[\w-]+\.)+[A-Za-z]{2,}"), "[이메일]"),
    (re.compile(r"\b(?:gh[pousr]_|github_pat_|sk-|xox[abprs]-|AKIA|AIza)[\w-]{12,}"), "[비밀값]"),
    (re.compile(re.escape(str(Path.home()))), "~"),
]

# 다른 에이전트나 세션에 일을 맡기는 도구
DELEGATES = {"Agent", "SendMessage", "mcp__ccd_session__start_session"}


def clean(text):
    text = re.sub(r"<system-reminder>.*?</system-reminder>", "", text, flags=re.S)
    text = re.sub(r"</?pasted_content[^>]*>", "", text)
    for pattern, replacement in MASKS:
        text = pattern.sub(replacement, text)
    return text.strip()


def blocks(content):
    return [{"type": "text", "text": content}] if isinstance(content, str) else content or []


def human_prompt(entry):
    """사람이 입력한 내용이면 그 글을, 아니면 None을 돌려준다."""
    source = entry
    content = (entry.get("message") or {}).get("content")
    if entry.get("type") == "attachment":  # AI가 작업하는 도중에 보낸 메시지
        source = entry.get("attachment") or {}
        if source.get("type") != "queued_command" or source.get("commandMode") != "prompt":
            return None
        content = source.get("prompt")
    elif entry.get("type") != "user" or entry.get("isMeta") or entry.get("isCompactSummary"):
        return None

    parts = blocks(content)
    text = clean("\n\n".join(b["text"] for b in parts if b.get("type") == "text"))
    images = sum(b.get("type") == "image" for b in parts)

    command = re.search(r"<command-name>(.*?)</command-name>", text, re.S)
    if command and text.startswith("<command-"):
        args = re.search(r"<command-args>(.*?)</command-args>", text, re.S)
        return f"{command[1].strip()} {args[1].strip() if args else ''}".strip()

    origin = (source.get("origin") or {}).get("kind")
    if origin != "human" and (origin or text.startswith(("<", "[Request interrupted"))):
        return None
    if images:
        text = f"{text}\n\n[이미지 {images}장 첨부]".strip()
    return text or None


def read_turns(lines, last_answer=""):
    """대화 기록을 프롬프트별로 묶는다. 답변은 마지막 도구 호출 뒤에 나온 글만 남긴다."""
    turns, answer = [], []

    def add(title, text):
        if turns and text:
            turns[-1]["body"].append((title, clean(text)))

    def flush():
        add("AI 답변", "\n\n".join(answer))
        answer.clear()

    for line in lines:
        try:
            entry = json.loads(line)
        except ValueError:  # 마지막 줄이 아직 쓰이는 중일 수 있다
            continue
        if entry.get("isSidechain"):
            continue
        content = blocks((entry.get("message") or {}).get("content"))

        if entry.get("type") == "assistant":
            for block in content:
                if block.get("type") == "text":
                    answer.append(block["text"])
                elif block.get("type") == "tool_use":
                    answer.clear()
                    if block.get("name") in DELEGATES:
                        sent = block["input"]
                        parts = [sent.get(key) for key in ("title", "background", "prompt", "message")]
                        add("하위 작업에 보낸 프롬프트", "\n\n".join(filter(None, parts)))
        elif any(block.get("type") == "tool_result" for block in content):
            result = entry.get("toolUseResult")
            if isinstance(result, dict) and isinstance(result.get("answers"), dict):
                add("AI의 질문에 고른 답", "\n".join(f"- {q}\n  - **{a}**" for q, a in result["answers"].items()))
        else:
            prompt = human_prompt(entry)
            if prompt or entry.get("type") == "user":
                flush()
            if prompt:
                time = datetime.fromisoformat(entry["timestamp"].replace("Z", "+00:00")).astimezone(KST)
                turns.append({"time": time, "prompt": prompt, "body": []})

    # 대화 기록은 비동기로 저장되어 마지막 답변이 아직 없을 수 있으므로 훅 입력값으로 채운다.
    if "".join(last_answer.split()) not in "".join("".join(answer).split()):
        answer.append(last_answer)
    flush()
    return turns


def render(session_id, turns):
    out = [
        f"# 프롬프트 기록: {turns[0]['time']:%Y-%m-%d}, 세션 {session_id[:8]}",
        "`scripts/export_prompts.py`가 Claude Code 대화 기록에서 자동으로 만든 파일이다. "
        "인용문이 사람이 입력한 프롬프트 원문이고, 접힌 부분이 그에 대한 AI의 답변이다.",
    ]
    for number, turn in enumerate(turns, 1):
        out.append(f"## {number}. {turn['time']:%m-%d %H:%M}")
        out.append("\n".join(f"> {line}".rstrip() for line in turn["prompt"].splitlines()))
        for title, text in turn["body"]:
            if title == "AI의 질문에 고른 답":  # 사람이 내린 결정이므로 접지 않는다
                out.append(f"**{title}**\n\n{text}")
            else:
                out.append(f"<details>\n<summary>{title}</summary>\n\n{text}\n\n</details>")
    return "\n\n".join(out) + "\n"


def export(transcript, session_id, last_answer=""):
    with open(transcript, encoding="utf-8") as lines:
        turns = read_turns(lines, last_answer)
    if not turns:
        return None
    path = ROOT / "prompts" / f"{turns[0]['time']:%Y-%m-%d}-{session_id[:8]}.md"
    path.parent.mkdir(exist_ok=True)
    path.write_text(render(session_id, turns), encoding="utf-8")
    return path, len(turns)


def main():
    if "--all" in sys.argv:
        project = re.sub(r"[^A-Za-z0-9]", "-", str(ROOT))
        logs = Path.home() / ".claude/projects"
        folders = [logs / project, *logs.glob(f"{project}--claude-worktrees-*")]  # 하위 세션은 워크트리에서 일한다
        for transcript in sorted(file for folder in folders for file in folder.glob("*.jsonl")):
            result = export(transcript, transcript.stem)
            if result:
                print(f"{result[0].relative_to(ROOT)}: 프롬프트 {result[1]}개")
    else:
        hook = json.load(sys.stdin)
        export(hook["transcript_path"], hook["session_id"], hook.get("last_assistant_message") or "")


if __name__ == "__main__":
    main()
