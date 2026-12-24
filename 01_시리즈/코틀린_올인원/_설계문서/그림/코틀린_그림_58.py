"""58 서버 트랙의 그림이에요. 시리즈 폴더에서 python3 _설계문서/그림/코틀린_그림_58.py"""
from kotlin_figure import Part

part = Part("58_트랙_서버")

part.rows(
    "58-01_models",
    "주문 하나를 누가 맡을까요?",
    [
        ("요청마다 스레드", "한 명이 끝까지 맡아요. 기다릴 때도 옆에 서 있어요", "shared"),
        ("이벤트 루프", "한 명이 여러 주문을 돌봐요. 멈춰 서면 안 돼요", "plan"),
        ("요청마다 코루틴", "코드는 첫째처럼, 일하는 방식은 둘째처럼", "good"),
    ],
    note="다른 것은 기다리는 동안 스레드를 쥐고 있느냐예요.",
    desc="요청을 처리하는 세 가지 모델",
    left=170,
)

part.chain(
    "58-01_path",
    "주문 하나가 지나는 길",
    [
        ("받기", "연결을 받고\n글자를 읽어요", "plan"),
        ("맡기기", "어느 스레드가\n할지 정해요", "now"),
        ("우리 코드", "묻고, 계산하고,\n기다려요", "main"),
        ("답하기", "상태 코드와\n본문을 보내요", "good"),
    ],
    note="서버가 달라도 이 네 걸음은 같아요. 둘째 걸음이 모델이에요.",
    desc="요청이 들어와 답이 나가기까지의 네 걸음",
    height=84,
)

part.rows(
    "58-01_measure",
    "50ms 기다리는 주문 백 개",
    [
        ("586ms", "스레드 10개, 쥐고 기다림", "shared"),
        ("5819ms", "스레드 1개, 쥐고 기다림", "bad"),
        ("71ms", "스레드 1개, 놓고 기다림", "good"),
        ("5811ms", "스레드 1개, 코루틴 안에서 쥐고 기다림", "bad"),
    ],
    note="코루틴을 써서가 아니라 놓고 기다려서 빨라요.",
    desc="네 가지 방법으로 주문 백 개를 받은 시간",
    left=130,
)

part.branch(
    "58-01_choose",
    "우리 서버에는 무엇이 맞을까요?",
    "기다리는 코드가 스레드를 쥐나요?",
    [
        ("안 쥐어요 (suspend)", "코루틴", "Ktor, WebFlux", "good"),
        ("쥐고, 손님이 많아요", "가상 스레드", "JDK 21 이상", "main"),
        ("쥐고, 손님이 적어요", "스레드 풀", "지금 그대로", "rest"),
    ],
    note="데이터베이스 라이브러리가 답을 정해 줄 때가 많아요.",
    desc="기다리는 방식과 손님 수로 모델을 고르는 갈림길",
)

part.compare(
    "58-02_two",
    "둘 다 기다림을 싸게 해요",
    [
        ("가상 스레드", "main", ["JDK가 해 줘요", "막히는 코드를 그대로 써요", "하나씩 순서대로 할 때"]),
        ("코루틴", "good", ["컴파일러와 라이브러리가 해 줘요", "suspend 함수를 써요", "겹치고, 묶고, 취소할 때"]),
    ],
    note="하나만 골라야 하는 것은 아니에요. 함께 쓸 수 있어요.",
    desc="가상 스레드와 코루틴이 하는 일과 어울리는 자리",
)

part.compare(
    "58-02_pinning",
    "synchronized 안에서 50ms씩, 백 개",
    [
        ("JDK 21", "bad", ["아래의 진짜 스레드까지 붙잡혀요", "코어 여덟 개씩 차례로", "736ms"]),
        ("JDK 25", "good", ["진짜 스레드를 놓아줘요", "백 개가 함께 기다려요", "60ms"]),
    ],
    note="같은 class 파일이에요. JDK만 바꿨어요.",
    desc="synchronized 안에서 기다리는 가상 스레드 백 개를 JDK 21과 25에서 돌린 결과",
)

