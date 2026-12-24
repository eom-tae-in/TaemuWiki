"""42 Kotlin/Wasm의 그림이에요. 시리즈 폴더에서 python3 _설계문서/그림/코틀린_그림_42.py"""
from kotlin_figure import Figure, Part

part = Part("42_Kotlin_Wasm")

part.rows(
    "42-01_layers",
    "코틀린 코드가 얹히는 자리",
    [
        ("counter.wasm", "코틀린에서 만든 명령. 숫자로 된 파일", "main"),
        ("counter.mjs", "명령을 불러오고 바깥과 이어 주는 자바스크립트", "main"),
        ("Wasm 엔진", "확인하고 기계어로 바꿔 돌려요. 메모리도 치워요", "shared"),
        ("집주인", "브라우저나 Node.js. 화면과 시계를 가졌어요", "plan"),
    ],
    note="위의 둘만 우리가 배포해요. 엔진은 브라우저 안에 이미 있어요.",
    desc="wasm 파일, 자바스크립트 이음새, 엔진, 집주인의 네 층",
    left=170,
)

part.chain(
    "42-01_stack",
    "5,000 × 3을 쟁반에서 계산해요",
    [
        ("값을 올려요", "쟁반: 5000", "main"),
        ("개수를 올려요", "쟁반: 5000, 3", "main"),
        ("둘을 집어 곱해요", "쟁반: 15000", "now"),
    ],
    note="맨 위에 남은 것이 함수의 답이에요.",
    desc="스택에 값 둘을 올리고 곱셈 명령이 둘을 집어 답을 올리는 순서",
)

part.compare(
    "42-01_memory",
    "만든 물건을 누가 치울까요?",
    [
        ("예전 방식", "rest", ["빈 바이트 배열 하나를 받아요", "자리 정하기도 청소도 내 몫", "청소부를 파일에 넣어 가요"]),
        ("WasmGC", "good", ["\"칸 둘짜리 물건\"을 달라고 해요", "엔진이 자리를 정하고 치워요", "청소부를 안 넣어도 돼요"]),
    ],
    note="코틀린은 오른쪽을 써요. 그래서 새 브라우저가 필요해요.",
    desc="선형 메모리 방식과 WasmGC 방식의 비교",
)

part.compare(
    "42-01_imports",
    "Wasm은 받은 것만 쓸 수 있어요",
    [
        ("파일 안에 적힌 부탁", "main", ["글자를 찍는 함수를 주세요", "오류를 만드는 함수를 주세요"]),
        ("적혀 있지 않은 것", "bad", ["파일 읽기", "네트워크", "화면 고치기"]),
    ],
    note="부탁에 없는 일은 코드 어디에 숨겨도 못 해요.",
    desc="wasm 파일이 바깥에 부탁한 함수와 할 수 없는 일",
)

part.rows(
    "42-01_browsers",
    "설정을 만지지 않아도 되는 가장 낮은 버전",
    [
        ("Chrome, Edge", "119부터", "good"),
        ("Firefox", "120부터", "good"),
        ("Safari", "18.2부터. 셋 가운데 가장 늦었어요", "now"),
        ("그보다 오래된 것", "못 돌려요. JS로 만든 것을 함께 둬요", "bad"),
    ],
    note="아이폰의 다른 브라우저도 대개 Safari의 엔진을 써요.",
    desc="Kotlin/Wasm을 돌릴 수 있는 브라우저의 최소 버전",
)

part.compare(
    "42-02_two",
    "옆에 누가 있나요?",
    [
        ("wasmJs", "main", ["옆에 자바스크립트가 있어요", "브라우저, Node.js", "화면, npm, Compose"]),
        ("wasmWasi", "plan", ["옆에 WASI만 있어요", "Wasmtime, WasmEdge, Node.js", "시계, 파일, 표준 출력"]),
    ],
    note="코틀린도 Wasm도 같아요. 부탁할 상대가 달라요.",
    desc="wasmJs 타깃과 wasmWasi 타깃의 비교",
)

