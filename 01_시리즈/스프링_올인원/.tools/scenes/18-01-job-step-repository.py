from anim import Scene

S = Scene(
    "배치 실행이 일지에 한 줄씩 기록되는 과정",
    "스케줄러가 11월 4일 정산을 시작한다. JobOperator는 일지에서 같은 실행이 있었는지 확인하고 새 기록을 적는다. 집계와 리포트 Step을 차례로 실행하며 상태와 건수를 남긴다. "
    "Step이 실패하면 뒤 Step은 시작하지 않고 Job은 실패로 적힌다.",
    [(2.6, "① 11월 4일 정산을 시작해 주세요!"),
     (2.8, "② 일지부터 봐요. 같은 이름, 같은 날짜로 한 적이 있나요?"),
     (2.6, "③ 처음이네요. 새 기록을 적어요"),
     (2.6, "④ STARTED로 적고 Step을 순서대로 실행해요"),
     (3.2, "⑤ Step마다 시작과 끝, 읽고 쓴 건수를 적어요"),
     (3.4, "⑥ 만약 집계가 실패하면? 리포트는 시작조차 안 해요"),
     (3.0, "⑦ 다 성공하면 마지막 Step의 상태가 Job의 상태가 돼요")],
    h=500, head="배치는 일지를 써요")

S.box(24, 90, 140, 70, "스케줄러", "매일 새벽", "ink", size=15)
S.box(210, 90, 170, 70, "JobOperator", None, "aux", size=16)
S.box(210, 90, 170, 70, "JobOperator", "확인해 볼게요", "flow", on=(1, 3), size=16)
S.panel(24, 196, 356, 220, "dailySettlementJob")
for x, n, s, st in [(40, "① 집계", "aggregate", 0), (210, "② 리포트", "report", 1)]:
    S.box(x, 246, 154, 100, n, "기다림", "aux", on=(1, 3), size=16)
    if st == 0:
        S.box(x, 246, 154, 100, n, "실행 중", "flow", on=(4, 4), size=16)
        S.box(x, 246, 154, 100, n, "완료", "ok", on=(5, 5), size=16)
        S.box(x, 246, 154, 100, n, "실패!", "bad", on=(6, 6), size=16)
        S.box(x, 246, 154, 100, n, "완료", "ok", on=(7, 7), size=16)
    else:
        S.box(x, 246, 154, 100, n, "기다림", "aux", on=(4, 4), size=16)
        S.box(x, 246, 154, 100, n, "실행 중", "flow", on=(5, 5), size=16)
        S.box(x, 246, 154, 100, n, "시작 안 함", "aux", on=(6, 6), size=16, dash=True)
        S.box(x, 246, 154, 100, n, "완료", "ok", on=(7, 7), size=16)
S.arrow(194, 296, 210, 296, "aux")
S.panel(430, 74, 346, 342, "JobRepository (일지)")
S.text(603, 230, "11월 4일 기록 없음", 14, "aux", on=(1, 2))
S.box(446, 108, 314, 50, "JobInstance", "정산 · 2026-11-04", "warn", on=(3, 7), size=14)
S.box(446, 170, 314, 50, "JobExecution", "STARTING", "aux", on=(3, 3), size=14)
S.box(446, 170, 314, 50, "JobExecution", "STARTED", "flow", on=(4, 5), size=14)
S.box(446, 170, 314, 50, "JobExecution", "FAILED", "bad", on=(6, 6), size=14)
S.box(446, 170, 314, 50, "JobExecution", "COMPLETED", "ok", on=(7, 7), size=14)
S.box(446, 246, 314, 60, "StepExecution · 집계", "STARTED", "flow", on=(4, 4), size=14)
S.box(446, 246, 314, 60, "StepExecution · 집계", "COMPLETED · 읽고 쓴 건수", "ok", on=(5, 5), size=14)
S.box(446, 246, 314, 60, "StepExecution · 집계", "FAILED", "bad", on=(6, 6), size=14)
S.box(446, 246, 314, 60, "StepExecution · 집계", "COMPLETED · 읽고 쓴 건수", "ok", on=(7, 7), size=14)
S.box(446, 322, 314, 60, "StepExecution · 리포트", "STARTED", "flow", on=(5, 5), size=14)
S.text(603, 356, "리포트 기록은 없어요", 13, "bad", on=(6, 6))
S.box(446, 322, 314, 60, "StepExecution · 리포트", "COMPLETED", "ok", on=(7, 7), size=14)
S.dot([(164, 125), (210, 125)], 1, "flow", "11월 4일 정산", start=0.1, end=0.75)
S.dot([(380, 125), (520, 215)], 2, "flow", "한 적 있나요?", start=0.1, end=0.75)
S.dot([(380, 125), (446, 140)], 3, "warn", "새로 적기", start=0.1, end=0.65)
S.dot([(295, 160), (117, 250)], 4, "flow", "시작", start=0.05, end=0.5)
S.dot([(194, 270), (446, 276)], 5, "ok", "집계 끝!", start=0.02, end=0.4)
S.dot([(364, 300), (446, 345)], 5, "flow", "리포트 시작", start=0.5, end=0.88)
S.dot([(194, 270), (446, 276)], 6, "bad", "실패", start=0.05, end=0.45)
S.dot([(446, 276), (446, 195)], 6, "bad", "Job도 실패", start=0.55, end=0.85)
S.dot([(364, 300), (446, 345)], 7, "ok", "끝!", start=0.05, end=0.4)
S.dot([(446, 340), (446, 195)], 7, "ok", "Job 완료", start=0.48, end=0.85)