part.chain(
    "58-02_life",
    "서버 프로세스의 하루",
    [
        ("켜기", "클래스를 읽고\n포트를 열어요", "plan"),
        ("데우기", "자주 쓰는 코드를\n번역해요", "shared"),
        ("손님 받기", "몇 주씩\n떠 있어요", "main"),
        ("닫기", "하던 주문을\n끝내고 나가요", "good"),
    ],
    note="명령줄 도구와 다른 점은 셋째와 넷째 걸음이에요.",
    desc="서버가 켜져서 닫힐 때까지의 네 단계",
    height=84,
)

part.rows(
    "58-02_box",
    "JVM은 상자의 크기를 보고 준비해요",
    [
        ("코어 수", "Dispatchers.Default의 스레드 수가 돼요", "main"),
        ("메모리", "따로 안 적으면 힙은 그 1/4까지예요", "shared"),
        ("끝내라는 신호", "받으면 닫는 일을 시작해요", "good"),
    ],
    note="상자를 바꾸면 코드를 안 고쳐도 앱이 달라져요.",
    desc="JVM이 환경에서 읽어 오는 세 가지",
    left=150,
)

part.chain(
    "58-03_parts",
    "Ktor 서버의 네 조각",
    [
        ("엔진", "포트를 열고\n글자를 주고받아요", "plan"),
        ("플러그인", "모든 요청에\n함께 하는 일", "shared"),
        ("라우팅", "주소를 보고\n갈 곳을 찾아요", "now"),
        ("우리 코드", "요청마다\n코루틴 하나", "good"),
    ],
    note="앞의 세 조각은 고르고 끼워요. 안 고른 것은 들어 있지 않아요.",
    desc="요청이 엔진, 플러그인, 라우팅을 지나 우리 코드에 닿는 차례",
    height=84,
)

part.compare(
    "58-03_sides",
    "같은 이름, 두 개의 도구",
    [
        ("Ktor 서버", "main", ["요청을 받아서 답해요", "Netty, Jetty, Tomcat, CIO", "routing { get(…) { … } }"]),
        ("Ktor 클라이언트", "good", ["다른 서버에 물어요", "OkHttp, Darwin, Java, CIO", "client.get(…)"]),
    ],
    note="하나만 써도 돼요. 앱에서 클라이언트만 쓰는 일이 많아요.",
    desc="Ktor 서버와 클라이언트의 하는 일, 엔진, 부르는 모양",
)

part.rows(
    "58-03_engines",
    "서버 엔진 고르기",
    [
        ("Netty", "JVM. HTTP/2까지. 잘 모르겠으면 이것부터", "good"),
        ("Jetty · Tomcat", "JVM. 회사가 이미 그 서버를 다룰 때", "shared"),
        ("CIO", "코틀린으로 만들었어요. JVM, Native, JS, Wasm", "main"),
    ],
    note="엔진을 바꿔도 라우팅과 우리 코드는 그대로예요.",
    desc="Ktor 서버 엔진 넷과 어울리는 자리",
    left=150,
)

part.branch(
    "58-03_choose",
    "새 서버를 무엇으로 만들까요?",
    "팀이 이미 스프링을 쓰나요?",
    [
        ("네", "스프링", "사람과 자료가 많아요", "main"),
        ("아니요, 작은 API", "Ktor", "고른 것만 들어가요", "good"),
        ("아니요, 앱과 코드를 나눠요", "Ktor", "멀티플랫폼", "shared"),
    ],
    note="성능보다 팀이 아는 것과 필요한 부품이 먼저예요.",
    desc="팀의 경험과 필요로 서버 프레임워크를 고르는 갈림길",
)

part.rows(
    "58-04_tree",
    "주소는 나무를 타고 내려가요",
    [
        ("/orders", "GET은 목록, POST는 새 주문", "main"),
        ("/orders/count", "글자 그대로 맞는 가지가 먼저예요", "good"),
        ("/orders/{id}", "나머지는 id에 담겨요", "shared"),
        ("맞는 가지 없음", "404. 주소는 맞고 방법이 다르면 405", "bad"),
    ],
    note="적은 차례가 아니라 얼마나 정확히 맞느냐로 골라요.",
    desc="주문 라우팅의 가지와 고르는 규칙",
    left=170,
)

