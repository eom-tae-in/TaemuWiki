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

part.rows(
    "58-10_missing",
    "하나를 빼고 켜 봤어요",
    [
        ("kotlin-spring", "안 켜져요. 클래스가 final이라 상속하지 못해요", "bad"),
        ("kotlin-jpa", "켜져요. 표에서 처음 읽을 때 터져요", "shared"),
        ("jackson 코틀린", "켜져요. 기본값이 있는 칸도 꼭 보내야 해요", "plan"),
    ],
    note="아래로 갈수록 늦게 알아채요.",
    desc="스프링 부트 프로젝트에서 플러그인이나 모듈을 하나씩 뺐을 때 생기는 일",
    left=170,
)

part.chain(
    "58-10_proxy",
    "스프링은 대리인을 세워요",
    [
        ("OrderController", "place(…)를 불러요", "main"),
        ("대리인", "트랜잭션을 열고\n끝나면 닫아요", "shared"),
        ("OrderService", "우리가 적은\n주문 규칙", "good"),
    ],
    note="대리인은 OrderService를 상속한 클래스예요. 그래서 열려 있어야 해요.",
    desc="컨트롤러의 호출이 프록시를 거쳐 진짜 서비스에 닿는 길",
)

part.compare(
    "58-10_final",
    "final 함수는 대리인을 비켜 가요",
    [
        ("open()", "good", ["대리인이 재정의했어요", "진짜 객체에게 넘겨요", "동네 카페 열었어요"]),
        ("final close()", "bad", ["재정의하지 못했어요", "대리인의 빈 몸에서 돌아요", "NullPointerException"]),
    ],
    note="생성자를 부르지 않고 만든 대리인이라 cafe가 비어 있어요.",
    desc="프록시에서 열린 함수와 final 함수를 부를 때의 차이",
)

part.chain(
    "58-10_version",
    "플러그인 줄에 적은 버전이 이겨요",
    [
        ("부트의 버전표", "코틀린 2.4.21", "rest"),
        ("플러그인 줄", "코틀린 2.5.0", "main"),
        ("들어온 것", "kotlin-stdlib 2.5.0", "good"),
    ],
    note="스프링 부트 4.2.1에서 dependencyInsight로 확인했어요.",
    desc="스프링 부트의 버전표와 코틀린 플러그인의 버전 가운데 실제로 쓰이는 버전",
    height=74,
)

part.rows(
    "58-11_mark",
    "물음표 하나를 스프링이 읽어요",
    [
        ("guest: String", "없으면 400으로 답해요", "main"),
        ("guest: String?", "없으면 null을 넣어 줘요", "main"),
        ("car: Car?", "그런 빈이 없어도 켜져요", "shared"),
        ("find(…): Ticket", "못 찾으면 예외예요", "good"),
        ("find(…): Ticket?", "못 찾으면 null이에요", "good"),
    ],
    note="required = false를 따로 적지 않아요.",
    desc="코틀린의 null 표시를 스프링이 해석하는 방식",
    left=190,
)

part.compare(
    "58-11_ways",
    "약속은 두 방향으로 오가요",
    [
        ("스프링이 코틀린에게", "main", ["JSpecify 표시를 붙였어요", "`getProperty(\"cafe.name\")", "String?라고 알려 줘요"]),
        ("코틀린이 스프링에게", "shared", ["타입에 물음표를 적어요", "`@RequestParam guest: String?", "실행할 때 읽어요"]),
    ],
    note="왼쪽은 컴파일할 때, 오른쪽은 켜거나 요청이 왔을 때 드러나요.",
    desc="스프링 API의 null 표시와 우리 코드의 null 표시가 쓰이는 때",
)

part.chain(
    "58-11_leak",
    "표의 null이 String에 들어와요",
    [
        ("데이터베이스", "menu 칸이 null", "bad"),
        ("Hibernate", "생성자를 건너뛰고\n칸에 바로 넣어요", "shared"),
        ("menu: String", "null이 들어 있어요", "bad"),
        ("menu.length", "여기서야\n터져요", "bad"),
    ],
    note="컴파일러의 약속은 생성자를 지날 때만 지켜져요.",
    desc="데이터베이스의 null이 코틀린의 non-null 프로퍼티에 들어오는 길",
)

