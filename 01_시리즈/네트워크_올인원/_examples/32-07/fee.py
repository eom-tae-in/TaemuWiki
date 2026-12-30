"""fee.py 40 60 61 83 140    몇 분을 탔는지로 요금을 셈해요. 1시간 1,000원, 그 뒤 5분마다 200원(예시)"""
import sys
def fee(minutes): return 1000 + max(0, minutes - 60 + 4) // 5 * 200          # +4는 5분이 안 돼도 한 칸으로 올리려고요
for m in map(int, sys.argv[1:]): print(f"{m:4}분  넘은 {max(0, m - 60):3}분  {max(0, m - 60 + 4) // 5:3}칸  {fee(m):6,}원")
