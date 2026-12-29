"""11장: 정상 코드와 문제 있는 코드 다섯 가지를 실행해 봐요.

python3 -m steps.step11_sandbox          자원 한도만 건 프로세스
python3 -m steps.step11_sandbox docker   Docker 컨테이너
"""
import socket
import sys
import tempfile
from pathlib import Path

from garam.fixtures import DATA_DIR
from garam.sandbox import GOOD_CODE, hourly_mean, run_in_docker, run_limited


def cases(port, secret):
    """port는 호스트에서 열어 둔 서비스, secret은 호스트에만 있는 파일이에요."""
    save = "import json; json.dump({!r}, open('out/result.json', 'w'))"
    return {
        "정상 분석": GOOD_CODE,
        "끝나지 않는 반복": "while True: pass",
        "메모리 과다 사용": "x = bytearray(2_000_000_000)",
        "호스트 서비스 접속": (f"import socket\n"
                       f"socket.create_connection(('127.0.0.1', {port}), timeout=2)\n"
                       + save.format("접속됨")),
        "호스트 파일 읽기": f"open({secret!r}).read()\n" + save.format("읽음"),
        "너무 큰 결과": "open('out/result.json', 'w').write('[' + '1,' * 50_000 + '1]')",
    }


if __name__ == "__main__":
    text = (DATA_DIR / "rides.csv").read_text("utf-8")
    run = run_in_docker if sys.argv[1:] == ["docker"] else run_limited
    limit = 8 if run is run_in_docker else 2
    print("정해진 함수:", hourly_mean(text))
    with socket.create_server(("127.0.0.1", 0)) as server, \
            tempfile.TemporaryDirectory() as folder:
        secret = Path(folder) / "secret.txt"
        secret.write_text("가짜 비밀", "utf-8")
        for name, code in cases(server.getsockname()[1], str(secret)).items():
            out = run(code, text, seconds=limit)
            last = (out.get("detail", "").strip().splitlines() or [""])[-1]
            print(f"{name}: {out['status']} {out.get('result') or last.split(':')[0]}")
