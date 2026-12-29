"""15번 인프라 및 클라우드의 그림. 실행 결과는 labs/15의 .out 파일에서 옮겨 적었어요."""
from kit import Fig, pairs, seq

# ---- 대표 그림 01 ----
f = Fig("Pod를 8개로 늘려도 일에 따라 달라요 (실측)", 260, "Pod 1개와 8개의 초당 처리량. 서로 부딪히지 않는 일은 220건에서 1,056건으로 늘고, 같은 행을 고치는 일은 275건에서 225건으로 줄어든 막대그래프")
f.text(24, 80, "부딪히지 않는 일", 15, "good", True); f.bars(24, 90, [("Pod 1개", 220, "rest", "220건"), ("Pod 8개", 1056, "good", "1,056건")], 0.48, h=24, gap=8, label=80)
f.text(24, 172, "같은 행을 고치는 일", 15, "bad", True); f.bars(24, 182, [("Pod 1개", 275, "rest", "275건"), ("Pod 8개", 225, "bad", "225건")], 0.48, h=24, gap=8, label=80); f.end(248); f.put("15_늘려도_다른_결과")

f = Fig("Pod를 늘리자 DB가 거절했어요", 190, "저녁에 응답이 느려져 Pod를 3개에서 8개로 늘리자, 늘어난 연결을 DB가 거절해 응답이 더 느려진 흐름")
for i, (t, s, tone) in enumerate((("응답이 느림", "저녁 6시", "shared"), ("Pod 3개 → 8개", "버튼 하나", "main"), ("DB가 거절", "연결 자리가 없음", "bad"))): x = 24 + i * 240; f.box(x, 74, 192, 62, t, sub=s, tone=tone); f.arrow(x - 48, 105, x, 105, tone="rest") if i else None
f.end(150); f.put("15_늘리자_거절한_DB")

f = Fig("붐빌 때만 빌리고 돌려줘요", 230, "하루 중 아침과 낮에는 컴퓨터 세 대, 저녁에만 여덟 대, 밤에는 두 대를 쓰는 예시 막대그래프")
for i, (t, n, tone) in enumerate((("아침", 3, "main"), ("낮", 3, "main"), ("저녁", 8, "shared"), ("밤", 2, "main"))): x = 90 + i * 150; h = n * 15; f.bar(x, 190 - h, 90, h, tone); f.text(x + 45, 182 - h, f"{n}대", 15, tone, True, "middle"); f.text(x + 45, 212, t, 14, "plain", True, "middle")
f.line(60, 190, 660, 190, "rest"); f.end(222); f.put("15_붐빌_때만_빌리기")

# ---- 03 ----
f = Fig("같은 프로세스를 안과 밖에서 봤어요 (실측)", 220, "sleep 프로세스 하나가 컨테이너 안에서는 1번, 밖의 호스트에서는 6502번으로 보이고 커널은 하나인 그림")
f.panel(24, 64, 300, 82, "컨테이너 안에서", "main"); f.text(174, 126, "1번 sleep", 18, "main", True, "middle"); f.panel(396, 64, 300, 82, "밖에서", "good"); f.text(546, 126, "6502번 sleep", 18, "good", True, "middle"); f.line(324, 118, 396, 118, "shared", True, 2.4); f.text(360, 106, "같은 것", 14, "shared", True, "middle"); f.box(24, 162, 672, 38, "커널 하나", tone="rest", size=16); f.end(208); f.put("15_안과_밖의_같은_프로세스")

f = Fig("VM은 커널이 저마다, 컨테이너는 함께", 262, "VM 둘은 각자의 커널 위에서 앱이 돌고, 컨테이너 둘은 커널 하나를 함께 쓰는 비교")
f.text(170, 78, "VM", 16, "shared", True, "middle"); f.text(540, 78, "컨테이너", 16, "good", True, "middle")
for i, a in enumerate(("대여 앱", "통계 앱")): f.box(24 + i * 152, 92, 140, 44, a, tone="plain", size=16); f.box(24 + i * 152, 142, 140, 44, f"커널 {'AB'[i]}", tone="shared", size=16); f.box(404 + i * 152, 92, 140, 44, a, tone="plain", size=16)
f.box(24, 192, 292, 40, "물리 서버", tone="rest", size=16); f.box(404, 142, 292, 44, "커널 하나", tone="good", size=16); f.box(404, 192, 292, 40, "물리 서버나 VM", tone="rest", size=16); f.end(244); f.put("15_커널의_수")