part.chain(
    "58-04_plugin",
    "플러그인은 앞뒤에 끼어들어요",
    [
        ("onCall", "시각을 적어 둬요", "shared"),
        ("우리 코드", "주문을 찾아요", "main"),
        ("onCallRespond", "걸린 시간을\n머리말에 붙여요", "good"),
    ],
    note="앞에서 이미 답했다면 우리 코드는 불리지 않아요.",
    desc="Timing 플러그인이 요청의 앞과 답의 앞에 끼어드는 자리",
    height=74,
)

part.rows(
    "58-04_errors",
    "예외를 어떤 답으로 바꿀까요?",
    [
        ("NotFoundException", "404 + 우리가 적은 까닭", "shared"),
        ("BadRequestException", "400 + 무엇이 틀렸는지", "shared"),
        ("나머지", "500 + 정해진 글. 까닭은 로그에만", "bad"),
    ],
    note="StatusPages가 없으면 셋째 줄의 까닭이 손님에게 그대로 보여요.",
    desc="StatusPages로 예외의 종류마다 정한 답",
    left=200,
)

part.compare(
    "58-04_scope",
    "배지 확인은 주방에만 걸어요",
    [
        ("앱 전체에 끼우면", "bad", ["홀 손님도 배지를 내야 해요", "상태 확인도 막혀요", "`install(StaffOnly) {…}"]),
        ("주방 가지에 끼우면", "good", ["홀은 그대로 열려 있어요", "주방 아래의 주소가 다 걸려요", "`route(\"/kitchen\") { install(…) }"]),
    ],
    note="새 주방 주소를 더해도 배지 확인을 빼먹을 수 없어요.",
    desc="배지 확인 플러그인을 앱 전체에 끼운 것과 주방 가지에만 끼운 것",
)

part.chain(
    "58-05_two",
    "글자와 객체 사이의 두 번의 번역",
    [
        ("JSON 글자", "Content-Type을\n보고 읽어요", "plan"),
        ("NewOrder", "call.receive()", "main"),
        ("Order", "call.respond(…)", "main"),
        ("JSON 글자", "Accept를\n보고 써요", "good"),
    ],
    note="우리 코드는 가운데의 두 객체만 다뤄요.",
    desc="요청 본문이 객체가 되고 답 객체가 다시 글자가 되는 차례",
    height=74,
)

part.rows(
    "58-05_codes",
    "번역이 안 될 때의 답",
    [
        ("400", "JSON이 깨졌거나, 빠졌거나, 모르는 이름이거나, 규칙에 안 맞아요", "shared"),
        ("415", "JSON이라고 안 적혀 있어요 (Content-Type)", "plan"),
        ("406", "손님이 원하는 모양을 못 만들어요 (Accept)", "plan"),
        ("500", "답을 글자로 못 바꿔요. 이것은 우리 잘못이에요", "bad"),
    ],
    note="앞의 셋은 손님이 고칠 수 있는 일이에요.",
    desc="콘텐츠 협상이 실패했을 때의 상태 코드 넷",
    left=90,
)

part.compare(
    "58-05_type",
    "respond에 어떤 타입을 말했나요?",
    [
        ("respond(Ready(3))", "bad", ["Ready라고 알아들어요", '`{"shelf":3}', "받는 쪽은 갈래를 몰라요"]),
        ("respond<Pickup>(Ready(3))", "good", ["Pickup의 한 갈래예요", '`{"type":"ready","shelf":3}', "받는 쪽이 갈래를 골라요"]),
    ],
    note="값은 같아요. 컴파일할 때 말한 타입이 글자를 정해요.",
    desc="같은 값을 좁은 타입과 넓은 타입으로 답했을 때의 JSON",
)

part.chain(
    "58-06_parts",
    "물음 하나가 나가는 길",
    [
        ("우리 코드", "client.get(…)", "main"),
        ("플러그인", "다시 묻기,\n시간 제한", "shared"),
        ("엔진", "플랫폼의\nHTTP 도구", "plan"),
        ("상대 서버", "답하거나,\n늦거나, 없어요", "now"),
    ],
    note="서버와 거울처럼 닮았어요. 여기서도 엔진만 갈아 끼워요.",
    desc="클라이언트의 요청이 플러그인과 엔진을 지나 상대 서버로 가는 차례",
    height=84,
)

