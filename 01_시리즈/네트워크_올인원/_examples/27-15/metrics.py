"""ALB의 접근 기록을 CloudWatch의 지표처럼 세요(CloudWatch는 1분마다 이 셈을 해 둬요).     alb_log shop-alb | metrics.py"""
import math, sys
rows = [l.split() for l in sys.stdin if l.startswith("http")]
wait = sorted(float(r[6]) for r in rows if float(r[6]) >= 0)                           # target_processing_time: 대상의 답이 시작되기까지
p = lambda q: wait[max(0, math.ceil(len(wait) * q / 100) - 1)]
print(f"RequestCount {len(rows)}   ELB_5XX {sum(r[8][0] == '5' and r[9] == '-' for r in rows)}   Target_5XX {sum(r[9][0] == '5' for r in rows)}"
      + (f"   TargetResponseTime 평균 {sum(wait) / len(wait):.2f}초, p50 {p(50):.2f}초, p99 {p(99):.2f}초" if wait else "   TargetResponseTime 없음"))