f = Fig("프로세스 하나를 네 방향에서 봐요", 270, "프로세스가 누구인지는 ps, 누구의 권한인지는 id, 무엇을 열고 있는지는 fd 폴더, 누구와 이야기하는지는 ss로 보는 그림")
f.box(275, 126, 170, 60, "프로세스", tone="main")
for x, y, t, c, tone, a in ((24, 70, "누가 도나", "ps", "good", (190, 96, 275, 138)), (530, 70, "누구의 권한인가", "id", "good", (530, 96, 445, 138)), (24, 190, "무엇을 열었나", "/proc/PID/fd", "shared", (190, 216, 275, 174)), (530, 190, "누구와 이야기하나", "ss", "shared", (530, 216, 445, 174))): f.box(x, y, 166, 52, t, sub=c, tone=tone, size=15); f.arrow(*a, tone=tone)
f.end(256); f.put("15_네_방향에서_보기")

f = Fig("프로세스에 세 가지를 씌운 것이에요", 240, "이미지는 시작할 파일을, 네임스페이스는 보이는 것을, 제어 그룹은 쓰는 양을 정해 보통 프로세스를 컨테이너로 만드는 그림")
for i, (t, s, tone) in enumerate((("이미지", "어떤 파일로 시작하나", "main"), ("네임스페이스", "무엇이 보이나", "good"), ("제어 그룹", "얼마나 쓰나", "shared"))): y = 66 + i * 54; f.box(24, y, 170, 44, t, tone=tone, size=16); f.text(210, y + 28, s, 15, tone, True); f.arrow(350, y + 22, 520, 142, tone=tone)
f.box(520, 112, 176, 60, "프로세스", sub="= 컨테이너", tone="plain"); f.end(226); f.put("15_씌운_세_가지")

f = Fig("DB는 바깥에서 바로 올 길이 없어요", 230, "인터넷에서 공개 서브넷의 로드밸런서로 들어와 비공개 서브넷의 앱과 DB로 이어지고, 인터넷에서 DB로 바로 가는 길은 없는 그림")
f.box(24, 96, 100, 56, "인터넷", tone="rest", size=16); f.panel(164, 64, 180, 108, "공개 서브넷", "shared"); f.box(180, 102, 148, 50, "로드밸런서", tone="shared", size=16); f.panel(384, 64, 312, 108, "비공개 서브넷", "good"); f.box(400, 102, 120, 50, "앱", tone="good"); f.box(560, 102, 120, 50, "DB", tone="good")
f.arrow(124, 127, 180, 127); f.arrow(328, 127, 400, 127); f.arrow(520, 127, 560, 127); f.line(74, 152, 74, 200, "bad", True); f.line(74, 200, 620, 200, "bad", True); f.line(620, 200, 620, 172, "bad", True); f.cross(350, 200); f.end(216); f.put("15_바로_올_길이_없는_DB")

f = Fig("연결이 안 되면 이 순서로 봐요", 190, "이름이 주소로 바뀌는지, 길이 있는지, 방화벽을 지나는지, 상대가 듣고 있는지 순서로 확인하는 그림")
for i, (t, s) in enumerate((("이름", "DNS"), ("길", "라우팅"), ("문", "방화벽"), ("귀", "듣는 포트"))): x = 24 + i * 176; f.box(x, 74, 144, 60, t, sub=s, tone=("main", "good", "shared", "plan")[i]); f.arrow(x - 32, 104, x, 104, tone="rest") if i else None
f.end(148); f.put("15_이름_길_문_귀")

