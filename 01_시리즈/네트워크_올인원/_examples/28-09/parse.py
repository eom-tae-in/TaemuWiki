"""같은 바이트를 읽는 방법 두 가지로 읽어, 요청이 몇 개로 보이는지 세요. 길이(Content-Length)와 조각(Transfer-Encoding)이 함께 적힌 요청이에요"""
import re, socket, sys

RAW = b"POST /cart HTTP/1.1\r\nHost: api.example.com\r\nContent-Length: 42\r\nTransfer-Encoding: chunked\r\n\r\n0\r\n\r\nGET /second HTTP/1.1\r\nX-Note: hello\r\n"


def read(raw, by):
    seen = []
    while b"\r\n" in raw:
        head, _, rest = raw.partition(b"\r\n\r\n"); seen.append(head.split(b"\r\n")[0].decode()); size = re.search(rb"Content-Length: (\d+)", head)
        raw = rest[int(size[1]):] if by == "length" and size else rest.split(b"0\r\n\r\n", 1)[1] if b"chunked" in head else b""
    return seen


if sys.argv[1:] == ["send"]:
    s = socket.create_connection(("api.example.com", 443), 2); s.sendall(RAW); print("nginx의 답:", s.recv(200).split(b"\r\n")[0].decode())
else:
    for by, label in (("length", "길이로 읽는 서버"), ("chunk", "조각으로 읽는 서버")): found = read(RAW, by); print(f"{label}: 요청 {len(found)}개 {found}")