part.timeline(
    "58-12_together",
    "200ms 걸리는 물음 두 개",
    [
        ("차례로", [(0, 220, "값", "main"), (220, 440, "재고", "shared")]),
        ("함께", [(0, 218, "값", "main")]),
        ("", [(0, 218, "재고", "shared")]),
    ],
    end=500,
    note="스프링 MVC에서 잰 값이에요. 440ms와 218ms가 걸렸어요.",
    desc="suspend 컨트롤러에서 두 서버에 차례로 물었을 때와 함께 물었을 때",
    unit="ms",
    step=100,
)

part.chain(
    "58-12_thread",
    "기다린 뒤에는 다른 스레드예요",
    [
        ("요청 스레드", "exec-1\n주문 번호 42", "main"),
        ("delay", "스레드를 놓고\n기다려요", "rest"),
        ("다른 스레드", "DefaultExecutor\n주문 번호 null", "bad"),
    ],
    note="스레드에 붙여 둔 값은 따라오지 않아요.",
    desc="suspend 컨트롤러가 멈췄다 이어질 때 스레드와 MDC 값이 바뀌는 모습",
)

part.compare(
    "58-12_tx",
    "@Transactional은 어디에 붙일까요?",
    [
        ("suspend 함수에", "bad", ["JPA에서는 아무 일도 안 해요", "경고도 없어요", "실패해도 주문이 남아요"]),
        ("보통 함수에", "good", ["안에서 열고 안에서 닫아요", "아래처럼 감싸서 불러요", "`withContext(Dispatchers.IO)"]),
    ],
    note="JPA의 트랜잭션은 스레드에 붙어 있어요.",
    desc="JPA를 쓸 때 suspend 함수와 보통 함수에 @Transactional을 붙인 결과",
)

part.rows(
    "58-12_rush",
    "200ms 기다리는 요청 600개",
    [
        ("673ms", "톰캣 스레드 200개, 막고 기다림", "shared"),
        ("266ms", "가상 스레드, 막고 기다림", "good"),
        ("279ms", "suspend, 놓고 기다림", "good"),
    ],
    note="많이 받기만 하면 된다면 가상 스레드로 충분해요.",
    desc="같은 요청 600개를 세 방식으로 처리한 시간",
    left=120,
)

part.branch(
    "58-12_choose",
    "suspend를 쓸까요?",
    "이 요청이 바깥에 함께 물을 것이 있나요?",
    [
        ("아니요, JPA뿐", "보통 함수", "가상 스레드를 켜요", "main"),
        ("네, 두세 곳", "suspend 컨트롤러", "coroutineScope와 async", "good"),
        ("답이 끝없이 이어져요", "Flow를 돌려줘요", "WebFlux도 살펴봐요", "shared"),
    ],
    note="한 앱에 둘을 섞어도 돼요. 주소마다 정해요.",
    desc="스프링 컨트롤러를 suspend로 만들지 고르는 물음",
)

part.compare(
    "58-10_rollback",
    "예외가 났을 때 저장은 어떻게 될까요?",
    [
        ("IllegalStateException", "good", ["RuntimeException의 한 종류", "저장을 되돌려요"]),
        ("IOException", "bad", ["검사 예외예요", "저장이 남아요"]),
    ],
    note="코틀린 코드에서는 둘이 똑같아 보여요.",
    desc="트랜잭션 안에서 난 예외의 종류에 따라 저장이 취소되는지 여부",
)

part.rows(
    "58-13_places",
    "DSL이 놓이는 네 자리",
    [
        ("router { }", "주소와 할 일", "main"),
        ("BeanRegistrarDsl", "빈을 만드는 방법", "shared"),
        ("http { }", "누가 들어올 수 있는지", "plan"),
        ("mvc.get(…) { }", "테스트의 요청과 기대", "good"),
    ],
    note="원래 있던 자바 API 위에 코틀린 옷을 입힌 거예요.",
    desc="스프링이 코틀린용 DSL을 주는 네 곳",
    left=190,
)

part.compare(
    "58-13_two",
    "같은 주소를 적는 두 방법",
    [
        ("어노테이션", "main", ["`@GetMapping(\"/menu/{name}\")", "함수에 붙여요", "스프링이 찾아 읽어요"]),
        ("router", "shared", ["`GET(\"/{name}\") { … }", "코드로 불러요", "if와 for를 쓸 수 있어요"]),
    ],
    note="한 앱에 둘이 함께 있어도 돼요.",
    desc="어노테이션 컨트롤러와 라우터 DSL의 차이",
)

