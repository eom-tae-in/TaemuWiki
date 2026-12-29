"""OpenAI 호환 Chat Completions 서버를 부르는 어댑터예요. 표준 라이브러리만 써요.

모의 서버(steps/mock_openai_server.py)와 vLLM에 같은 코드로 연결해요.
"""
import json
import os
import urllib.error
import urllib.request

from .models import ModelReply
from .tools import ToolCall


class ModelServerError(RuntimeError):
    def __init__(self, status, message):
        super().__init__(f"{status}: {message}")
        self.status = status
        self.retryable = status in (0, 408, 429, 500, 502, 503, 504)


class OpenAICompatModel:
    def __init__(self, base_url, model, api_key=None, timeout=60, **extra):
        self.url = base_url.rstrip("/") + "/chat/completions"
        self.model = model
        self.key = api_key or os.environ.get("MODEL_API_KEY", "not-needed")
        self.timeout = timeout
        self.extra = extra  # 서버마다 다른 선택 항목(temperature 등)이에요
        self.calls = 0

    def _open(self, body):
        req = urllib.request.Request(
            self.url, data=json.dumps(body).encode(), method="POST",
            headers={"Content-Type": "application/json",
                     "Authorization": f"Bearer {self.key}"})
        try:
            return urllib.request.urlopen(req, timeout=self.timeout)
        except urllib.error.HTTPError as e:
            raise ModelServerError(e.code, e.read(300).decode("utf-8", "replace")) from e
        except OSError as e:  # 연결 실패와 시간 초과예요
            raise ModelServerError(0, str(e)) from e

    def _body(self, messages, tools):
        body = {"model": self.model, "messages": messages, **self.extra}
        if tools:
            body.update(tools=tools, tool_choice="auto")
        return body

    def complete(self, messages, tools=None):
        """한 번에 받아요. 응답 형식을 교재의 ModelReply로 바꿔요."""
        with self._open(self._body(messages, tools)) as r:
            data = json.load(r)
        self.calls += 1
        choice, usage = data["choices"][0], data.get("usage") or {}
        msg = choice["message"]
        return ModelReply(
            content=msg.get("content") or "",
            tool_calls=[ToolCall(c["id"], c["function"]["name"], c["function"]["arguments"])
                        for c in msg.get("tool_calls") or []],
            finish_reason=choice["finish_reason"],
            input_tokens=usage.get("prompt_tokens", 0),
            output_tokens=usage.get("completion_tokens", 0))

    def stream_text(self, messages):
        """글자 조각을 오는 대로 내보내요. 마지막에 finish_reason을 돌려줘요."""
        body = self._body(messages, None) | {"stream": True}
        finish = None
        with self._open(body) as r:
            for line in r:
                line = line.decode().strip()
                if not line.startswith("data:"):
                    continue
                payload = line[5:].strip()
                if payload == "[DONE]":
                    break
                choices = json.loads(payload).get("choices") or []
                if not choices:
                    continue
                piece = choices[0].get("delta", {}).get("content")
                finish = choices[0].get("finish_reason") or finish
                if piece:
                    yield piece
        self.calls += 1
        if finish is None:
            raise ModelServerError(0, "끝 표시 없이 스트림이 끊겼어요")
        return finish
