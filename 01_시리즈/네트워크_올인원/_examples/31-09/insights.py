"""ALB의 접근 기록을 대상마다 묶어요. CloudWatch Logs Insights나 Athena의 GROUP BY가 하는 일이에요.     alb_log shop-alb | insights.py"""
import collections, sys
rows = [l.split() for l in sys.stdin if l.startswith("http")]
by = collections.defaultdict(list)
for r in rows: by[r[4]].append(r)
print("target             requests  elb_5xx  target_5xx  avg(target_processing_time)")
for t, rs in sorted(by.items()):
    took = [float(r[6]) for r in rs if float(r[6]) >= 0]
    print(f"{t:18} {len(rs):8} {sum(r[8][0] == '5' for r in rs):8} {sum(r[9][0] == '5' for r in rs):11}  {f'{sum(took) / len(took):.3f}초' if took else '-1'}")
