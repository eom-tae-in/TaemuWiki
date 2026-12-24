"""41 Kotlin/JS의 그림이에요. 시리즈 폴더에서 python3 _설계문서/그림/코틀린_그림_41.py"""
from kotlin_figure import Part

part = Part("41_Kotlin_JS")

part.rows(
    "41-01_layers",
    "코틀린 코드가 얹히는 자리",
    [
        ("내 코드", "코틀린에서 자바스크립트로 옮긴 것", "main"),
        ("표준 라이브러리", "내 코드가 쓰는 만큼만 같은 파일에", "main"),
        ("JS 엔진", "읽고 실행해요. 메모리도 치워요", "shared"),
        ("집주인", "브라우저나 Node.js. 타이머, 화면, 파일을 줘요", "plan"),
    ],
    note="위의 둘만 우리가 배포해요. 아래 둘은 이미 가 있어요.",
    desc="내 코드, 표준 라이브러리, 엔진, 집주인의 네 층",
    left=170,
)

part.timeline(
    "41-01_after-main",
    "main이 끝나도 프로그램은 남아요",
    [
        ("엔진", [(0, 12, "main", "main"), (50, 62, "손님", "good")]),
        ("집주인", [(4, 50, "50ms를 재요", "plan")]),
    ],
    end=70,
    note="맡겨 둔 타이머가 있으면 Node.js는 기다렸다가 끝나요.",
    desc="main이 끝난 뒤 맡겨 둔 타이머가 불리는 시간 그림",
    step=10,
)

part.compare(
    "41-01_slices",
    "10ms 뒤에 불러 달라고 했어요",
    [
        ("한 번에 100ms", "bad", ["계산이 끝날 때까지 못 불러요", "실제로는 101.9ms 뒤"]),
        ("10ms씩 열 조각", "good", ["조각 사이에 끼어들어요", "실제로는 10.2ms 뒤"]),
    ],
    note="일의 양은 같아요. 사이사이 손을 놓았을 뿐이에요.",
    desc="긴 계산을 한 번에 할 때와 나눠 할 때 타이머가 불린 시각",
)

part.chain(
    "41-01_file-init",
    "최상위 val은 언제 만들어질까요?",
    [
        ("파일을 읽음", "아직\n안 만들어요", "rest"),
        ("그 파일의 함수를\n처음 부름", "val을 모두\n만들어요", "now"),
        ("다시 부름", "만든 것을\n그대로 써요", "good"),
    ],
    note="안 쓰는 파일의 val은 끝까지 안 만들어져요.",
    desc="최상위 프로퍼티가 파일 단위로 늦게 만들어지는 순서",
    height=84,
)

part.chain(
    "41-02_path",
    "소스에서 실행까지",
    [
        ("코틀린 소스", "jsMain", "main"),
        ("klib", "모듈마다 하나", "rest"),
        ("자바스크립트", ".mjs, .d.mts", "now"),
        ("브라우저, Node", "읽고 실행", "good"),
    ],
    note="Gradle이 이 길을 한 번에 가 줘요.",
    desc="코틀린 소스가 klib과 자바스크립트 파일을 거쳐 실행되는 길",
)

part.branch(
    "41-02_target",
    "무엇을 켤까요?",
    "만든 것을 어디서 돌리나요?",
    [
        ("사람이 보는 웹 페이지", "browser()", "webpack으로 묶어요", "main"),
        ("서버, 명령줄 도구", "nodejs()", "Node.js로 돌려요", "plan"),
        ("다른 JS 프로젝트", "binaries.library()", ".d.ts도 함께 내요", "good"),
    ],
    note="하나의 js 블록에 여럿을 함께 켤 수 있어요.",
    desc="실행할 곳에 따라 고르는 JS 타깃 설정",
)

part.rows(
    "41-02_modules",
    "같은 greet를 내보내는 모양",
    [
        ("ES 모듈", "export { greet }", "good"),
        ("CommonJS", "module.exports.cafe.greet", "plan"),
        ("UMD", "AMD, CommonJS, 전역을 모두 흉내", "shared"),
        ("plain", "전역의 cafe.cafe.greet", "rest"),
    ],
    note="ES 모듈만 패키지 이름이 사라져요.",
    desc="네 가지 모듈 형식에서 함수가 드러나는 모양",
    left=150,
)

