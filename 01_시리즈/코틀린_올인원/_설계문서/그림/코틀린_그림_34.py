"""34 코루틴 실전 파트의 그림이에요. 값은 _examples/concurrency의 conc.practice 테스트가 확인한 것이에요."""
from kotlin_figure import Part

part = Part("34_코루틴_실전")

part.rows(
    "34-01_three-questions",
    "어느 플랫폼이든 세 가지만 다시 정해요",
    [
        ("누가 끝내나요?", "화면, 요청, 앱이 사라질 때 취소할 스코프", "main"),
        ("어디서 도나요?", "화면을 고치는 스레드와 일하는 스레드", "shared"),
        ("밖에서 어떻게 부르나요?", "콜백, 퓨처, 프로미스로 바꾸는 다리", "plan"),
    ],
    note="가운데의 중단 함수와 Flow는 어디서나 같은 코드예요.",
    desc="플랫폼에 코루틴을 붙일 때 정하는 세 가지, 스코프와 디스패처와 다리를 적은 표",
    left=220,
)

part.chain(
    "34-01_owner",
    "주인이 사라지면 하던 일도 멈춰요",
    [("화면 열림", "스코프 생김", "main"), ("메뉴 부르기", "100ms 걸림", "shared"), ("화면 닫힘", "스코프 취소", "bad"), ("값 그대로", "고칠 화면 없음", "rest")],
    note="MenuBoard는 스코프를 받기만 해요. 언제 끝낼지는 플랫폼이 정해요.",
    desc="화면이 열려 스코프가 생기고 메뉴를 부르는 사이 화면이 닫혀 취소되는 흐름",
    height=70,
)

part.compare(
    "34-01_two-bridges",
    "다리는 방향이 둘이에요",
    [
        ("밖의 것을 기다려요", "main", ["퓨처, 프로미스: await", "Mono: awaitSingleOrNull", "Flux: asFlow"]),
        ("밖에 내줘요", "shared", ["퓨처: future", "프로미스: promise", "Flux: asFlux"]),
    ],
    note="기다리는 쪽은 스코프가 필요 없고, 내주는 쪽은 주인을 정해야 할 때가 많아요.",
    desc="바깥의 퓨처와 프로미스를 기다리는 함수와, 코루틴을 퓨처와 프로미스로 내주는 함수의 짝",
)

part.pairs(
    "34-02_same-meaning",
    "리액티브의 타입마다 코루틴의 짝이 있어요",
    [
        ("많아야 하나", "Mono<Int>", "suspend fun\n결과는 Int?", "main"),
        ("여러 개", "Flux<Int>", "Flow<Int>", "good"),
        ("끝만 알림", "Mono<Void>", "suspend fun\n결과 없음", "plain"),
    ],
    note="이미 있는 코드는 그대로 두고, 만나는 자리에서만 바꿔요.",
    desc="Mono는 중단 함수, Flux는 Flow, Mono Void는 결과 없는 중단 함수와 짝이라는 표",
)

part.chain(
    "34-02_demand",
    "받을 수 있는 만큼만 달라고 해요",
    [("10개 주세요", "1~10을 받음", "main"), ("10개 주세요", "11~15를 받음", "main"), ("그만 주세요", "take(15)가 참", "bad")],
    note="buffer(10)이 한 번에 달라고 할 개수예요. 안 적으면 64개씩이에요.",
    desc="수집하는 쪽이 열 개씩 요청하다가 열다섯 개를 받고 구독을 취소하는 순서",
    height=70,
)

part.branch(
    "34-03_choose",
    "막는 호출은 자리를 옮겨서 불러요",
    "막는 함수를 불러야 하나요?",
    [
        ("중단 함수가 있어요", "그것을 써요", "Ktor, R2DBC", "good"),
        ("없어요", "Dispatchers.IO", "가장 흔한 답", "main"),
        ("동시 수를 정해요", "limitedParallelism", "연결 수만큼", "shared"),
        ("아주 많이 막혀요", "가상 스레드", "JDK 21부터", "plan"),
    ],
    note="어느 쪽이든 부르는 쪽에는 중단 함수로 보이게 감싸요.",
    desc="중단 함수가 있으면 그것을, 없으면 IO, 동시 수를 정해야 하면 제한한 IO, 아주 많으면 가상 스레드를 고르는 갈림길",
)

part.timeline(
    "34-03_starve",
    "막는 일이 계산실을 차지하면 짧은 계산도 기다려요",
    [
        ("계산실 1", [(0, 200, "파일 기다림", "bad")]),
        ("계산실 2", [(0, 200, "파일 기다림", "bad"), (200, None, "1 + 1", "good")]),
    ],
    end=250, step=50,
    note="CPU는 놀고 있어요. 스레드만 붙잡혀 있어서 계산이 못 들어가요.",
    desc="스레드 두 개가 200ms 동안 막혀 있어서 1 더하기 1이 200ms 뒤에야 시작되는 시간표",
)