part.chain(
    "58-13_beans",
    "빈 등록 코드는 켤 때 한 번 돌아요",
    [
        ("MenuBeans", "@Import로 데려와요", "main"),
        ("registerBean", "MenuBoard와\n라우터를 올려요", "shared"),
        ("profile(\"winter\")", "겨울에만\n뱅쇼를 올려요", "plan"),
    ],
    note="중괄호 안의 만들기는 빈이 필요할 때 불려요.",
    desc="BeanRegistrarDsl로 빈을 등록하는 순서",
)

part.branch(
    "58-13_choose",
    "DSL로 옮길까요?",
    "주소나 빈의 목록이 코드로 정해지나요?",
    [
        ("아니요", "어노테이션", "팀이 익숙하고 문서도 많아요", "main"),
        ("네", "DSL", "조건과 반복을 그대로 써요", "good"),
        ("보안과 테스트", "DSL", "자바 API보다 읽기 쉬워요", "shared"),
    ],
    note="더 짧다는 까닭만으로 옮기지는 않아요.",
    desc="스프링에서 DSL과 어노테이션 가운데 고르는 물음",
)

part.rows(
    "58-14_gifts",
    "data class의 선물이 엔티티에서는",
    [
        ("equals · hashCode", "저장하면 값이 바뀌어 못 찾아요", "bad"),
        ("copy", "번호까지 같은 쌍둥이가 생겨요", "bad"),
        ("toString", "로그 한 줄이 표를 읽어요", "bad"),
    ],
    note="엔티티는 값이 아니라 표의 한 줄을 가리켜요.",
    desc="data class가 만들어 주는 함수들이 JPA 엔티티에서 일으키는 문제",
    left=190,
)

part.chain(
    "58-14_lost",
    "쟁반에 둔 주문을 못 찾아요",
    [
        ("쟁반에 넣기", "번호 0으로 만든\n해시 자리에 둬요", "main"),
        ("저장", "번호가\n0에서 1로", "shared"),
        ("쟁반에서 찾기", "번호 1의 해시\n자리를 봐요", "bad"),
        ("없음", "false", "bad"),
    ],
    note="물건은 그대로인데 이름표가 바뀌었어요.",
    desc="data class 엔티티를 HashSet에 넣고 저장한 뒤 찾지 못하는 과정",
)

part.chain(
    "58-14_copy",
    "사본을 저장하면 원본이 바뀌어요",
    [
        ("원본", "번호 1, 한 잔", "main"),
        ("copy(cups = 9)", "번호 1, 아홉 잔", "bad"),
        ("save", "번호가 있으니\n고치기로 봐요", "shared"),
        ("표의 줄", "번호 1\n아홉 잔", "bad"),
    ],
    note="새 주문을 만들고 싶었다면 새로 만들어요.",
    desc="copy로 만든 엔티티를 저장했을 때 원본이 덮이는 과정",
)

part.compare(
    "58-14_created",
    "만드는 길이 둘이에요",
    [
        ("우리가 Seat(\"창가\")", "good", ["생성자를 불러요", "초기화 식이 돌아요", "label은 창가 자리"]),
        ("Hibernate가 읽을 때", "bad", ["빈 생성자를 불러요", "표에 있는 칸만 채워요", "label은 null"]),
    ],
    note="init에 적은 확인도 오른쪽 길에서는 돌지 않아요.",
    desc="엔티티를 우리가 만들 때와 Hibernate가 읽어 만들 때의 차이",
)

part.branch(
    "58-14_choose",
    "이 클래스는 무엇인가요?",
    "표의 한 줄을 가리키고 바뀌나요?",
    [
        ("네", "보통 class", "@Entity, 번호로 같음", "main"),
        ("표에서 읽은 값만", "data class", "조회 결과를 담아요", "good"),
        ("밖에 보내는 값", "data class", "요청과 응답", "good"),
    ],
    note="엔티티와 응답을 나누면 둘 다 편해져요.",
    desc="보통 클래스 엔티티와 data class 가운데 고르는 물음",
)