# ---- 04 ----
f = Fig("적어 둔 수와 비교해서 채워요 (실측)", 250, "Pod가 셋이어야 한다고 적혀 있는데 하나를 지워 둘이 되면, 컨트롤러가 비교해 5.9초 뒤 새 이름의 Pod를 더해 셋을 맞추는 그림")
f.box(24, 66, 672, 40, "적어 둔 것: Pod는 3개여야 해요", tone="shared", size=16)
for k, (t, n, x) in enumerate((("하나를 지움", 2, 24), ("5.9초 뒤", 3, 400))):
    f.text(x, 138, t, 15, "bad" if not k else "good", True)
    for i in range(3): f.box(x + i * 100, 150, 88, 52, "Pod" if i < n else "", sub="새 이름" if k and i == 2 else "", tone="good" if k and i == 2 else "main" if i < n else "rest", dashed=i >= n, size=16)
f.arrow(320, 176, 396, 176, tone="rest"); f.end(216); f.put("15_적어_둔_수와_비교")

f = Fig("정하는 쪽과 실제로 돌리는 쪽이 따로 있어요", 270, "컨트롤 플레인에는 API 서버와 etcd와 컨트롤러와 스케줄러가 있고, 노드에는 kubelet과 컨테이너 런타임과 Pod가 있는 그림")
f.panel(24, 64, 330, 180, "컨트롤 플레인", "shared"); f.box(40, 104, 142, 56, "API 서버", sub="모든 요청의 문", tone="shared", size=16); f.box(196, 104, 142, 56, "etcd", sub="기록", tone="shared", size=16); f.box(40, 174, 142, 56, "컨트롤러", sub="차이를 줄임", tone="shared", size=16); f.box(196, 174, 142, 56, "스케줄러", sub="자리를 정함", tone="shared", size=16)
f.panel(420, 64, 276, 180, "노드마다", "good"); f.box(436, 104, 118, 56, "kubelet", sub="켜고 확인", tone="good", size=16); f.box(562, 104, 118, 56, "런타임", sub="컨테이너", tone="good", size=16); f.box(436, 174, 244, 56, "Pod", tone="main"); f.arrow(420, 132, 354, 132, tone="main"); f.arrow(495, 160, 495, 174, tone="good"); f.end(252); f.put("15_정하는_쪽과_돌리는_쪽")

f = Fig("바뀌는 Pod를 바뀌지 않는 이름으로 불러요", 260, "바깥의 요청이 진입점을 거쳐 rental이라는 Service로 오고, Service가 Pod 셋 중 하나로 보내며, Deployment가 Pod의 수를 지키는 그림")
f.box(24, 120, 120, 60, "진입점", sub="밖에서 들어옴", tone="rest", size=16); f.arrow(144, 150, 210, 150); f.box(210, 120, 150, 60, "Service", sub="이름: rental", tone="shared")
for i in range(3): y = 72 + i * 58; f.box(440, y, 100, 44, "Pod", tone="main", size=16); f.arrow(360, 150, 440, y + 22, tone="shared"); f.line(540, y + 22, 580, 150, "good", True)
f.box(580, 120, 116, 60, "Deployment", sub="3개를 지킴", tone="good", size=15); f.end(250); f.put("15_바뀌지_않는_이름")

pairs("15_셋이_같은_확률", "규칙을 차례로 만나면 셋이 같은 확률이에요 (실측)", "노드의 네트워크 규칙. 첫 규칙은 1/3, 다음 규칙은 남은 2/3의 절반인 1/3, 마지막은 나머지 1/3을 Pod에 보내는 표",
      [("", "첫 규칙", "--probability [[0.33333333349]] → Pod", "1/3", "good"), ("", "다음 규칙", "--probability [[0.50000000000]] → Pod", "1/3", "good"), ("", "마지막 규칙", "→ Pod", "1/3", "good")], "", ("순서", "실제 규칙", "연결이 갈 확률"), (124, 370, 134))

