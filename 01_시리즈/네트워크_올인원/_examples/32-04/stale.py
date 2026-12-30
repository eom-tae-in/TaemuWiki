"""7번 자전거를 빌리면서 그 대여소의 수가 언제 바뀌는지 봐요"""
import sys, time
sys.path.insert(0, "/ex/32-01")
from api import Phone
p, bike = Phone(), 7
see = lambda when: (lambda s, b, h: print(f"{when:14} {b['bikes']}대  ({h['X-From']})"))(*p.station(bike % 3000 + 1))
time.sleep(5.2); see("빌리기 전"); s, r, _ = p.rent(bike); see("빌린 직후"); time.sleep(5.2); see("5초 뒤"); p.back(r["id"], bike % 3000 + 1)
