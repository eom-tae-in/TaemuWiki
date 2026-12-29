"""9장: 이어지는 질문과, 꺼졌다 켜진 서버의 재개를 눈으로 확인해요."""
import os
import tempfile
from datetime import timedelta

from garam import fixtures, models
from garam.answer import render
from garam.app import ask, build
from garam.context import demo_context
from garam.services import PolicyService, StationService
from garam.session import Store, answer_followup, run_saved


class PowerOff(BaseException):
    """서버가 갑자기 꺼진 상황이에요. 보통의 오류 처리로는 잡히지 않아요."""


class StoreThenDie(Store):
    def save_run(self, ctx, question, state):
        super().save_run(ctx, question, state)
        if len(state.results) == 1:  # 재고 결과를 저장한 직후에 꺼져요
            raise PowerOff


def at(seconds):
    return demo_context(now=fixtures.NOW + timedelta(seconds=seconds))


def followup(title, seconds, rows=None):
    store = Store()
    first, _, _ = ask()
    store.remember("s1", demo_context(), first)
    ctx, log, _ = build(at(seconds))
    a = answer_followup("거기서 한 대만 빌리면?", "s1", ctx, store,
                        StationService(rows), PolicyService(), log)
    print(f"[{title}] {render(a, nearest=False)}")


def resume(title, seconds, rows=None):
    path = os.path.join(tempfile.mkdtemp(), "runs.db")
    ctx, log, ex = build()
    try:
        run_saved(fixtures.QUESTION, ctx, models.happy_model(), ex, log, StoreThenDie(path))
    except PowerOff:
        pass
    ctx, log, ex = build(at(seconds), stations=StationService(rows))  # 새 서버예요
    run_saved("", ctx, models.ScriptedModel(models.draft_from_results), ex, log, Store(path))
    r = log.of("run_resumed")[0]
    print(f"[{title}] 유지 {r['kept']}, 버림 {r['dropped']}, 새로 실행한 도구:",
          [e["name"] for e in log.of("tool_proposed")])


if __name__ == "__main__":
    newer = fixtures.load_stations()
    newer[2].update(bikes=1, observed_at="2026-05-18T09:01:10+09:00")
    followup("90초 뒤, 새 관측 없음", 90)
    followup("90초 뒤, 새 관측 1대", 90, newer)
    later = fixtures.load_stations()
    later[2].update(bikes=3, observed_at="2026-05-18T09:09:30+09:00")
    resume("10초 뒤 재개", 10)
    resume("10분 뒤 재개", 600, later)