part.rows(
    "58-15_slices",
    "무엇을 켜느냐가 빠르기를 정해요",
    [
        ("그냥 객체", "스프링을 안 켜요", "good"),
        ("@WebMvcTest", "주소, JSON, 검증. 빈 131개, 1.2초", "main"),
        ("@DataJpaTest", "저장소와 표. 빈 80개, 1.5초", "main"),
        ("@SpringBootTest", "모두. 빈 269개, 2초", "shared"),
    ],
    note="작은 예제 앱에서 하나씩 따로 켠 시간이에요. 앱이 크면 벌어져요.",
    desc="스프링 테스트의 네 층과 켜지는 범위",
    left=170,
)

part.chain(
    "58-15_cache",
    "설정이 같으면 다시 켜지 않아요",
    [
        ("첫 테스트", "@DataJpaTest\n켜요", "shared"),
        ("둘째 테스트", "@DataJpaTest\n그대로 써요", "good"),
        ("셋째 테스트", "@MockkBean이 달라요\n새로 켜요", "shared"),
    ],
    note="가짜 빈, 프로필, 설정값이 하나라도 다르면 다른 것으로 봐요.",
    desc="스프링 테스트 컨텍스트가 재사용되거나 새로 켜지는 조건",
)

part.branch(
    "58-15_choose",
    "어떤 테스트를 쓸까요?",
    "무엇이 틀릴까 걱정되나요?",
    [
        ("계산과 규칙", "그냥 객체", "가장 많이 둬요", "good"),
        ("주소와 JSON, 조회문", "슬라이스", "그 층만 켜요", "main"),
        ("이어 붙인 모양", "@SpringBootTest", "큰길 몇 개만", "shared"),
    ],
    note="좁은 것으로 볼 수 있으면 좁은 것을 골라요.",
    desc="걱정되는 부분에 따라 스프링 테스트의 범위를 고르는 물음",
)

part.chain(
    "58-16_flow",
    "표를 객체로 적으면 조회도 코드가 돼요",
    [
        ("Orders", "표의 칸마다\n타입이 있어요", "main"),
        ("조회식", "cups가\n2 이상", "shared"),
        ("SQL", "CUPS >= 2", "plan"),
        ("OrderLine", "타입이 맞는\n값으로 돌아와요", "good"),
    ],
    note="칸 이름을 틀리면 실행하기 전에 컴파일러가 알려 줘요.",
    desc="Exposed에서 표 객체가 조회식과 SQL을 거쳐 코틀린 값이 되는 길",
)

part.compare(
    "58-16_two",
    "Exposed에는 문이 둘이에요",
    [
        ("DSL", "main", ["SQL을 닮은 코드", "한 줄이 ResultRow예요", "무엇이 나갈지 보여요"]),
        ("DAO", "shared", ["객체를 고치면 저장돼요", "한 줄이 Entity예요", "연관을 따라가요"]),
    ],
    note="같은 표 객체를 함께 써요. 먼저 DSL부터 익혀요.",
    desc="Exposed의 DSL과 DAO의 차이",
)

part.chain(
    "58-16_retry",
    "실패하면 블록이 세 번 돌아요",
    [
        ("첫 번째", "편지를 보내고\nSQL이 실패", "shared"),
        ("두 번째", "편지를 또 보내고\n또 실패", "shared"),
        ("세 번째", "편지를 또 보내고\n포기", "bad"),
        ("예외", "편지는 세 통", "bad"),
    ],
    note="블록 안에는 데이터베이스 일만 둬요.",
    desc="Exposed의 transaction이 SQL 예외가 났을 때 다시 시도하는 모습",
)

part.compare(
    "58-16_ask",
    "손님 이름을 언제 물을까요?",
    [
        ("하나씩", "bad", ["주문을 읽는 조회 1번", "손님마다 조회 1번", "손님 둘이면 3번"]),
        ("with로 함께", "good", ["주문을 읽는 조회 1번", "손님을 모아서 1번", "손님이 늘어도 2번"]),
    ],
    note="DSL이라면 innerJoin으로 한 번에 물어요.",
    desc="DAO에서 연관을 하나씩 읽을 때와 with로 함께 읽을 때의 조회 수",
)