part.rows(
    "34-03_how-wide",
    "막히는 일 300개를 던지면 이만큼 동시에 돌아요",
    [
        ("Dispatchers.IO", "64개", "main"),
        ("IO를 100으로 제한", "100개. IO의 64와 따로 세요", "shared"),
        ("가상 스레드", "300개 모두", "good"),
        ("가상 스레드 + 자물쇠", "8개. JDK 21에서는 코어 수만큼", "bad"),
    ],
    note="Apple M1(코어 8개), JDK 21에서 잰 값이에요. 마지막 것은 JDK 24부터 풀렸어요.",
    desc="IO 디스패처, 100으로 제한한 IO, 가상 스레드, synchronized 안의 가상 스레드에서 동시에 도는 개수",
    left=220,
)

part.pairs(
    "34-04_five",
    "다섯 가지 모두 부모와의 끈이나 실패를 놓친 모양이에요",
    [
        ("주인 없이 띄우기", "GlobalScope.launch { }", "아무도\n못 멈춰요", "bad"),
        ("끈 끊기", "launch(Job()) { }", "안 기다리고\n지나가요", "bad"),
        ("바로 기다리기", "async { }.await()", "하나씩\n해요", "bad"),
        ("안에서 막기", "runBlocking { }", "영영\n멈출 수 있어요", "bad"),
        ("실패 안 보기", "async { }.join()", "성공한 줄\n알아요", "bad"),
    ],
    note="고치는 법은 대개 지우는 것이에요. 남는 것은 launch와 중단 함수예요.",
    desc="GlobalScope, 인자로 넘긴 Job, 바로 await하는 async, 중첩 runBlocking, 결과를 안 보는 async의 증상",
)

part.timeline(
    "34-04_loose",
    "Job()을 넘기면 부모가 기다려 주지 않아요",
    [
        ("그냥 launch", [(0, 50, "저장", "good"), (50, None, "화면 닫기", "main")]),
        ("launch(Job())", [(0, 50, "저장", "bad")]),
        ("그 부모", [(0, None, "화면 닫기", "main")]),
    ],
    end=80, step=10,
    note="아래의 저장은 실패해도, 화면이 닫혀도 아무도 몰라요.",
    desc="보통의 launch는 부모가 50ms를 기다린 뒤 닫고, Job을 넘긴 launch는 부모가 0ms에 먼저 닫는 시간표",
)

part.chain(
    "34-04_deadlock",
    "하나뿐인 스레드가 자기가 할 일을 기다려요",
    [("스레드", "runBlocking에서 막힘", "bad"), ("설정 읽기", "스레드가 비길 기다림", "bad"), ("끝나지 않음", "서로 기다려요", "rest")],
    note="스레드가 여럿이어도, 모두가 이렇게 막히면 같은 일이 생겨요.",
    desc="스레드 하나가 runBlocking에서 막힌 채로 그 스레드에서 돌아야 할 일을 기다리는 교착 상태",
    height=70,
)

part.chain(
    "34-04_silent",
    "실패가 전해질 길이 세 번 모두 끊겨요",
    [("부모", "supervisorScope", "rest"), ("async", "await에 맡겨요", "rest"), ("join", "끝났나만 봐요", "rest"), ("저장했어요", "실패했는데도", "bad")],
    note="join을 await로 바꾸면 거기서 예외가 나와요.",
    desc="supervisorScope와 async와 join을 지나며 실패가 아무에게도 전해지지 않는 흐름",
    height=70,
)

part.chain(
    "34-99_layers",
    "옛 세계는 가장자리에서만 만나요",
    [("옛 재고, 가격", "막는 함수, Mono", "rest"), ("ShopFront", "중단 함수, Flow", "good"), ("자바, 화면", "퓨처, 스코프", "shared")],
    note="가운데는 플랫폼도 옛 라이브러리도 몰라요. 그래서 시험하기 쉬워요.",
    desc="왼쪽의 옛 라이브러리와 오른쪽의 자바 코드 사이에 중단 함수로 된 ShopFront가 있는 그림",
    labels=("감싸기", "내주기"),
    height=70,
)

part.rows(
    "34-99_where-to-look",
    "증상에서 노트를 찾아가요",
    [
        ("Main이 없다는 오류", "34-01. 화면이 있는 플랫폼의 모듈이 필요해요", "main"),
        ("Mono가 섞여 있어요", "34-02. 만나는 자리에서 바꿔요", "shared"),
        ("모두 함께 느려졌어요", "34-03. 막는 호출이 계산실에 있어요", "plan"),
        ("안 멈추거나 조용해요", "34-04. 끈이나 실패를 놓쳤어요", "bad"),
    ],
    note="넷 다 중단 함수 바깥, 곧 다른 세계와 만나는 자리에서 생겨요.",
    desc="네 가지 증상과 그것을 다룬 노트를 이은 표",
    left=210,
)
