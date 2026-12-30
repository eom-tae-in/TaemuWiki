"""27-05: 같은 양을 연결 여러 개로 나눠 받아요.   python3 many.py 전체MB 연결수"""
import sys
import threading
import time
import urllib.request

total, n = int(sys.argv[1]), int(sys.argv[2])


def get():
    urllib.request.urlopen(f"http://db:3306/mb/{total // n}").read()


begin = time.time()
jobs = [threading.Thread(target=get) for _ in range(n)]
[j.start() for j in jobs]; [j.join() for j in jobs]
took = time.time() - begin
print(f"연결 {n}개: {total}MB를 {took:.1f}초, 1초에 {total / took:.1f}MB")
