"""44 멀티플랫폼 개념의 그림이에요. 시리즈 폴더에서 python3 _설계문서/그림/코틀린_그림_44.py"""
from kotlin_figure import Figure, Part

part = Part("44_멀티플랫폼_개념")

one_rule = Figure("규칙은 한 벌, 결과물은 플랫폼마다", height=310, desc="할인 규칙 하나를 세 번 컴파일해 JVM, JS, Wasm의 결과물이 되고 손님마다 받는 그림")
one_rule.box(24, 134, 170, 66, "할인 규칙", "코틀린, 한 벌", "shared")
one_rule.box(280, 58, 170, 56, "JVM용 파일", "서버, 안드로이드", "main")
one_rule.box(280, 139, 170, 56, "JS용 파일", "웹 화면, Node.js", "main")
one_rule.box(280, 220, 170, 56, "Wasm용 파일", "웹 화면", "main")
one_rule.box(536, 58, 160, 56, "682원", "", "good")
one_rule.box(536, 139, 160, 56, "682원", "", "good")
one_rule.box(536, 220, 160, 56, "682원", "", "good")
for middle in (86, 167, 248):
    one_rule.arrow(194, 167, 280, middle)
    one_rule.arrow(450, middle, 536, middle)
part.save(one_rule, "44-01_one-rule")

part.compare(
    "44-01_drift",
    "4,550원의 15%를 두 번 적었더니",
    [
        ("코틀린으로 적은 규칙", "good", ["원 단위 아래를 버려요", "682원"]),
        ("손으로 옮긴 JS", "bad", ["반올림해요", "683원"]),
    ],
    note="둘 다 그럴듯해요. 그래서 한동안 아무도 몰라요.",
    desc="같은 규칙을 코틀린과 자바스크립트로 따로 적어 1원이 어긋난 비교",
)

part.rows(
    "44-01_spectrum",
    "어디까지 나눌까요?",
    [
        ("로직 한 조각", "할인 계산, 입력 확인. 기존 앱에 끼워 넣기 쉬워요", "good"),
        ("로직 전부", "네트워크, 저장, 화면의 상태까지. 화면은 따로 그려요", "main"),
        ("화면까지", "Compose Multiplatform. 거의 한 벌이에요", "plan"),
    ],
    note="위에서 시작해 아래로 내려가요. 한 번에 고르지 않아도 돼요.",
    desc="공유 범위의 세 단계",
    left=150,
)

part.compare(
    "44-01_price",
    "얻는 것과 내는 것",
    [
        ("얻는 것", "good", ["규칙이 한 곳에만 있어요", "테스트도 한 번 적어요", "플랫폼 기능은 그대로 써요"]),
        ("내는 것", "now", ["빌드가 길고 복잡해져요", "공통에서 쓸 라이브러리가 줄어요", "플랫폼마다 아는 사람이 필요해요"]),
    ],
    note="오른쪽은 첫날부터, 왼쪽은 규칙이 바뀔 때마다 와요.",
    desc="멀티플랫폼의 이득과 비용",
)

part.branch(
    "44-01_choose",
    "멀티플랫폼을 쓸까요?",
    "같은 규칙이 두 곳 이상에 있나요?",
    [
        ("한 곳뿐이에요", "한 플랫폼으로 시작", "나중에 옮길 수 있어요", "rest"),
        ("두 곳, 자주 바뀌어요", "규칙부터 나누기", "로직 한 조각", "good"),
        ("두 곳, 거의 안 바뀌어요", "두 번 적고 견주기", "같은 예로 테스트해요", "now"),
    ],
    note="\"언젠가 쓸지도\"는 두 곳이 아니에요.",
    desc="멀티플랫폼을 쓸지 정하는 질문",
)

