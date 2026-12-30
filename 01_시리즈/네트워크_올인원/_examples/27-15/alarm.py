"""경보가 언제 울리는지 CloudWatch의 규칙대로 셈해요.   alarm.py 기준 M N 1분마다의 값들     값이 없던 분은 - 로 적어요
   최근 N분 가운데 M분이 기준을 넘으면 울려요. 없는 값은 괜찮은 것으로 봐요(notBreaching)"""
import sys
limit, m, n = float(sys.argv[1]), int(sys.argv[2]), int(sys.argv[3]); over = [v != "-" and float(v) > limit for v in sys.argv[4:]]
state = ["울림" if sum(over[max(0, i - n + 1):i + 1]) >= m else "조용" for i in range(len(over))]
on = [i + 1 for i, s in enumerate(state) if s == "울림"]
print(f"{n}분 중 {m}분:", " ".join("■" if s == "울림" else "·" for s in state), f"  울린 분 {', '.join(map(str, on)) or '없음'}")
