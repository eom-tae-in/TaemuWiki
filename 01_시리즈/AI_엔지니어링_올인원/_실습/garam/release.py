"""24장: 함께 바뀌는 것을 한 묶음으로 고정하고, 내보내도 되는지 판정해요."""
import hashlib
import json

from . import agent
from .fixtures import DATA_DIR
from .tools import FIND_STATION, QUOTE_FEE


def digest(value):
    raw = value if isinstance(value, bytes) else json.dumps(
        value, sort_keys=True, ensure_ascii=False).encode()
    return hashlib.sha256(raw).hexdigest()[:12]


def manifest(model_id, model_revision, code_revision, eval_file):
    """결과를 바꿀 수 있는 것은 모두 적어요. 하나라도 바뀌면 새 릴리스예요."""
    docs = b"".join(p.read_bytes() for p in sorted((DATA_DIR / "policy_docs").glob("*.md")))
    parts = {
        "code": code_revision,
        "prompt": digest(agent.SYSTEM),
        "tool_schema": digest([FIND_STATION, QUOTE_FEE]),
        "model": model_id,
        "model_revision": model_revision,  # 토크나이저와 채팅 템플릿도 이 안에 있어요
        "search_index": digest(docs + (DATA_DIR / "embeddings.json").read_bytes()),
        "eval_set": digest(eval_file.read_bytes()),
    }
    return {"release": "r-" + digest(parts), **parts}


def changed(old, new):
    return [k for k in new if k != "release" and old.get(k) != new[k]]


def gate(old, new, accepted=()):
    """사례 ID -> 통과 여부, 보안 여부예요. 보안 실패는 accepted로도 넘어갈 수 없어요."""
    reasons = [f"보안 실패 {i}" for i, r in new.items() if r["security"] and not r["ok"]]
    reasons += [f"사라진 사례 {i}" for i in old if i not in new]
    reasons += [f"새로 깨진 사례 {i}" for i in old if i in new and i not in accepted
                and old[i]["ok"] and not new[i]["ok"] and not new[i]["security"]]
    return {"pass": not reasons, "reasons": reasons}


def arm(user_id, percent, salt):
    """같은 사용자는 비율을 올려도 계속 새 버전에 남아요."""
    bucket = int(hashlib.sha256(f"{salt}:{user_id}".encode()).hexdigest(), 16) % 100
    return "canary" if bucket < percent else "stable"


def canary_decision(stable, canary, min_requests=200, max_failure_gap=0.02, max_p95_ratio=1.2):
    """hold, rollback, promote 중 하나예요. 기준은 배포하기 전에 정해요."""
    if canary["leaks"]:
        return "rollback"  # 표본 수를 기다리지 않아요
    if canary["requests"] < min_requests:
        return "hold"
    gap = canary["failed"] / canary["requests"] - stable["failed"] / stable["requests"]
    if gap > max_failure_gap or canary["p95_ms"] > stable["p95_ms"] * max_p95_ratio:
        return "rollback"
    return "promote"