tree = Figure("타깃 일곱 개가 만든 소스셋", height=446, desc="commonMain 아래로 jvmMain, webMain, nativeMain이 갈라지고 다시 더 좁은 소스셋으로 갈라지는 나무")
tree.box(280, 56, 160, 42, "commonMain", "", "shared")
tree.box(24, 126, 110, 42, "jvmMain", "", "main")
tree.box(190, 126, 120, 42, "webMain", "", "plan")
tree.box(470, 126, 130, 42, "nativeMain", "", "plan")
tree.box(130, 196, 96, 42, "jsMain", "", "main")
tree.box(244, 196, 126, 42, "wasmJsMain", "", "main")
tree.box(410, 196, 120, 42, "appleMain", "", "plan")
tree.box(566, 196, 120, 42, "linuxMain", "", "plan")
tree.box(330, 266, 110, 42, "iosMain", "", "plan")
tree.box(456, 266, 116, 42, "macosMain", "", "plan")
tree.box(214, 336, 146, 42, "iosArm64Main", "", "main")
tree.box(376, 336, 210, 42, "iosSimulatorArm64Main", "", "main")
for start, end in (((320, 98), (92, 126)), ((350, 98), (258, 126)), ((400, 98), (528, 126)), ((235, 168), (184, 196)), ((265, 168), (300, 196)),
                   ((520, 168), (474, 196)), ((552, 168), (620, 196)), ((458, 238), (390, 266)), ((480, 238), (512, 266)), ((372, 308), (296, 336)), ((400, 308), (470, 336))):
    tree.arrow(*start, *end)
tree.note("맥과 리눅스의 맨 아래 칸은 뺐어요.")
part.save(tree, "44-02_tree")

part.rows(
    "44-02_compile-in",
    "한 타깃을 컴파일할 때 들어가는 것",
    [
        ("jvm", "jvmMain + commonMain", "main"),
        ("js", "jsMain + webMain + commonMain", "main"),
        ("iosArm64", "iosArm64Main + iosMain + appleMain + nativeMain + commonMain", "main"),
    ],
    note="아래에서 위로 거슬러 올라가며 모아요. 옆 가지는 들어가지 않아요.",
    desc="타깃별로 컴파일에 들어가는 소스셋 목록",
    left=120,
)

part.branch(
    "44-02_where",
    "이 코드는 어느 폴더에 둘까요?",
    "무엇을 부르나요?",
    [
        ("코틀린 표준 라이브러리만", "commonMain", "계산, 문자열, 컬렉션", "shared"),
        ("브라우저 함수", "webMain", "js와 wasmJs가 함께", "plan"),
        ("java.io.File", "jvmMain", "자바에만 있어요", "main"),
    ],
    note="쓸 수 있는 가장 넓은 곳에 둬요. 막히면 한 칸 내려요.",
    desc="코드가 부르는 것에 따라 소스셋을 고르는 질문",
)

part.compare(
    "44-02_two-checks",
    "공통 코드에 java.io.File을 적으면",
    [
        ("jvm만 컴파일", "bad", ["통과해요", "자바가 옆에 있으니까요"]),
        ("공통 코드만 따로 검사", "good", ["java를 몰라요", "Unresolved reference로 멈춰요"]),
    ],
    note="내 컴퓨터에서 JVM 테스트만 돌리면 왼쪽만 봐요. check를 돌려요.",
    desc="JVM 컴파일과 공통 메타데이터 컴파일의 결과 비교",
)

part.compare(
    "44-02_overload",
    "공통 코드가 describe(4500)을 부르면",
    [
        ("같은 모듈에 있을 때", "good", ["공통의 describe(Any)", "JVM 쪽은 보이지 않아요"]),
        ("남의 라이브러리에 있을 때", "now", ["JVM의 describe(Int)가 골라져요", "JS에서는 describe(Any)"]),
    ],
    note="오른쪽은 플랫폼마다 답이 달라져요. 새 컴파일 방식이 고치려는 일이에요.",
    desc="같은 이름의 함수를 고르는 결과가 모듈에 따라 달라지는 비교",
)

pair = Figure("공통은 약속, 플랫폼은 몸", height=310, desc="commonMain의 expect 선언이 jvmMain과 webMain의 actual과 짝지어지는 그림")
pair.box(230, 58, 260, 58, "expect fun won", "commonMain. 몸이 없어요", "shared")
pair.box(70, 176, 260, 58, "actual fun won", "jvmMain. NumberFormat", "main")
pair.box(390, 176, 260, 58, "actual fun won", "webMain. toLocaleString", "plan")
pair.arrow(240, 176, 320, 116)
pair.arrow(480, 176, 400, 116)
pair.note("타깃마다 컴파일할 때 하나와 짝이 돼요.")
part.save(pair, "44-03_pair")

part.chain(
    "44-03_when",
    "짝은 컴파일할 때 정해져요",
    [
        ("소스를 모아요", "공통 + 이 타깃", "main"),
        ("짝을 찾아요", "이름, 타입, 패키지", "now"),
        ("하나만 남겨요", "won 하나", "good"),
    ],
    note="JVM의 클래스 파일을 열어 보면 won은 하나뿐이에요. 고르는 코드는 없어요.",
    desc="타깃별 컴파일에서 expect와 actual이 하나로 합쳐지는 순서",
)