part.compare(
    "42-02_ask",
    "\"지금 몇 시예요?\"",
    [
        ("wasmJs가 묻는 곳", "main", ["자바스크립트 함수에 물어요", "new Date()"]),
        ("wasmWasi가 묻는 곳", "plan", ["WASI의 함수에 물어요", "clock_time_get"]),
    ],
    note="내 코드의 Clock.System.now()는 한 글자도 다르지 않아요.",
    desc="같은 시계 코드가 타깃마다 다른 함수를 부르는 모습",
)

tree = Figure("웹 둘은 중간 폴더를 함께 써요", height=300, desc="commonMain 아래에 webMain과 wasmWasiMain이 있고 webMain 아래에 jsMain과 wasmJsMain이 있는 소스셋 그림")
tree.box(270, 56, 180, 48, "commonMain", "규칙, 계산", "shared")
tree.box(130, 146, 180, 48, "webMain", "브라우저 함수", "main")
tree.box(470, 146, 180, 48, "wasmWasiMain", "WASI", "plan")
tree.box(40, 236, 160, 40, "jsMain", "", "main")
tree.box(240, 236, 160, 40, "wasmJsMain", "", "main")
tree.arrow(330, 104, 230, 146)
tree.arrow(390, 104, 550, 146)
tree.arrow(190, 194, 130, 236)
tree.arrow(250, 194, 310, 236)
part.save(tree, "42-02_source-sets")

part.rows(
    "42-02_stability",
    "2.5.0의 \"안정\"에 든 것과 안 든 것",
    [
        ("언어와 표준 라이브러리", "안정. 코틀린의 호환 약속을 따라요", "good"),
        ("자바스크립트와 주고받기", "실험적. @OptIn을 적어요", "now"),
        ("@WasmImport, @WasmExport", "실험적. 라이브러리 만드는 사람의 것", "now"),
        ("컴포넌트 모델", "실험적", "now"),
    ],
    note="안쪽 코드는 마음 놓고, 문은 얇게 만들어요.",
    desc="Kotlin/Wasm의 안정 범위",
    left=230,
)

part.branch(
    "42-02_choose",
    "어느 타깃부터 켤까요?",
    "어디서 돌리나요?",
    [
        ("브라우저나 Node.js", "wasmJs", "도구가 가장 넉넉해요", "main"),
        ("그 밖의 Wasm 실행기", "wasmWasi", "WASI 0.1까지", "plan"),
        ("라이브러리라 몰라요", "둘 다. wasmJs 먼저", "도는 곳마다 테스트해요", "good"),
    ],
    note="서버에서 돌릴 프로그램이라면 JVM이 먼저예요.",
    desc="돌릴 곳에 따라 wasmJs와 wasmWasi를 고르는 갈래",
)

part.compare(
    "42-03_doors",
    "문을 지날 수 있는 것이 정해져 있어요",
    [
        ("들어올 때", "main", ["external, js(\"…\")", "숫자, 글자, 함수, JsAny", "타입이 틀리면 바뀌거나 멈춰요"]),
        ("나갈 때", "plan", ["@JsExport 함수만", "클래스와 리스트는 못 나가요", "대신 번호표를 내줘요"]),
    ],
    note="JS 타깃보다 좁지만, 못 지날 것은 컴파일러가 알려 줘요.",
    desc="자바스크립트에서 들어오는 문과 나가는 문의 규칙",
)

part.rows(
    "42-03_allowed",
    "무엇이 문을 지나나요?",
    [
        ("Int, Double, Boolean", "그대로 숫자와 참거짓", "good"),
        ("Long", "bigint. 5가 아니라 5n이에요", "now"),
        ("String", "자바스크립트 글자", "good"),
        ("List, 내 클래스", "컴파일 오류. 바꿔서 내보내요", "bad"),
        ("JsArray, JsReference", "바꾼 모양. 배열과 번호표", "good"),
    ],
    note="external로 적은 것과 함수도 지나요.",
    desc="타입마다 경계를 지날 수 있는지",
    left=200,
)

part.chain(
    "42-03_ticket",
    "물건은 가게에 두고 번호표만 줘요",
    [
        ("newCart()", "장바구니를\n만들고", "main"),
        ("번호표", "자바스크립트는\n들고만 있어요", "plan"),
        ("addTo(…)", "표를 내밀면", "plan"),
        ("cart.get()", "진짜 물건을\n꺼내 써요", "main"),
    ],
    note="번호표를 열어 봐도 빈 객체예요.",
    desc="JsReference로 코틀린 객체를 맡기고 다시 꺼내는 순서",
    height=84,
)