part.compare(
    "41-02_two-files",
    "모듈마다 파일이 하나씩 나와요",
    [
        ("cafe.mjs", "good", ["내 코드", "452바이트"]),
        ("kotlin-kotlin-stdlib.mjs", "rest", ["쓴 만큼의 표준 라이브러리", "16,933바이트"]),
    ],
    note="앞의 파일이 뒤의 파일을 import 해요.",
    desc="내 코드 파일과 표준 라이브러리 파일의 크기",
)

part.chain(
    "41-02_npm",
    "npm 패키지가 들어오는 길",
    [
        ("npm(…)", "내가 적어요", "main"),
        ("package.json", "플러그인이\n만들어요", "rest"),
        ("yarn.lock", "정해진 버전을\n저장소에", "now"),
        ("node_modules", "내려받은 것", "good"),
    ],
    note="내가 고치는 것은 맨 앞이에요. 노란 칸도 저장소에 올려요.",
    desc="Gradle에 적은 npm 의존성이 설치되기까지의 순서",
    height=84,
)

part.rows(
    "41-03_doors",
    "두 언어 사이의 문 넷",
    [
        ("external", "JS에 있는 것을 타입과 함께 적어요", "good"),
        ("dynamic", "타입 검사를 꺼요. 뭐든 되고 뭐든 틀려요", "bad"),
        ("js(\"…\")", "자바스크립트를 그대로 끼워 넣어요", "shared"),
        ("@JsExport", "코틀린 것을 이름 그대로 내보내요", "main"),
    ],
    note="위의 셋은 들어오는 문, 마지막은 나가는 문이에요.",
    desc="코틀린과 자바스크립트를 잇는 네 가지 방법",
    left=150,
)

part.chain(
    "41-03_trust",
    "external은 약속일 뿐이에요",
    [
        ("내가 적은 선언", "total: Int", "main"),
        ("컴파일러", "그대로 믿어요", "plan"),
        ("실제 값", "\"600\"일 수도", "bad"),
    ],
    note="선언이 틀려도 컴파일은 돼요. 돌려 봐야 알아요.",
    desc="external 선언을 컴파일러가 확인 없이 믿는다는 그림",
)

part.rows(
    "41-03_types",
    "내보내면 이렇게 보여요",
    [
        ("Int, Double", "number", "main"),
        ("Long", "bigint (es2020)", "now"),
        ("List<T>", "KtList<T>, 보기로 꺼내요", "plan"),
        ("T?", "T | null | undefined", "shared"),
        ("suspend fun", "Promise", "good"),
    ],
    note="Duration, UInt처럼 짝이 없는 타입은 any가 돼요.",
    desc="코틀린 타입과 타입스크립트 타입의 짝",
    left=170,
)

part.compare(
    "41-03_names",
    "바깥에서 보이는 이름",
    [
        ("그냥 클래스", "bad", ["price는 price_1이 돼요", "배포용에서는 z4_1", "바깥에서 쓰지 않아요"]),
        ("@JsExport 클래스", "good", ["price 그대로예요", "안 써도 지워지지 않아요", "바꾸면 남의 코드가 깨져요"]),
    ],
    note="내보낸 이름은 약속이 돼요. 꼭 쓸 것만 내보내요.",
    desc="내보내지 않은 클래스와 내보낸 클래스의 이름",
)

part.rows(
    "41-04_four",
    "달라지는 까닭 넷",
    [
        ("숫자가 하나", "Int, Float, Double이 모두 number예요", "bad"),
        ("범위 밖이 조용함", "없는 자리를 읽고 써도 예외가 없어요", "bad"),
        ("남의 오류", "JS가 던진 것은 Exception이 아니에요", "now"),
        ("남의 정규식", "문법은 자바스크립트의 것이에요", "plan"),
    ],
    note="반올림이나 문법이 틀린 것이 아니라 바탕이 달라요.",
    desc="JS에서 결과가 달라지는 네 가지 까닭",
    left=170,
)