part.rows(
    "44-03_mismatch",
    "이럴 때 짝이 되지 않아요",
    [
        ("타깃 하나에 actual이 없어요", "그 타깃의 컴파일이 멈춰요", "bad"),
        ("인자 타입이 달라요", "Int와 Long은 다른 선언이에요", "bad"),
        ("패키지가 달라요", "폴더가 아니라 package 줄을 봐요", "bad"),
        ("기본 인자를 actual에 적었어요", "expect에만 적을 수 있어요", "bad"),
    ],
    note="모두 컴파일할 때 알려 줘요. 실행하다 만나지 않아요.",
    desc="expect와 actual이 짝지어지지 않는 네 경우",
    left=250,
)

part.compare(
    "44-03_interface",
    "플랫폼마다 다른 것을 감싸는 두 길",
    [
        ("expect class", "now", ["아직 베타예요", "타깃마다 딱 하나", "테스트용을 끼울 수 없어요"]),
        ("인터페이스 + 만드는 함수", "good", ["평범한 코틀린이에요", "구현이 여럿이어도 돼요", "테스트에서 가짜를 넣어요"]),
    ],
    note="expect는 만드는 함수 하나로 충분해요.",
    desc="expect class와 인터페이스 방식의 비교",
)

part.branch(
    "44-03_choose",
    "플랫폼마다 달라야 해요. 어떻게 적을까요?",
    "무엇이 다른가요?",
    [
        ("값 하나, 함수 한둘", "expect 함수", "안정이에요", "good"),
        ("하는 일이 여럿이에요", "인터페이스", "시작할 때 넘겨요", "main"),
        ("있는 타입을 그대로", "expect class", "typealias로 이어요", "now"),
    ],
    note="이미 공통 라이브러리가 있다면 셋 다 필요 없어요. 먼저 찾아봐요.",
    desc="플랫폼 차이를 적는 방법을 고르는 질문",
)

line = Figure("한 줄을 적으면 타깃마다 제 파일을 받아요", height=334, desc="commonMain에 적은 코루틴 의존성 한 줄이 JVM, JS, Wasm의 파일 셋으로 풀리는 그림")
line.box(24, 126, 220, 64, "coroutines-core 1.11.0", "commonMain에 한 줄", "shared")
line.box(360, 56, 336, 50, "…-core-jvm-1.11.0.jar", "", "main")
line.box(360, 133, 336, 50, "…-core-js-1.11.0.klib", "", "main")
line.box(360, 210, 336, 50, "…-core-wasm-js-1.11.0.klib", "", "main")
for middle in (81, 158, 235):
    line.arrow(244, 158, 360, middle)
line.note("고르는 것은 Gradle이에요. 라이브러리가 함께 올린 안내문을 읽어요.")
part.save(line, "44-04_one-line")

part.rows(
    "44-04_down",
    "의존성은 아래로 흘러요",
    [
        ("commonMain에 적으면", "모든 타깃에서 쓸 수 있어요", "shared"),
        ("webMain에 적으면", "js와 wasmJs에서", "plan"),
        ("jvmMain에 적으면", "jvm에서만. 공통 코드는 몰라요", "main"),
        ("commonTest에 적으면", "모든 타깃의 테스트에서", "good"),
    ],
    note="위에 적을수록 많은 곳이 받아요. 대신 모든 타깃을 지원해야 해요.",
    desc="의존성을 적은 소스셋과 쓸 수 있는 곳",
    left=210,
)

part.compare(
    "44-04_blocked",
    "JVM 전용을 commonMain에 적으면",
    [
        ("안내문이 있는 라이브러리", "main", ["js용이 없다는 것을 알아요", "받기 전에 멈춰요"]),
        ("안내문이 없는 옛 jar", "now", ["받는 데는 성공해요", "컴파일하다 멈춰요"]),
    ],
    note="오류가 나는 때가 달라요. 고치는 법은 같아요. jvmMain으로 옮겨요.",
    desc="Gradle 메타데이터가 있는 JVM 전용 라이브러리와 없는 jar의 실패 시점 비교",
)

part.branch(
    "44-04_choose",
    "라이브러리를 어디에 적을까요?",
    "내 타깃을 모두 지원하나요?",
    [
        ("네", "commonMain", "한 번만 적어요", "good"),
        ("몇 개만", "중간 소스셋", "webMain, appleMain", "plan"),
        ("하나만", "그 플랫폼 소스셋", "공통에는 인터페이스를", "main"),
    ],
    note="지원 목록은 klibs.io나 라이브러리의 문서에서 봐요.",
    desc="라이브러리의 지원 타깃에 따라 적을 소스셋을 고르는 질문",
)

