"""Core API 역할이에요. 인증 맥락을 만들고 세 경로 중 하나를 골라요."""
from . import fixtures
from .agent import Limits, run_agent
from .answer import render
from .baseline import run_baseline
from .context import demo_context
from .events import EventLog
from .models import condition_model, happy_model
from .services import PolicyService, StationService
from .tools import ToolExecutor, read_tools
from .workflow import run_workflow


def build(ctx=None, stations=None, policies=None, sink=None):
    ctx = ctx or demo_context()
    log = EventLog(ctx, sink)
    executor = ToolExecutor(read_tools(stations or StationService(),
                                       policies or PolicyService()), log)
    return ctx, log, executor


def ask(question=fixtures.QUESTION, path="baseline", model=None, limits=Limits(), **kw):
    """질문 하나를 처리하고 (답변, 문장, 로그)를 돌려줘요."""
    ctx, log, executor = build(**kw)
    if path == "baseline":
        answer = run_baseline(question, ctx, executor, log)
    elif path == "workflow":
        answer = run_workflow(question, ctx, model or condition_model(), executor, log)
    else:
        answer = run_agent(question, ctx, model or happy_model(), executor, log, limits).answer
    text = render(answer) if answer else "질문을 이해하지 못했어요. 조건을 양식에 입력해 주세요."
    log.emit("answer_returned", chars=len(text))
    return answer, text, log


if __name__ == "__main__":
    import json
    import sys

    chosen = sys.argv[1] if len(sys.argv) > 1 else "baseline"
    _, sentence, events = ask(path=chosen)
    for e in events.items:
        print(json.dumps({k: v for k, v in e.items()
                          if k not in ("request_id", "run_id")}, ensure_ascii=False))
    print()
    print(sentence)