f = Fig("실패했을 때 하는 일이 달라요", 250, "시작 확인과 살아 있음 확인이 실패하면 컨테이너를 다시 켜고, 준비 확인이 실패하면 요청만 보내지 않는 비교")
for i, (t, q, r, tone) in enumerate((("시작", "다 켜졌나요?", "다시 켜요", "bad"), ("살아 있음", "다시 켜야만 낫나요?", "다시 켜요", "bad"), ("준비", "지금 받을 수 있나요?", "요청만 안 보내요", "shared"))): y = 66 + i * 58; f.box(24, y, 130, 46, t, tone="main", size=16); f.box(170, y, 240, 46, q, tone="plain", size=16); f.arrow(410, y + 23, 476, y + 23, tone=tone); f.box(476, y, 220, 46, r, tone=tone, size=16)
f.text(443, 58, "아니요", 14, "rest", True, "middle"); f.end(240); f.put("15_실패했을_때_하는_일")

f = Fig("DB가 느려졌을 뿐인데 앱이 모두 사라져요", 200, "살아 있음 확인에 DB 접속을 넣으면 DB가 10초 느려질 때 모든 Pod가 실패로 답하고 함께 다시 켜져 앱이 0개가 되는 흐름")
for i, (t, s, tone) in enumerate((("DB가 10초 느림", "", "shared"), ("모든 Pod가 \"아니요\"", "", "main"), ("모두 다시 켜짐", "", "bad"), ("앱 0개", "", "bad"))): x = 24 + i * 174; f.box(x, 78, 150, 56, t, tone=tone, size=15); f.arrow(x - 24, 106, x, 106, tone="rest") if i else None
f.end(150); f.put("15_모두_함께_다시_켜짐")

f = Fig("요청량은 자리, 제한은 벽이에요", 230, "노드의 메모리 막대에서 요청량 160Mi만큼 자리를 잡아 두고, 실제 사용은 제한 256Mi 벽까지만 갈 수 있는 그림")
f.text(24, 98, "잡아 둔 자리", 15, "main", True); f.bar(160, 78, 320, 32, "main", "요청량 160Mi"); f.text(24, 152, "실제 사용", 15, "good", True); f.bar(160, 132, 430, 32, "good", "늘었다 줄었다 해요"); f.line(672, 66, 672, 178, "bad", width=3); f.text(672, 200, "제한 256Mi", 15, "bad", True, "end"); f.end(214); f.put("15_자리와_벽")

pairs("15_자리가_없거나_넘치면", "자리가 없으면 기다리고, 벽을 넘으면 죽어요 (실측)", "CPU 100개를 요청한 Pod는 Pending에 머물고, 메모리 40Mi 제한에 200MB 힙을 채운 JVM은 137로 끝난 결과",
      [("", "너무 큰 요청량", '"requests":{"cpu":"[[100]]"}', "Pending\n계속 기다림", "shared"), ("", "작은 제한", '"limits":{"memory":"[[40Mi]]"}', "137\nOOMKilled", "bad")], "", ("적은 것", "실제 설정", "결과"), (134, 370, 124))

f = Fig("늘어나기까지 40초가 넘게 걸렸어요 (실측)", 262, "부하를 준 뒤 Pod 수의 변화. 42초까지 1개, 47초에 4개, 63초에 6개가 된 계단 그래프")
X = lambda s: 70 + s * 9.4
Y = lambda n: 210 - n * 22
f.line(X(0), Y(0), X(66), Y(0), "rest")
for a, b, n in ((0, 47, 1), (47, 63, 4), (63, 66, 6)): f.line(X(a), Y(n), X(b), Y(n), "main", width=4)
f.line(X(47), Y(1), X(47), Y(4), "main", width=4); f.line(X(63), Y(4), X(63), Y(6), "main", width=4)
f.text(X(20), Y(1) - 10, "1개", 16, "main", True, "middle"); f.text(X(54), Y(4) - 10, "4개", 16, "main", True, "middle"); f.text(X(63), Y(6) - 10, "6개", 16, "main", True, "middle")
for s, t in ((0, "부하 시작"), (31, "31초: 지표가 보임"), (47, "47초"), (63, "63초")): f.text(X(s), 234, t, 14, "rest", False, "start" if s == 0 else "middle"); f.line(X(s), Y(0), X(s), Y(0) + 6, "rest")
f.end(246); f.put("15_늘어나기까지")