outputs = Figure("한 모듈에서 나온 파일 넷", height=326, desc="till 모듈의 소스셋이 jar, js klib, wasm klib, 메타데이터 jar가 되는 그림")
outputs.box(24, 128, 170, 72, "till 모듈", "소스셋 다섯", "shared")
for top, name, sub, tone in ((56, "till-jvm.jar", "클래스 파일. 3,181바이트", "main"), (122, "till-js.klib", "코틀린 중간 표현. 4,962바이트", "main"),
                             (188, "till-wasm-js.klib", "코틀린 중간 표현. 4,739바이트", "main"), (254, "till-metadata.jar", "공통 선언의 모양. 3,343바이트", "plan")):
    outputs.box(330, top, 366, 54, name, sub, tone)
    outputs.arrow(194, 164, 330, top + 27)
part.save(outputs, "44-05_outputs")

part.chain(
    "44-05_two-steps",
    "klib은 아직 실행할 수 없어요",
    [
        ("코틀린 소스", ".kt", "shared"),
        ("klib", "남이 가져다 쓸 부품", "plan"),
        ("실행 파일", ".mjs, .wasm, .kexe", "good"),
    ],
    note="앞은 모듈마다 따로, 뒤는 마지막 앱에서 한꺼번에 해요.",
    desc="소스가 klib이 되고 klib이 모여 실행 파일이 되는 순서",
    labels=("컴파일", "링크"),
)

part.compare(
    "44-05_metadata",
    "공통 코드는 두 번 쓰여요",
    [
        ("타깃마다 컴파일할 때", "main", ["소스째 함께 들어가요", "몸까지 결과물이 돼요"]),
        ("공통만 따로 컴파일할 때", "plan", ["선언의 모양만 남겨요", "다른 모듈의 공통 코드가 봐요"]),
    ],
    note="metadata에는 함수의 몸이 없어요. 이름과 타입뿐이에요.",
    desc="타깃 컴파일과 메타데이터 컴파일에서 공통 코드가 쓰이는 방식",
)

part.compare(
    "44-05_archive",
    "라이브러리를 올리면 생기는 파일",
    [
        ("지금의 기본", "main", ["타깃마다 폴더가 하나씩", "이 예제는 17개"]),
        ("새 형식 .kar.xz (실험)", "plan", ["klib을 한 파일에 모아요", "이 예제는 9개"]),
    ],
    note="JVM의 jar는 새 형식에서도 따로 나와요.",
    desc="기본 게시 형식과 새 묶음 형식의 파일 수 비교",
)

part.rows(
    "44-99_map",
    "다섯 노트가 답한 질문",
    [
        ("44-01 왜", "규칙이 두 벌이면 언젠가 어긋나요", "shared"),
        ("44-02 어디에", "쓸 수 있는 가장 넓은 소스셋에", "main"),
        ("44-03 다를 때", "expect 함수나 인터페이스로", "plan"),
        ("44-04 빌려 쓸 때", "모든 타깃을 지원하면 공통에", "main"),
        ("44-05 무엇이 나와", "타깃마다 결과물, 공통의 안내문", "good"),
    ],
    note="공통에 둘 수 있는 만큼 두고, 나머지는 문 하나로 좁혀요.",
    desc="멀티플랫폼 개념 다섯 노트의 요약",
    left=170,
)

stand = Figure("모듈 셋을 이어 붙인 매대", height=316, desc="stand 모듈이 coupon과 printer 모듈을 공통 의존성으로 쓰고 세 플랫폼에서 도는 그림")
stand.box(24, 62, 200, 60, "coupon", "할인 규칙", "shared")
stand.box(24, 176, 200, 60, "printer", "won, 영수증 상자", "plan")
stand.box(300, 119, 150, 60, "stand", "팔고 마감해요", "main")
stand.box(526, 56, 170, 50, "JVM", "", "good")
stand.box(526, 124, 170, 50, "JS", "", "good")
stand.box(526, 192, 170, 50, "Wasm", "", "good")
stand.arrow(224, 92, 300, 138)
stand.arrow(224, 206, 300, 160)
for middle in (81, 149, 217):
    stand.arrow(450, 149, 526, middle)
stand.note("이어 붙이는 코드는 commonMain에만 있어요.")
part.save(stand, "44-99_stand")
