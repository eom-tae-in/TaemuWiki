"""4장: Agent API를 FastAPI로 옮긴 선택 실습이에요.

pip install "fastapi==0.168.4" "uvicorn"        (버전은 2026-12-23에 확인)
python3 -m uvicorn optional.fastapi_agent:app --port 8081      (_실습 폴더에서)
"""
import hmac
import json
from typing import Annotated

from fastapi import Depends, FastAPI, Header, HTTPException
from fastapi.responses import StreamingResponse
from pydantic import BaseModel, ConfigDict, Field

from garam.app import ask
from garam.context import FixedClock, Principal, RequestContext
from garam.http_api import internal_token

app = FastAPI(title="Agent API")


class RunRequest(BaseModel):
    """Spring의 요청 DTO와 @Valid가 하는 일을 이 클래스 하나가 해요."""
    model_config = ConfigDict(extra="forbid")
    question: str = Field(min_length=1, max_length=500)
    user_id: str
    region: str


def core_only(x_internal_token: Annotated[str, Header()] = ""):
    """Spring Security의 필터처럼 본 처리 전에 호출자를 확인해요."""
    if not hmac.compare_digest(x_internal_token.encode(), internal_token().encode()):
        raise HTTPException(403, "Core만 부를 수 있어요")


def run(body, request_id, sink=None):
    ctx = RequestContext(request_id, "run-0001", Principal(body.user_id, body.region), FixedClock())
    return ask(body.question, "agent", ctx=ctx, sink=sink)


@app.post("/runs", dependencies=[Depends(core_only)])
def create_run(body: RunRequest, x_request_id: Annotated[str, Header()] = "req-none"):
    """async가 아닌 함수예요. FastAPI가 작업 스레드에서 돌려서 이벤트 루프를 막지 않아요."""
    answer, sentence, _ = run(body, x_request_id)
    return {"outcome": answer.outcome, "sentence": sentence, "evidence": answer.evidence}


@app.post("/runs/stream", dependencies=[Depends(core_only)])
def stream_run(body: RunRequest, x_request_id: Annotated[str, Header()] = "req-none"):
    """진행 단계를 SSE로 보내요. 검증이 끝나기 전의 모델 초안은 보내지 않아요."""
    def events():
        lines = []
        _, sentence, _ = run(body, x_request_id, lines.append)
        for line in lines:
            yield f"event: step\ndata: {json.dumps({'event': json.loads(line)['event']})}\n\n"
        yield f"event: answer\ndata: {json.dumps({'sentence': sentence}, ensure_ascii=False)}\n\n"
    return StreamingResponse(events(), media_type="text/event-stream")
