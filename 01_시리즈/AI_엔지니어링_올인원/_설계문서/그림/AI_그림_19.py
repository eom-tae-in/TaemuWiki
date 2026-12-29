from ai_fig import Fig

f = Fig("API는 싼 CPU 노드에, 모델은 GPU 노드에 둬요", "사용자의 요청이 CPU 노드의 Core와 Agent를 지나 GPU 노드의 vLLM으로 가는 배치도")
f.box(24, 96, 100, 56, "사용자", tone="rest")
f.box(170, 62, 296, 124, "", tone="main"); f.text(184, 84, "CPU 노드", 14, "main", True)
f.box(188, 98, 110, 54, "Core", sub="2개", tone="plain"); f.box(340, 98, 110, 54, "Agent", sub="2개", tone="plain")
f.box(520, 62, 176, 124, "", tone="plan"); f.text(534, 84, "GPU 노드", 14, "plan", True)
f.box(536, 98, 144, 54, "vLLM", sub="GPU 1장", tone="plain")
f.arrow(124, 124, 188, 124, tone="rest"); f.arrow(298, 124, 340, 124, tone="main"); f.arrow(450, 124, 536, 124, tone="plan")
f.y = 198
f.done("AI-19_한눈에_보기")

f = Fig("초당 0.5건이면 한 대로 충분해요", "한 건이 2초, 자리 8개를 70퍼센트만 채울 때 초당 0.5건은 1대, 4건은 2대, 20건은 8대인 막대")
f.bars([("초당 0.5건", 1, "good", "1대"), ("초당 4건", 2, "main", "2대"), ("초당 20건", 8, "shared", "8대")], 8, label_w=110, value_w=70)
f.done("AI-19_몇_대")

f = Fig("Pod는 GPU 한 장을 통째로 차지해요", "노드 안에 Pod, Pod 안에 컨테이너, 컨테이너 안에 vLLM 프로세스가 있고 Pod가 GPU 한 장을 쓰는 그림")
f.box(24, 64, 672, 150, "", tone="plan"); f.text(40, 88, "노드 (컴퓨터)", 14, "plan", True)
f.box(44, 100, 420, 98, "", tone="main"); f.text(60, 122, "Pod (배치 단위)", 14, "main", True)
f.box(200, 112, 248, 74, "", tone="rest"); f.text(214, 134, "컨테이너", 14, "rest", True)
f.box(300, 124, 132, 50, "프로세스", sub="vllm serve", tone="good")
f.box(552, 116, 124, 66, "GPU 1장", sub="이 Pod만 씀", tone="shared")
f.arrow(464, 149, 552, 149, tone="shared")
f.y = 226
f.done("AI-19_상자_속_상자")

f = Fig("GPU가 한 장이면 서로를 기다리다 멈춰요", "이전 Pod는 새 Pod가 준비되기를, 새 Pod는 이전 Pod가 GPU를 비우기를 기다려 배포가 끝나지 않는 그림")
f.box(24, 84, 200, 62, "이전 Pod", sub="GPU를 쥐고 있음", tone="shared")
f.box(496, 84, 200, 62, "새 Pod", sub="Pending", tone="bad")
f.arrow(224, 102, 496, 102, "네가 준비되면 비킬게", tone="shared")
f.arrow(496, 130, 224, 130, tone="bad"); f.text(360, 150, "네가 비켜야 올라가", 14, "bad", True, anchor="middle")
f.y = 164
f.done("AI-19_끝나지_않는_배포")

f = Fig("첫 요청까지 다섯 가지를 기다려요", "노드 빌리기, 이미지 받기, 모델 파일 받기, 메모리에 올리기, 엔진 준비를 차례로 지나는 콜드 스타트")
f.steps([("GPU 노드를 빌려요", "분 단위, 노드가 없을 때만", "shared"), ("컨테이너 이미지를 받아요", "수 GB", "main"), ("모델 파일을 받아요", "4GB부터 수백 GB", "main"), ("가중치를 메모리에 올려요", "", "plan"), ("엔진을 준비해요", "우리 기록에서 103초", "plan")], h=40, gap=12, name_w=280)
f.done("AI-19_콜드_스타트")