part.rows(
    "42-03_shaped",
    "틀린 값은 문에서 이렇게 돼요",
    [
        ("Int 자리에 \"5000\"", "5000", "good"),
        ("Int 자리에 \"오천\"", "0. 아무 말이 없어요", "bad"),
        ("Int 자리에 4999.9", "4999", "now"),
        ("String 자리에 5000", "쓰는 순간 프로그램이 멈춰요", "bad"),
        ("JsAny 자리에 undefined", "NullPointerException", "now"),
    ],
    note="JS 타깃과 달리 글자가 Int인 척 돌아다니지는 못해요.",
    desc="자바스크립트의 잘못된 값이 코틀린 타입으로 들어올 때의 결과",
    left=210,
)

part.rows(
    "42-03_catch",
    "바깥에서 난 일을 무엇으로 잡나요?",
    [
        ("자바스크립트가 던졌어요", "JsException. Exception으로는 안 잡혀요", "now"),
        ("Promise가 거절됐어요", "await에서 Exception으로 와요", "good"),
        ("글자가 글자가 아니었어요", "못 잡아요. RuntimeError", "bad"),
    ],
    note="catch (e: Exception)만 두면 첫 줄을 놓쳐요.",
    desc="자바스크립트 쪽 실패 세 가지가 코틀린에 오는 모양",
    left=220,
)

part.branch(
    "42-04_choose",
    "웹에 코틀린을 올린다면",
    "화면을 누가 그리나요?",
    [
        ("이미 있는 JS·TS 화면", "Kotlin/JS", "규칙만 코틀린으로", "main"),
        ("HTML로 새로 그려요", "Kotlin/JS", "검색, 번역, 접근성", "main"),
        ("앱과 같은 Compose 화면", "Kotlin/Wasm", "오래된 곳은 JS로 대신", "plan"),
    ],
    note="빠르기보다 화면이 먼저 갈라요.",
    desc="화면을 그리는 방법에 따라 Kotlin/JS와 Kotlin/Wasm을 고르는 갈래",
)

part.timeline(
    "42-04_race",
    "크롬에서 같은 계산을 시켰어요",
    [
        ("Long, Wasm", [(0, 19, "", "plan")]),
        ("Long, JS", [(0, 352, "352ms", "main")]),
        ("객체, Wasm", [(0, 17, "", "plan")]),
        ("객체, JS", [(0, 18, "", "main")]),
        ("글자, Wasm", [(0, 96, "96ms", "plan")]),
        ("글자, JS", [(0, 41, "", "main")]),
    ],
    end=380,
    note="Long은 19배 빠르고, 글자는 두 배 넘게 느렸어요.",
    desc="Long, 객체, 글자 계산을 Wasm과 JS로 돌린 시간 막대",
    step=50,
)

part.timeline(
    "42-04_size",
    "눌러서 보내는 크기",
    [
        ("한 줄, Wasm", [(0, 2.5, "", "plan")]),
        ("한 줄, JS", [(0, 2.1, "", "main")]),
        ("코루틴, Wasm", [(0, 16.9, "16.9", "plan")]),
        ("코루틴, JS", [(0, 22.6, "22.6", "main")]),
        ("정규식, Wasm", [(0, 80.4, "80.4", "plan")]),
        ("정규식, JS", [(0, 10.3, "10.3", "main")]),
    ],
    end=90,
    note="무엇을 쓰느냐가 형식보다 크게 갈라요.",
    desc="한 줄, 코루틴, 정규식 프로그램의 gzip 크기를 Wasm과 JS로 견준 막대",
    unit="KB",
    step=20,
)

