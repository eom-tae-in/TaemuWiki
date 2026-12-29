"""4장: Core와 Agent를 나눠 띄우고, 정상과 실패의 응답을 봐요."""
import json
import threading
import urllib.error
import urllib.request

from garam import fixtures
from garam.http_api import Agent, Core, serve


def start(app):
    server = serve(app)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    return server, f"http://127.0.0.1:{server.server_address[1]}"


def post(url, body, token="demo-a"):
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    req = urllib.request.Request(url, json.dumps(body).encode(), headers)
    try:
        with urllib.request.urlopen(req, timeout=10) as r:
            return r.status, json.load(r)
    except urllib.error.HTTPError as e:
        with e:
            return e.code, json.load(e)


def show(name, result):
    status, body = result
    keep = {k: v for k, v in body.items() if k not in ("request_id", "type", "status")}
    print(f"[{name}] {status}\n  {json.dumps(keep, ensure_ascii=False)}")


def main():
    agent, agent_url = start(Agent())
    core, core_url = start(Core(agent_url))
    slow, slow_url = start(Agent(delay=0.5))
    impatient, impatient_url = start(Core(slow_url, timeout=0.1))
    lost, lost_url = start(Core("http://127.0.0.1:9"))
    q = {"question": fixtures.QUESTION}
    show("정상", post(core_url + "/questions", q))
    show("로그인 안 함", post(core_url + "/questions", q, token=None))
    show("본문에 지역을 끼워 넣음", post(core_url + "/questions", q | {"region": "CITY_B"}))
    show("빈 질문", post(core_url + "/questions", {"question": ""}))
    show("Agent를 직접 부름", post(agent_url + "/runs", q | {"user_id": "x", "region": "CITY_B"}))
    show("Agent가 느림", post(impatient_url + "/questions", q))
    show("Agent가 꺼짐", post(lost_url + "/questions", q))
    for s in (agent, core, slow, impatient, lost):
        s.shutdown()
        s.server_close()


if __name__ == "__main__":
    main()