part.rows(
    "58-06_answers",
    "상대가 보낸 답을 우리 말로",
    [
        ("200", "Bean으로 바꿔서 돌려줘요", "good"),
        ("404", "예외를 잡아 null로 바꿔요", "shared"),
        ("500번대", "두 번 더 물어보고, 그래도 안 되면 예외", "now"),
        ("2초 동안 답 없음", "HttpRequestTimeoutException", "bad"),
    ],
    note="expectSuccess를 켜지 않으면 404도 500도 조용히 돌아와요.",
    desc="BeanShop이 상대의 답 네 가지를 다루는 방법",
    left=170,
)

part.timeline(
    "58-06_order",
    "시간 제한 200ms, 답이 없는 서버",
    [
        ("Retry 먼저", [(0, 200, "첫 번째", "shared"), (210, 410, "두 번째", "shared"), (420, 662, "세 번째", "shared")]),
        ("Timeout 먼저", [(0, 214, "통틀어 200ms", "bad")]),
    ],
    end=700,
    note="먼저 끼운 것이 바깥이에요. 바깥의 시간 제한은 다시 묻기까지 감싸요.",
    desc="HttpRequestRetry와 HttpTimeout을 끼운 차례에 따라 걸린 시간",
    unit="ms",
    step=100,
)

part.compare(
    "58-07_where",
    "테스트의 요청은 네트워크로 안 나가요",
    [
        ("실제 서버", "rest", ["포트를 열어요", "엔진이 글자를 주고받아요", "플러그인, 라우팅, 우리 코드"]),
        ("testApplication", "good", ["포트가 없어요", "시험용 엔진이 바로 건네요", "플러그인, 라우팅, 우리 코드"]),
    ],
    note="셋째 줄이 같아요. 그래서 진짜처럼 시험돼요.",
    desc="실제 서버와 testApplication에서 달라지는 부분과 같은 부분",
)

part.chain(
    "58-07_edges",
    "가짜는 양 끝에만 세워요",
    [
        ("시험 클라이언트", "주문을 보내요", "plan"),
        ("진짜 우리 서버", "cafe()를 그대로", "main"),
        ("가짜 바깥", "MemoryOrders,\nMockEngine", "shared"),
    ],
    note="가운데를 가짜로 바꾸면 시험할 것이 남지 않아요.",
    desc="서버 테스트에서 진짜로 두는 것과 가짜로 바꾸는 것",
    height=74,
)

part.rows(
    "58-07_layers",
    "무엇을 어디서 시험할까요?",
    [
        ("규칙", "NewOrder(cups = 99)를 바로 불러요. 서버가 없어도 돼요", "good"),
        ("주소와 번역", "testApplication. 상태 코드와 JSON을 봐요", "main"),
        ("상대 서버", "MockEngine. 느림과 오류를 마음대로 만들어요", "shared"),
        ("엔진과 종료", "진짜 포트를 열어요. 몇 개만", "now"),
    ],
    note="위로 갈수록 빠르고 많이, 아래로 갈수록 느리고 적게.",
    desc="서버 테스트의 네 층과 쓰는 도구",
    left=150,
)

part.rows(
    "58-08_ways",
    "서버를 어떤 꾸러미로 보낼까요?",
    [
        ("파일 하나", "buildFatJar. 34MB, java -jar로 켜요", "main"),
        ("폴더 하나", "installDist. 라이브러리 76개와 켜는 스크립트", "shared"),
        ("상자 이미지", "buildImage. JDK까지 담아서 어디서나 같아요", "good"),
    ],
    note="안에 든 우리 코드는 같아요. 받는 쪽이 원하는 모양을 골라요.",
    desc="Ktor 서버를 묶는 세 가지 방법",
    left=150,
)