both = Figure("둘 다 만들어 두고 브라우저가 하나만 받아요", height=282, desc="공통 코드가 Wasm과 JS 두 결과물이 되고 새 브라우저는 Wasm을, 오래된 브라우저는 JS를 받는 그림")
both.box(24, 108, 160, 60, "공통 코드", "하나만 써요", "shared")
both.box(280, 62, 170, 56, "Wasm", "wasmJs 타깃", "plan")
both.box(280, 158, 170, 56, "JavaScript", "js 타깃", "main")
both.box(536, 62, 160, 56, "새 브라우저", "", "good")
both.box(536, 158, 160, 56, "오래된 브라우저", "", "rest")
both.arrow(184, 128, 280, 90)
both.arrow(184, 148, 280, 186)
both.arrow(450, 90, 536, 90)
both.arrow(450, 186, 536, 186)
both.note("코드는 한 벌, 빌드는 두 번이에요.")
part.save(both, "42-04_fallback")

part.chain(
    "42-05_path",
    "숫자뿐인 자리를 코틀린의 줄로",
    [
        ("스택", "0x5c28", "bad"),
        ("소스 맵", "자리와 줄의 짝", "shared"),
        ("코틀린", "Checkout.kt 7째 줄", "good"),
    ],
    note="브라우저의 개발자 도구가 이 일을 대신 해 줘요.",
    desc="스택의 자리 번호를 소스 맵으로 코틀린 소스의 줄로 바꾸는 순서",
)

part.compare(
    "42-05_builds",
    "같은 실수, 두 빌드의 스택",
    [
        ("개발용", "good", ["crash.priceOf", "crash.checkout", "crash.main"]),
        ("배포용", "bad", ["wasm-function[40]", "wasm-function[15]", "wasm-function[58]"]),
    ],
    note="예외의 글은 양쪽에 그대로 남아요. 거기에 기대요.",
    desc="개발용 빌드와 배포용 빌드의 스택 트레이스 비교",
)

part.compare(
    "42-05_trap",
    "예외와 트랩은 달라요",
    [
        ("코틀린의 예외", "good", ["catch로 잡아요", "배열의 범위 밖, 0으로 나누기", "글이 남아요"]),
        ("트랩", "bad", ["코틀린은 못 잡아요", "글자가 아닌 글자", "JS의 RuntimeError"]),
    ],
    note="트랩은 엔진이 \"더는 못 가요\" 하고 멈춘 거예요.",
    desc="코틀린 예외와 Wasm 트랩의 차이",
)

part.rows(
    "42-05_tools",
    "어디서 들여다볼까요?",
    [
        ("줄마다 멈춰 보기", "브라우저의 Sources 탭이나 IntelliJ", "main"),
        ("변수를 읽기 좋게", "개발자 도구에서 custom formatters를 켜요", "main"),
        ("스택의 번호 하나", "소스 맵으로 바꿔요", "shared"),
        ("배포한 곳의 오류", "내가 적어 둔 글을 봐요", "plan"),
    ],
    note="wasmWasi는 IDE에서 멈춰 볼 수 없어요.",
    desc="상황마다 쓸 디버깅 도구",
    left=190,
)

part.rows(
    "42-99_map",
    "다섯 편을 한 장에",
    [
        ("무엇인가", "엔진이 청소까지 해 주는 낮은 명령", "main"),
        ("어디서 도나", "JS 옆이면 wasmJs, 아니면 wasmWasi", "main"),
        ("어떻게 만나나", "숫자, 글자, 번호표만 지나요", "shared"),
        ("언제 고르나", "Compose 화면이면 Wasm", "plan"),
        ("어떻게 고치나", "예외의 글과 소스 맵", "good"),
    ],
    note="안쪽은 JVM과 닮았고, 바깥은 자바스크립트예요.",
    desc="42 파트 다섯 노트의 요점",
    left=170,
)

part.compare(
    "42-99_till",
    "같은 계산대, 달라진 두 곳",
    [
        ("JS 타깃", "main", ["클래스를 그대로 내보내요", "till.sellCake()", "잘못된 값이 안까지 와요"]),
        ("Wasm 타깃", "plan", ["번호표와 함수를 내보내요", "sellCake(till)", "문에서 바뀌거나 멈춰요"]),
    ],
    note="케이크를 세는 안쪽 코드는 그대로예요.",
    desc="JS 타깃의 계산대와 Wasm 타깃의 계산대 비교",
)