part.rows(
    "41-04_long",
    "Long은 타깃에 따라 달라요",
    [
        ("es5, es2015", "숫자 둘을 가진 객체", "shared"),
        ("es2020", "bigint", "good"),
    ],
    note="정확한 것은 둘 다 같아요. 빠르기와 주고받기가 달라요.",
    desc="ECMAScript 타깃에 따른 Long의 표현",
    left=170,
)

part.rows(
    "41-04_speed",
    "덧셈 2천만 번 (작을수록 좋아요)",
    [
        ("10ms", "Int", "good"),
        ("316ms", "Long, es2020 (bigint)", "plan"),
        ("886ms", "Long, es2015 (객체)", "bad"),
    ],
    note="JVM에서는 Int와 Long이 모두 10ms를 넘지 않았어요.",
    desc="Int와 두 가지 Long으로 덧셈을 한 시간",
    left=130,
)

part.chain(
    "41-04_catch",
    "JS가 던진 TypeError는 어디로 갈까요?",
    [
        ("null.name", "엔진이 던져요", "bad"),
        ("catch\n(e: Exception)", "그냥\n지나가요", "rest"),
        ("catch\n(e: Throwable)", "여기서\n잡혀요", "now"),
    ],
    note="코틀린이 던진 예외는 어디서나 Exception으로 잡혀요.",
    desc="자바스크립트의 오류가 Exception 갈래를 지나 Throwable에서 잡히는 순서",
    height=84,
)

part.rows(
    "41-05_bridge",
    "약속과 중단 함수를 잇는 다리",
    [
        ("Promise", "await()로 기다려요", "main"),
        ("suspend 함수", "promise { }로 건네요", "good"),
        ("콜백", "suspendCancellableCoroutine", "plan"),
    ],
    note="위에서부터 있는 것을 먼저 써요.",
    desc="Promise, suspend 함수, 콜백을 코루틴과 잇는 방법",
    left=170,
)

part.rows(
    "41-05_dispatchers",
    "이름은 셋, 스레드는 하나",
    [
        ("Default", "집주인의 줄에 넣어요", "main"),
        ("Main", "Default와 같고, immediate가 있어요", "main"),
        ("IO", "없어요. 적으면 컴파일이 안 돼요", "bad"),
    ],
    note="어디로 보내도 긴 계산은 화면을 멈춰요.",
    desc="JS에서 디스패처들이 하는 일",
    left=130,
)

part.timeline(
    "41-05_gap",
    "케이크 하나에 손님 둘",
    [
        ("손님 1", [(0, 2, "1개?", "plan"), (2, 10, "결제 기다림", "rest"), (10, 12, "빼기", "good")]),
        ("손님 2", [(2, 4, "1개?", "plan"), (4, 12, "결제 기다림", "rest"), (12, 14, "빼기", "bad")]),
    ],
    end=16,
    note="확인과 빼기 사이에 멈추는 곳이 있으면 -1개가 돼요.",
    desc="확인과 빼기 사이의 기다림에 다른 코루틴이 끼어드는 시간 그림",
    step=4,
)

part.rows(
    "41-05_pause",
    "10ms 타이머가 실제로 불린 때",
    [
        ("100ms", "쉬지 않고 계산", "bad"),
        ("100ms", "사이마다 yield()", "bad"),
        ("10ms", "사이마다 delay(1)", "good"),
    ],
    note="yield()는 코루틴끼리만 자리를 바꿔요.",
    desc="긴 계산 사이에 쉬는 방법에 따라 타이머가 불린 때",
    left=130,
)

part.chain(
    "41-05_cancel",
    "취소는 어디까지 갈까요?",
    [
        ("내 코루틴", "바로 멈춰요", "good"),
        ("await()", "기다림만 풀려요", "plan"),
        ("Promise의 일", "끝까지 해요", "bad"),
    ],
    note="시작한 일까지 멈추려면 멈추는 방법을 직접 이어 줘요.",
    desc="취소가 코루틴과 await까지만 닿고 Promise의 일에는 닿지 않는다는 그림",
)