part.chain(
    "58-08_config",
    "설정은 뒤에 온 것이 이겨요",
    [
        ("기본값", '파일의\n"$PORT:8080"', "rest"),
        ("환경 변수", "PORT=8091", "shared"),
        ("명령줄", "-port=8093", "good"),
    ],
    note="코드와 파일은 그대로 두고 켜는 자리에서 바꿔요.",
    desc="기본값, 환경 변수, 명령줄의 우선순위",
    height=74,
)

part.rows(
    "58-08_stop",
    "2초 걸리는 주문이 있을 때 끄면",
    [
        ("CIO, 기다림 3초", "라테를 받았어요 (2.1초)", "good"),
        ("CIO, 기다림 1초", "1.4초에 끊겼어요", "bad"),
        ("Netty, 기다림 3초", "0.4초에 바로 끊겼어요", "bad"),
        ("Netty + Drain", "라테를 받았어요 (2.1초)", "good"),
    ],
    note="Ktor 3.6.3, 맥에서 쟀어요. 끄라는 신호는 0.4초에 보냈어요.",
    desc="엔진과 설정에 따라 종료할 때 처리 중이던 주문이 어떻게 됐는지",
    left=170,
)

part.chain(
    "58-08_drain",
    "하던 주문을 끝내고 닫기",
    [
        ("끄라는 신호", "SIGTERM", "now"),
        ("세면서 기다리기", "하던 주문이\n0이 될 때까지", "shared"),
        ("엔진 멈추기", "연결을 닫아요", "plan"),
        ("정리하기", "커넥션 풀,\n로그 비우기", "rest"),
    ],
    note="기다리는 시간에는 끝이 있어야 해요. 넘으면 그냥 닫아요.",
    desc="Drain 플러그인이 있을 때 서버가 닫히는 차례",
    height=84,
)

part.timeline(
    "58-08_timeline",
    "신호를 받고도 라테를 건넸어요",
    [
        ("느린 주문", [(0, 2080, "만드는 중", "main")]),
        ("Drain", [(400, 2080, "0이 될 때까지 기다림", "shared")]),
        ("엔진", [(2080, 3200, "멈추고 정리", "rest")]),
    ],
    end=3500,
    note="Netty에 Drain을 끼웠어요. 신호는 400ms에 왔어요.",
    desc="Drain 플러그인이 있을 때 신호를 받은 뒤 프로세스가 끝날 때까지",
    unit="ms",
    step=500,
)

part.rows(
    "58-09_phases",
    "요청 파이프라인의 여섯 단계",
    [
        ("Setup", "준비. 요청에 이름표를 붙여요", "plan"),
        ("Monitoring", "재기. 로그와 메트릭", "shared"),
        ("Plugins", "onCall이 여기서 돌아요", "main"),
        ("Validators", "들여보내도 되는지. 바깥 가지부터", "main"),
        ("Call", "라우팅과 우리 코드", "good"),
        ("Fallback", "아무도 답하지 않았을 때", "rest"),
    ],
    note="단계는 이름이 있는 자리예요. 끼어든 함수는 자리의 차례대로 돌아요.",
    desc="ApplicationCallPipeline의 여섯 단계와 하는 일",
    left=150,
)

part.chain(
    "58-09_onion",
    "proceed는 나머지를 다 부르고 돌아와요",
    [
        ("Monitoring", "들어감", "shared"),
        ("Plugins, Call, …", "proceed() 안에서\n모두 돌아요", "main"),
        ("Monitoring", "나옴", "shared"),
    ],
    note="앞뒤를 감싸고 싶은 함수만 proceed를 불러요.",
    desc="Monitoring이 proceed로 나머지 단계를 감싸는 모양",
    height=74,
)

part.rows(
    "58-09_hooks",
    "플러그인의 말과 파이프라인의 자리",
    [
        ("CallFailed", "Setup보다 앞의 새 단계에서 전부를 감싸요", "bad"),
        ("onCall", "요청 파이프라인의 Plugins", "main"),
        ("onCallReceive", "받기 파이프라인의 Transform", "shared"),
        ("onCallRespond", "보내기 파이프라인의 Transform", "good"),
    ],
    note="StatusPages가 어디서 난 예외든 잡는 까닭이 첫 줄이에요.",
    desc="플러그인 API의 함수가 끼어드는 파이프라인의 단계",
    left=170,
)
