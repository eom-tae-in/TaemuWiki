"""45 멀티플랫폼 실전의 그림이에요. 시리즈 폴더에서 python3 _설계문서/그림/코틀린_그림_45.py"""
from kotlin_figure import Figure, Part

part = Part("45_멀티플랫폼_실전")

one_test = Figure("테스트는 한 벌, 돌리는 곳은 타깃마다", height=366, desc="공통 테스트 하나가 JVM, JS, Wasm에서 따로 돌고 JS에서만 실패하는 그림")
one_test.box(24, 134, 176, 66, "공통 테스트", "10.0% 적립", "shared")
for top, name, runner, result, tone in (
    (58, "JVM", "JUnit이 돌려요", "통과", "good"),
    (139, "JS", "Mocha가 돌려요", "실패 · 10% 적립", "bad"),
    (220, "Wasm", "Node.js가 돌려요", "통과", "good"),
):
    one_test.box(280, top, 170, 56, name, runner, "main")
    one_test.box(536, top, 160, 56, result, "", tone)
    one_test.arrow(200, 167, 280, top + 28)
    one_test.arrow(450, top + 28, 536, top + 28)
one_test.note("한 곳에서만 돌리면 다른 타깃의 버그가 남아요.")
part.save(one_test, "45-04_one-test")

part.rows(
    "45-04_where",
    "테스트를 어디에 적을까요?",
    [
        ("commonTest", "공통 코드의 규칙. 켜 둔 타깃 모두에서 돌아요", "shared"),
        ("jvmTest", "파일, 데이터베이스처럼 JVM에만 있는 구현", "main"),
        ("jsTest · wasmJsTest", "브라우저나 Node.js에만 있는 구현", "main"),
        ("iosTest", "아이폰에만 있는 구현. 맥에서 돌려요", "main"),
    ],
    note="공통에 적을 수 있으면 공통에 적어요. 한 번 적고 여러 번 확인해요.",
    desc="테스트 소스셋 네 가지와 거기에 적을 것",
    left=190,
)

part.compare(
    "45-04_contract",
    "약속은 한 번 적고, 구현마다 물려받아요",
    [
        ("commonTest", "shared", ["PointStoreContract", "처음에는 0이에요", "더한 만큼 늘어요"]),
        ("물려받은 테스트", "main", ["MemoryPointStoreTest", "FilePointStoreTest", "여는 법만 적어요"]),
    ],
    note="구현이 하나 늘면 여는 법만 적은 클래스를 더하면 돼요.",
    desc="공통 추상 테스트 클래스와 그것을 물려받는 구현별 테스트",
)

part.chain(
    "45-04_lost",
    "웹에서 결과를 돌려주지 않으면",
    [
        ("runTest", "Promise를 만듦", "main"),
        ("함수가 끝나요", "버리고 나가요", "rest"),
        ("통과로 적혀요", "확인하기 전에", "bad"),
        ("나중에 실패해요", "듣는 이가 없어요", "bad"),
    ],
    note="= runTest { }로 적으면 실행기가 끝까지 기다려요.",
    desc="runTest의 결과를 돌려주지 않아 실패가 사라지는 네 단계",
    height=70,
)

part.rows(
    "45-04_computers",
    "어느 컴퓨터에서 돌릴 수 있을까요?",
    [
        ("어디서나", "JVM, JS, Wasm, 안드로이드 로컬 테스트", "good"),
        ("맥에서만", "iOS 시뮬레이터, macOS", "plan"),
        ("그 운영체제에서만", "리눅스는 리눅스에서, 윈도우는 윈도우에서", "plan"),
    ],
    note="돌릴 수 없는 타깃은 건너뛰어요. 통과한 것이 아니에요.",
    desc="타깃별로 테스트를 돌릴 수 있는 컴퓨터",
    left=170,
)


parts = Figure("공통이 정하고, 플랫폼은 셋만 건네요", height=364, desc="공통 코드 MenuShop이 가운데 있고 플랫폼이 통신 엔진, 저장하는 곳, 시계를 건네는 그림")
parts.panel(24, 56, 672, 106, "공통 코드", "shared")
for left, name, job in ((40, "MenuApi", "받아서 읽어요"), (260, "MenuShop", "언제 저장분을 쓸지"), (480, "label", "글자로 적어요")):
    parts.box(left, 98, 200, 50, name, job, "shared")
for left, name, job in ((40, "통신 엔진", "CIO · Js · Darwin"), (260, "저장하는 곳", "파일 · 메모리 · DB"), (480, "시간대", "지금 이곳")):
    parts.box(left, 220, 200, 56, name, job, "main")
    parts.arrow(left + 100, 220, left + 100, 162)
parts.note("플랫폼 코드에는 판단이 없어요. 무엇을 쓸지만 골라요.")
part.save(parts, "45-02_parts")

part.rows(
    "45-02_by-job",
    "일마다 무엇이 공통이고 무엇이 남을까요?",
    [
        ("통신", "Ktor 클라이언트. 엔진만 골라요", "main"),
        ("JSON", "kotlinx.serialization. 남는 것이 없어요", "good"),
        ("날짜", "kotlinx-datetime. 시간대 목록이 달라요", "main"),
        ("저장", "드라이버와 파일 위치가 남아요", "plan"),
        ("의존성 주입", "생성자로 받고, 잇는 곳만 남아요", "plan"),
    ],
    note="남는 것이 적은 일부터 옮겨요.",
    desc="통신, JSON, 날짜, 저장, 의존성 주입에서 공통인 것과 플랫폼에 남는 것",
    left=150,
)

part.compare(
    "45-02_failure",
    "서버가 꺼졌을 때 던지는 것이 달라요",
    [
        ("JVM의 CIO 엔진", "main", ["ConnectException", "Exception이에요"]),
        ("웹의 Js 엔진", "bad", ["Error", "Exception이 아니에요"]),
    ],
    note="catch (e: Exception)은 웹의 이 실패를 잡지 못해요.",
    desc="서버에 닿지 못했을 때 JVM 엔진과 웹 엔진이 던지는 예외의 종류 비교",
)

part.branch(
    "45-02_choose",
    "이 코드, 공통으로 옮길까요?",
    "두 플랫폼에서 답이 같아야 하나요?",
    [
        ("공통으로", "같아야 해요", "규칙, 데이터의 모양, 통신", "good"),
        ("그대로 두기", "달라도 돼요", "화면 전환, 권한, 알림", "rest"),
    ],
    note="똑같이 생긴 코드가 아니라 똑같아야 하는 코드를 옮겨요.",
    desc="공통으로 옮길 코드와 플랫폼에 남길 코드를 고르는 갈림길",
)