part.branch(
    "58-16_choose",
    "무엇으로 표를 다룰까요?",
    "SQL을 어디까지 직접 보고 싶나요?",
    [
        ("객체만 보고 싶어요", "JPA", "스프링과 잘 맞아요", "shared"),
        ("타입 있는 SQL로", "Exposed", "코틀린과 Ktor에 어울려요", "main"),
        ("SQL 글 그대로", "JDBC", "가장 얇아요", "plan"),
    ],
    note="복잡한 통계 하나 때문에 전부 바꾸지는 않아요. 섞어도 돼요.",
    desc="JPA, Exposed, JDBC 가운데 고르는 물음",
)

part.chain(
    "58-17_line",
    "줄은 스레드가 아니라 연결 앞에 생겨요",
    [
        ("요청 100개", "코루틴이라\n가벼워요", "main"),
        ("연결 풀", "연결은 4개\n나머지는 기다려요", "bad"),
        ("데이터베이스", "한 번에\n4개를 해요", "good"),
    ],
    note="코루틴을 늘려도 이 줄은 짧아지지 않아요.",
    desc="많은 요청이 몇 개 없는 데이터베이스 연결 앞에서 기다리는 모습",
)

part.compare(
    "58-17_lane",
    "연결을 기다리는 동안 다른 일은",
    [
        ("Dispatchers.IO에 그대로", "bad", ["조회 100개가 스레드를 쥐어요", "파일 읽기가 줄을 서요", "238ms 기다렸어요"]),
        ("줄을 따로 두면", "good", ["조회는 4개씩만 나가요", "남은 스레드가 있어요", "1ms도 안 걸렸어요"]),
    ],
    note="limitedParallelism에 연결 수를 적어요.",
    desc="JDBC 조회를 IO 디스패처에 그대로 보냈을 때와 병렬 수를 제한했을 때 다른 일이 기다린 시간",
)

part.timeline(
    "58-17_cancel",
    "그만두라고 해도 조회는 계속돼요",
    [
        ("코루틴", [(0, 100, "", "main"), (100, 1000, "취소됐지만 조회를 기다려요", "bad")]),
        ("조회", [(0, 1000, "1초짜리 조회", "shared")]),
    ],
    end=1000,
    note="withTimeout은 100ms였지만 끝난 것은 1초 뒤였어요.",
    desc="JDBC 조회 중에 코루틴이 취소됐을 때 실제로 끝나는 시각",
    unit="ms",
    step=200,
)

part.chain(
    "58-17_twice",
    "하나씩 쥐고 하나씩 더 기다려요",
    [
        ("네 요청", "연결을 하나씩\n빌렸어요", "main"),
        ("하나 더", "아무도 안 놔서\n남은 게 없어요", "bad"),
        ("300ms 뒤", "기다리다 포기\n주문 실패", "bad"),
    ],
    note="요청 하나가 연결 하나만 쓰게 해요.",
    desc="연결을 쥔 채로 다른 연결을 더 빌리다 모두 멈추는 과정",
)

part.compare(
    "58-17_two",
    "기다리는 동안 무엇을 붙잡나요?",
    [
        ("JDBC", "shared", ["연결 하나와 스레드 하나", "도구와 드라이버가 많아요", "어느 데이터베이스나 있어요"]),
        ("R2DBC", "main", ["연결 하나", "suspend와 Flow로 써요", "드라이버를 확인해야 해요"]),
    ],
    note="둘 다 연결은 붙잡아요. 데이터베이스가 빨라지지는 않아요.",
    desc="JDBC와 R2DBC가 조회를 기다리는 동안 쓰는 자원",
)

part.branch(
    "58-17_choose",
    "어느 쪽으로 갈까요?",
    "앱 전체가 코루틴이나 리액티브인가요?",
    [
        ("아니요", "JDBC", "가상 스레드나 따로 둔 줄", "good"),
        ("네, 결과가 아주 길어요", "R2DBC", "Flow로 흘려 받아요", "main"),
        ("네, 조회가 짧아요", "JDBC로 시작", "재 보고 바꿔요", "shared"),
    ],
    note="연결 풀이 줄이라면 어느 쪽도 답이 아니에요. 조회를 먼저 고쳐요.",
    desc="JDBC와 R2DBC 가운데 고르는 물음",
)