f = Fig("밀어 넣지 않고 클러스터가 가져가요", 240, "CI가 클러스터에 직접 배포하면 관리자 열쇠를 밖에 줘야 하지만, GitOps는 클러스터 안의 도구가 저장소를 보고 가져와 계속 맞추는 비교")
for i, (t, b, tone, n) in enumerate((("밀어 넣기", "CI", "bad", "열쇠를 밖에 줌"), ("GitOps", "저장소", "good", "열쇠가 안에 있음"))): y = 72 + i * 78; f.text(24, y + 33, t, 15, tone, True); f.box(130, y, 140, 54, b, tone="main"); f.box(420, y, 140, 54, "클러스터", tone=tone); f.arrow(270, y + 27, 420, y + 27, "배포", tone=tone) if not i else f.arrow(420, y + 27, 270, y + 27, "계속 확인", tone=tone); f.text(574, y + 33, n, 14, tone, True)
f.end(218); f.put("15_클러스터가_가져가요")

# ---- 05 ----
f = Fig("허락된 수, 열린 수, 일하는 수는 달라요 (실측)", 220, "Pod 8개, 풀 상한 20일 때 설정상 최대 연결은 160개, 실제 열린 연결은 97개, 일하는 연결은 0개인 막대그래프")
f.bars(24, 74, [("허락된 최대", 160, "rest", "160개"), ("열린 연결", 97, "main", "97개"), ("일하는 연결", 0, "good", "0개")], 2.9, h=30, gap=14, label=130); f.end(204); f.put("15_세_가지_연결_수")