part.rows(
    "41-06_size",
    "한 줄 찍는 프로그램의 크기",
    [
        ("654KB", "개발용. 표준 라이브러리가 통째로", "bad"),
        ("16.9KB", "안 쓰는 것을 덜어 냄", "plan"),
        ("5.1KB", "이름을 줄이고 빈칸을 없앰", "good"),
        ("2.1KB", "gzip으로 눌러 보냄", "good"),
    ],
    note="개발용 파일의 크기를 보고 놀라지 않아도 돼요.",
    desc="단계마다 줄어드는 자바스크립트 파일의 크기",
    left=130,
)

part.rows(
    "41-06_map",
    "코틀린이 이렇게 바뀌어요",
    [
        ("class", "class", "main"),
        ("val price", "this.price_1", "shared"),
        ("기본 인자", "함수가 하나 더", "plan"),
        ("Int 곱셈", "Math.imul", "now"),
        ("sumOf { }", "while 반복문", "good"),
        ("suspend fun", "function*", "good"),
    ],
    note="es2015 타깃의 결과예요.",
    desc="코틀린 문법과 만들어진 자바스크립트의 짝",
    left=170,
)

part.compare(
    "41-06_suspend",
    "suspend 함수가 되는 것",
    [
        ("es5", "shared", ["직접 만든 상태 머신", "switch (this.state_1)", "두 줄이 30줄 남짓으로"]),
        ("es2015부터", "good", ["자바스크립트의 제너레이터", "function *bell(…)", "거의 원래 모양 그대로"]),
    ],
    note="하는 일은 같아요. 읽기와 멈춰 보기가 달라요.",
    desc="타깃에 따라 suspend 함수가 만들어지는 두 가지 모양",
)

part.rows(
    "41-06_cost",
    "무엇을 쓰면 얼마나 늘까요? (gzip)",
    [
        ("2.1KB", "println 한 줄", "good"),
        ("4.9KB", "리스트를 정렬하고 바꾸기", "good"),
        ("10.3KB", "Regex", "plan"),
        ("22.6KB", "코루틴의 delay", "now"),
    ],
    note="처음 쓸 때 크게 늘고, 또 쓸 때는 조금만 늘어요.",
    desc="기능별로 만들어진 파일의 크기",
    left=130,
)

part.branch(
    "41-06_diet",
    "파일이 너무 커요",
    "어떤 파일을 재고 있나요?",
    [
        ("development가 붙은 것", "배포용으로 다시", "production 태스크", "now"),
        ("배포용, 안 누른 것", "gzip으로 재요", "사용자가 받는 크기", "plan"),
        ("배포용, 누른 것", "쓰는 것을 봐요", "라이브러리, 내보낸 것", "bad"),
    ],
    note="앞의 둘에서 대부분 풀려요.",
    desc="만들어진 파일이 클 때 확인하는 순서",
)

part.chain(
    "41-99_till",
    "케이크 하나를 파는 차례",
    [
        ("남았나 보고\n바로 빼기", "멈춤 없이", "main"),
        ("결제 창에\n묻기", "기다려요", "rest"),
        ("온 값을\n확인", "숫자인가요?", "now"),
        ("안 되면\n되돌리기", "Throwable로", "bad"),
    ],
    note="기다리기 전에 빼 두면 둘에게 팔 수 없어요.",
    desc="재고를 먼저 빼고 결제를 확인한 뒤 실패하면 되돌리는 순서",
    height=84,
)

part.rows(
    "41-99_map",
    "Kotlin/JS를 한 장으로",
    [
        ("돌아가는 곳", "엔진 하나, 스레드 하나. 끝나야 다음 일", "main"),
        ("만드는 것", "모듈마다 .mjs, 필요하면 .d.mts", "plan"),
        ("주고받기", "external로 들이고 @JsExport로 내요", "good"),
        ("조심할 것", "숫자, 범위 밖, JS의 오류", "bad"),
        ("기다리기", "await와 promise. 스레드는 그대로 하나", "now"),
    ],
    note="앞의 두 줄이 뒤의 세 줄을 설명해요.",
    desc="41 파트의 다섯 가지 요점",
    left=150,
)
