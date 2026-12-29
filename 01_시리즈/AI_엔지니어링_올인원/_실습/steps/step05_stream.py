"""5장: 모의 서버와 주고받는 실제 바이트를 보고, 중간에 취소해요."""
import http.client
import json
import threading
import time

from steps.mock_openai_server import serve


def post(port, body):
    c = http.client.HTTPConnection("127.0.0.1", port, timeout=5)
    c.request("POST", "/v1/chat/completions", json.dumps(body), {"Content-Type": "application/json"})
    return c, c.getresponse()


def main():
    server = serve(slots=1, prefill_ms=20, token_ms=5)
    state = server.RequestHandlerClass.state
    threading.Thread(target=server.serve_forever, daemon=True).start()
    port = server.server_address[1]
    body = {"model": "mock", "stream": True, "max_tokens": 3,
            "messages": [{"role": "user", "content": "안녕"}]}

    print("[1] 스트리밍 응답의 원문")
    c, r = post(port, body)
    print(r.status, r.getheader("Content-Type"))
    lines = [x.decode().rstrip() for x in r if x.strip()]
    for line in lines:
        print(line.replace(json.loads(lines[0][6:])["created"].__str__(), "0"))
    c.close()

    print("\n[2] 세 조각만 읽고 연결을 끊기")
    c, r = post(port, body | {"max_tokens": 500})
    got = 0
    while got < 3:
        got += r.readline().startswith(b"data:")
    began = time.monotonic()
    r.close()
    c.close()
    while state.running and time.monotonic() - began < 2:
        time.sleep(0.005)
    print("읽은 조각:", got, "| 서버에서 실행 중인 요청:", state.running)

    print("\n[3] 형식이 틀린 요청")
    c, r = post(port, {"model": "mock"})
    print(r.status, r.read().decode())
    c.close()
    server.shutdown()
    server.server_close()


if __name__ == "__main__":
    main()