f = Fig("다시 켜야만 낫는 상태일 때만 죽여요", "startup은 다 켜졌는지, readiness는 새 요청을 받아도 되는지, liveness는 다시 켜야 낫는지 묻고 아니오면 하는 일이 다른 표")
f.rows([["startup", "다 켜졌나", "더 기다림"], ["readiness", "새 요청을 받아도 되나", "명단에서 뺌"], ["liveness", "살아 있나", "죽이고 다시 켬"]], [150, 272, 250],
       head=["프로브", "묻는 것", "'아니오'면"], tones={0: "main", 1: "plan", 2: "bad"}, h=40, gap=8)
f.done("AI-19_프로브")

f = Fig("바쁜 서버를 죽이면 남은 서버도 쓰러져요", "요청이 몰려 답이 5초로 늦어지자 3초 헬스 체크가 서버를 죽이고 남은 서버로 요청이 몰리는 되풀이")
f.flow([("요청이 몰림", "답이 5초로", "shared"), ("3초 검사 실패", "고장으로 봄", "bad"), ("서버를 죽임", "켜는 데 2분", "bad"), ("남은 서버", "더 몰림", "bad")], h=60)
f.done("AI-19_연쇄_장애")

f = Fig("명단에서 빠지는 동안은 새 요청도 받아요", "종료 신호 뒤 잠깐은 새 요청도 받고, 그다음 처리 중인 답을 끝내고, 유예 시간 안에 꺼지는 시간표")
at = f.lanes([("새 요청", [(0, 14, "받음", "good"), (14, 100, "다른 Pod로", "rest")]), ("쓰던 답", [(0, 66, "끝까지 보냄", "good")]), ("유예 시간", [(0, 100, "이 안에 스스로 꺼져야 함", "shared")])], 0, 100, ticks=((0, "종료 신호"), (66, "스스로 종료"), (100, "강제 종료")), label_w=90)
f.done("AI-19_종료_순서")

f = Fig("서버를 늘려도 연결을 재사용하면 첫 서버로만 가요", "Agent가 연결 하나를 계속 쓰면 새 서버가 놀고, 연결을 새로 맺으면 두 서버로 나뉘는 비교")
for x0, title, tone, second in ((24, "연결 하나를 계속 씀", "bad", False), (372, "연결을 새로 맺음", "good", True)):
    f.text(x0, 76, title, 15, tone, True)
    f.box(x0, 116, 110, 52, "Agent", tone="main")
    f.box(x0 + 190, 88, 134, 46, "서버 가", sub="모든 요청" if not second else "절반", tone="shared" if not second else "good"); f.box(x0 + 190, 150, 134, 46, "서버 나", sub="놀고 있음" if not second else "절반", tone="rest" if not second else "good")
    f.arrow(x0 + 110, 142, x0 + 190, 111, tone=tone)
    if second: f.arrow(x0 + 110, 142, x0 + 190, 173, tone=tone)
f.y = 208
f.done("AI-19_연결_재사용")

f = Fig("136초를 기다리면 680건이 줄을 서요", "초당 3건에서 9건으로 뛸 때 서버가 켜지는 데 5초면 25건, 136초면 680건, 420초면 2100건이 줄을 서는 막대")
f.bars([("5초, API 서버", 25, "good", "25건"), ("136초, 모델", 680, "shared", "680건"), ("420초, 노드까지", 2100, "bad", "2,100건")], 2100, label_w=150, value_w=90)
f.done("AI-19_몰림")

f = Fig("Pod를 늘린 뒤에도 기다릴 일이 남아요", "기다리는 요청이 늘면 HPA가 Pod를 늘리고 GPU가 없으면 노드를 빌린 뒤 모델을 적재해야 첫 요청을 받는 순서")
f.flow([("대기 요청", "늘어남", "shared"), ("HPA", "Pod를 늘림", "main"), ("노드 증설", "GPU를 빌림", "plan"), ("모델 적재", "몇 분", "bad"), ("첫 요청", "이제 받음", "good")], h=58)
f.done("AI-19_증설_순서")