f = Fig("모두 적힌 것을 보고 자기 일만 해요", 230, "배포 선언을 적으면 Deployment 컨트롤러, ReplicaSet 컨트롤러, 스케줄러, kubelet이 차례로 기록을 보고 일하고 준비되면 요청이 오는 순서")
S = (("선언을 적음", "API 서버", "shared"), ("버전을 만듦", "Deployment", "main"), ("Pod 셋을 적음", "ReplicaSet", "main"), ("노드를 고름", "스케줄러", "main"), ("컨테이너를 켬", "kubelet", "good"), ("요청이 옴", "Service 규칙", "good"))
for i, (t, s, tone) in enumerate(S): x = 24 + (i % 3) * 240; y = 68 + (i // 3) * 82; f.box(x, y, 192, 58, t, sub=s, tone=tone, size=16); f.arrow(x - 48, y + 29, x, y + 29, tone="rest") if i % 3 else None
f.line(600, 126, 600, 138, "rest"); f.line(600, 138, 120, 138, "rest"); f.arrow(120, 138, 120, 150, tone="rest"); f.end(218); f.put("15_적힌_것을_보고")

f = Fig("곱하면 허락된 최대가 나와요", 220, "Pod 3개에 풀 상한 20을 곱하면 60으로 DB가 받아 주는 97 안이지만, 8개면 160으로 넘는 비교")
for i, (n, r, w, tone) in enumerate(((3, "60", "97 안", "good"), (8, "160", "97을 넘음", "bad"))):
    y = 72 + i * 66
    for k in range(n): f.box(24 + k * 42, y + 6, 34, 34, "20", tone="main", size=14)
    f.text(380, y + 29, f"= {r}", 19, tone, True); f.box(480, y, 216, 46, w, tone=tone, size=16)
f.end(196); f.put("15_곱해서_나온_최대")

f = Fig("배포 중에는 옛것과 새것이 함께 쥐어요 (실측)", 220, "Pod 8개, 풀 상한 5의 연결 수. 배포 전 40개, 배포 중 가장 많을 때 65개, 배포 뒤 40개")
f.bars(24, 74, [("배포 전", 40, "main", "40개"), ("배포 중", 65, "bad", "65개: 도는 Pod 9 + 끝나는 Pod 4"), ("배포 뒤", 40, "main", "40개")], 4.6, h=30, gap=14, label=90); f.end(204); f.put("15_배포_중의_연결")

seq("15_끝나는_중에도_오는_요청", "주소가 빠지는 데 시간이 걸려요", "kubelet이 Pod에 끝내라는 신호를 보낸 뒤에도 노드들의 규칙에서 주소가 빠지기 전까지 요청이 오고, Pod가 받은 일을 마친 뒤 끝나는 순서", ("kubelet", "끝나는 Pod", "노드의 규칙"),
    [("kubelet", "끝나는 Pod", "TERM: 끝내 주세요"), ("노드의 규칙", "노드의 규칙", "주소를 빼는 중", "shared"), ("노드의 규칙", "끝나는 Pod", "아직 오는 요청", "bad"), ("끝나는 Pod", "끝나는 Pod", "받은 일을 마침", "good"), ("kubelet", "끝나는 Pod", "30초 넘으면 KILL", "rest")], "", 40)

f = Fig("기다렸다 끝내면 실패가 없어요 (실측)", 190, "배포하며 보낸 요청 중 실패한 수. 준비 확인과 우아한 종료가 있으면 0건, 둘 다 없으면 56건")
f.bars(24, 76, [("둘 다 있음", 0, "good", "실패 0건"), ("둘 다 없음", 56, "bad", "실패 56건")], 7.4, h=30, gap=16, label=110); f.end(170); f.put("15_배포하며_실패한_요청")

f = Fig("켜지지 않는 버전을 배포하면 (실측)", 240, "준비 확인이 있으면 새 Pod가 준비되지 않아 배포가 멈추고 옛 Pod 셋이 계속 일해 실패가 없지만, 없으면 끝까지 바뀌어 요청 430건이 모두 실패한 비교")
for i, (t, r, tone) in enumerate((("준비 확인 있음", "실패 0건", "good"), ("준비 확인 없음", "430건 모두 실패", "bad"))):
    y = 74 + i * 74; f.text(24, y + 31, t, 15, tone, True)
    for k in range(3): f.box(150 + k * 84, y, 74, 50, "옛 Pod" if not i else "새 Pod", tone="good" if not i else "bad", size=14)
    if not i: f.box(402, y, 74, 50, "새 Pod", tone="rest", dashed=True, size=14)
    f.arrow(486, y + 25, 530, y + 25, tone=tone); f.box(530, y, 166, 50, r, tone=tone, size=16)
f.end(214); f.put("15_켜지지_않는_버전")

# ---- 06 ----
f = Fig("지금의 천장이 Pod인가요?", 270, "천장이 앱의 CPU나 DB 풀이면 Pod를 늘려 나아지고, DB의 CPU나 같은 행의 락이나 바깥 서비스면 늘려도 나아지지 않는 구분")
f.panel(24, 64, 322, 178, "늘리면 나아져요", "good"); f.panel(374, 64, 322, 178, "늘려도 소용없어요", "bad")
for i, t in enumerate(("앱의 CPU", "앱의 DB 풀")): f.box(44, 104 + i * 62, 282, 48, t, tone="good")
for i, t in enumerate(("DB의 CPU, 디스크", "같은 행의 락", "바깥 서비스")): f.box(394, 102 + i * 45, 282, 38, t, tone="bad", size=16)
f.end(250); f.put("15_천장이_어디인가")

f = Fig("DB가 가진 100개를 나눠 써요", 250, "연결 100개 중 관리자 3, 통계 10, 여유 7을 떼면 앱의 몫은 80이고, 최악의 Pod 16개로 나누면 풀 상한은 5인 그림")
w = 6.72; x = 24
for n, t, tone in ((80, "대여 앱 80", "main"), (10, "통계 10", "good"), (7, "7", "shared"), (3, "3", "bad")): f.bar(x, 72, n * w, 44, tone, t); x += n * w
f.text(24 + 93.5 * w, 136, "여유", 13, "shared", True, "middle"); f.text(24 + 98.5 * w, 136, "관리자", 13, "bad", True, "middle")
f.arrow(290, 116, 290, 160, tone="main"); f.box(24, 160, 270, 52, "80 ÷ 최악의 Pod 16개", tone="plain", size=16); f.arrow(294, 186, 350, 186, tone="good"); f.box(350, 160, 190, 52, "풀 상한 5", tone="good"); f.end(226); f.put("15_연결_예산")

f = Fig("한쪽은 늘다가 꺾이고, 한쪽은 처음부터 그대로예요 (실측)", 300, "Pod 1, 2, 4, 8개의 초당 처리량. 부딪히지 않는 일은 220, 452, 814, 1,056건, 같은 행을 고치는 일은 275, 266, 249, 225건")
for i, (n, a, b) in enumerate(((1, 220, 275), (2, 452, 266), (4, 814, 249), (8, 1056, 225))):
    x = 60 + i * 162; ha, hb = a * 0.155, b * 0.155; f.bar(x, 240 - ha, 56, ha, "good"); f.text(x + 28, 232 - ha, f"{a:,}", 14, "good", True, "middle"); f.bar(x + 62, 240 - hb, 56, hb, "bad"); f.text(x + 90, 232 - hb, f"{b}", 14, "bad", True, "middle"); f.text(x + 59, 262, f"Pod {n}개", 15, "plain", True, "middle")
f.line(40, 240, 690, 240, "rest"); f.text(60, 76, "부딪히지 않는 일", 14, "good", True); f.text(60, 98, "같은 행을 고치는 일", 14, "bad", True); f.end(276); f.put("15_꺾이는_천장")

f = Fig("셋이어도 한 노드에 있으면 함께 죽어요", 230, "Pod 셋이 한 노드에 있으면 노드가 죽을 때 모두 사라지고, 세 노드에 흩어 놓으면 둘이 남는 비교")
f.panel(24, 64, 210, 110, "노드 하나", "bad")
for k in range(3): f.box(36 + k * 64, 108, 58, 46, "Pod", tone="bad", size=15, dashed=True)
f.text(129, 198, "0개 남음", 15, "bad", True, "middle")
for k in range(3): f.panel(290 + k * 138, 64, 130, 110, "노드", "bad" if k == 0 else "good"); f.box(320 + k * 138, 108, 70, 46, "Pod", tone="bad" if k == 0 else "good", size=15, dashed=k == 0)
f.text(493, 198, "2개 남음", 15, "good", True, "middle"); f.end(212); f.put("15_한_노드에_모이면")

# ---- 07 ----
f = Fig("앱과 팀이 늘 때 옮겨요", 200, "앱이 적고 배포가 드물면 VM, 앱이 몇 개고 인프라 담당이 없으면 관리형 컨테이너 서비스, 앱과 팀이 여럿이면 관리형 Kubernetes를 고르는 순서")
for i, (t, s, tone) in enumerate((("VM 두 대", "배포가 드묾", "rest"), ("관리형 컨테이너", "앱 몇 개, 담당 없음", "good"), ("관리형 Kubernetes", "앱과 팀이 여럿", "main"))): x = 24 + i * 236; f.box(x, 76, 200, 62, t, sub=s, tone=tone, size=16); f.arrow(x - 36, 107, x, 107, tone="rest") if i else None
f.end(154); f.put("15_늘_때_옮기기")

# ---- 10 ----
f = Fig("자리는 다 찼는데 일하는 것은 9개예요", 170, "DB의 앱용 연결 97개 중 9개만 일하고 88개는 놀면서 자리를 차지한 막대")
f.bar(24, 74, 62, 46, "good", "9"); f.bar(86, 74, 610, 46, "rest", "놀고 있는 연결 88"); f.text(55, 142, "일함", 14, "good", True, "middle"); f.end(156); f.put("15_놀면서_차지한_자리")
