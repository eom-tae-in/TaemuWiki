"""우리 것의 재고 조사: 이 자리에서 연습용 주소의 문이 몇 개나 열리는지 봐요.   python3 look.py office|gate"""
import socket, sys
from concurrent.futures import ThreadPoolExecutor
if sys.argv[1] == "gate": seats = [("198.51.100.1", p) for p in (22, 80, 443, 1194, 8443, 7844)]
else: seats = [("10.0.10.20", 80), ("10.0.10.30", 80), ("10.0.10.40", 80), ("10.0.10.50", 5432), ("10.0.10.60", 631), ("10.0.10.70", 554)]
NAME = {"10.0.10.20": "위키", "10.0.10.30": "코드 저장소", "10.0.10.40": "급여", "10.0.10.50": "DB", "10.0.10.60": "프린터", "10.0.10.70": "카메라", "198.51.100.1": "회사"}
def one(s):
    try: socket.create_connection(s, 1).close(); return True
    except OSError: return False
got = [s for s, ok in zip(seats, ThreadPoolExecutor(8).map(one, seats)) if ok]
print(f"열린 문 {len(got)}개" + ("  " + ", ".join(f"{NAME[a]}:{p}" for a, p in got) if got else ""))
