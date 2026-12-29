"""요청 한 건에서 일어난 일을 순서대로 적어요. 교재의 자체 형식이에요."""
import hashlib
import json
import threading

# 원문을 그대로 남기지 않을 필드예요. 길이와 지문만 적어요.
MASKED = {"user_text", "model_text"}


class EventLog:
    def __init__(self, ctx, sink=None):
        self.ctx = ctx
        self.items = []
        self._sink = sink
        self._lock = threading.Lock()  # 8장의 병렬 실행에서 순번이 겹치지 않게 해요

    def emit(self, event, **fields):
        for key in MASKED & fields.keys():
            raw = str(fields.pop(key))
            fields[key + "_len"] = len(raw)
            fields[key + "_sha256"] = hashlib.sha256(raw.encode()).hexdigest()[:12]
        with self._lock:
            item = {"seq": len(self.items) + 1, "request_id": self.ctx.request_id,
                    "run_id": self.ctx.run_id, "event": event, **fields}
            self.items.append(item)
        if self._sink:
            self._sink(json.dumps(item, ensure_ascii=False))
        return item

    def names(self):
        return [i["event"] for i in self.items]

    def of(self, event):
        return [i for i in self.items if i["event"] == event]
