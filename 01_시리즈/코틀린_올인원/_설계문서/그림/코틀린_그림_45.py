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

slip = Figure("판단이 두 벌이면 1원이 어긋나요", height=300, desc="682.5원을 JVM과 웹의 actual이 따로 반올림해 다른 값이 되는 그림")
slip.box(24, 116, 160, 60, "682.5", "4,550원의 15%", "shared")
for top, name, rule, result, tone in (
    (64, "JVM의 actual", "가까운 짝수로", "682원", "good"),
    (164, "웹의 actual", "0.5는 올려서", "683원", "bad"),
):
    slip.box(270, top, 190, 60, name, rule, "main")
    slip.box(546, top, 150, 60, result, "", tone)
    slip.arrow(184, 146, 270, top + 30)
    slip.arrow(460, top + 30, 546, top + 30)
slip.note("둘 다 틀린 코드가 아니에요. 규칙을 정한 사람이 없을 뿐이에요.")
part.save(slip, "45-06_slip")

part.compare(
    "45-06_move",
    "판단은 위로, 꾸미기만 아래로",
    [
        ("고치기 전의 actual", "bad", ["곱하고", "반올림하고", "쉼표를 찍어요"]),
        ("고친 뒤의 actual", "good", ["쉼표만 찍어요", "곱하기와 버림은 공통"]),
    ],
    note="actual에 남은 것은 틀려도 돈이 바뀌지 않아요.",
    desc="actual이 하던 계산을 공통으로 올리기 전과 뒤의 비교",
)

part.rows(
    "45-06_expects",
    "expect 다섯은 어디로 갔을까요?",
    [
        ("today", "공통 라이브러리에 이미 있어요", "good"),
        ("orderNumber", "표준 라이브러리에 이미 있어요", "good"),
        ("toast", "보여 줄 말을 돌려주고 화면이 띄워요", "main"),
        ("saveDraft", "인터페이스로 받아요", "main"),
        ("AppContext", "쓰는 곳이 없어져서 사라졌어요", "rest"),
    ],
    note="타깃을 더할 때 채울 것이 다섯에서 하나로 줄어요.",
    desc="expect 선언 다섯을 없애는 길",
    left=160,
)

part.branch(
    "45-06_where",
    "이상한 증상, 어디부터 볼까요?",
    "언제 드러났나요?",
    [
        ("소스셋과 의존성", "타깃을 더하니 안 돼요", "컴파일 오류의 for를 봐요", "plan"),
        ("actual의 판단", "한 곳만 답이 달라요", "공통으로 올려요", "bad"),
        ("바깥과의 경계", "실패할 때만 달라요", "오류를 바꿔요", "main"),
    ],
    note="증상이 나온 플랫폼이 아니라 갈라진 자리를 찾아요.",
    desc="멀티플랫폼 증상 세 가지와 살펴볼 자리",
)

one = Figure("적는 좌표는 하나, 받는 파일은 제 것만", height=372, desc="앱이 stamps 좌표 하나를 적으면 대표 게시물의 안내를 따라 타깃마다 다른 파일을 받는 그림")
one.box(24, 146, 170, 60, "stamps:1.0.0", "앱이 적은 것", "shared")
one.box(262, 146, 170, 60, "대표 게시물", "어디로 갈지 적혀 있어요", "plan")
one.arrow(194, 176, 262, 176)
for top, name, file in ((56, "stamps-jvm", "JVM 앱은 .jar"), (146, "stamps-js", "JS 앱은 .klib"), (236, "stamps-wasm-js", "Wasm 앱은 .klib")):
    one.box(516, top, 180, 60, name, file, "main")
    one.arrow(432, 176, 516, top + 30)
one.note("앱은 뒤쪽 이름을 몰라도 돼요. Gradle이 안내를 읽어요.")
part.save(one, "45-05_one-name")

part.rows(
    "45-05_files",
    "대표 게시물에는 무엇이 들었을까요?",
    [
        (".module", "타깃마다 어느 게시물로 갈지", "plan"),
        (".jar", "공통 코드에서 부를 수 있는 것의 목록", "shared"),
        (".pom", "Maven을 위한 소개", "rest"),
        ("sources.jar", "IDE가 보여 줄 소스", "rest"),
    ],
    note="실행할 코드는 여기에 없어요.",
    desc="대표 게시물의 파일 네 가지와 하는 일",
    left=150,
)

part.compare(
    "45-05_older",
    "2.5.0으로 만든 것을 2.4.21이 받으면?",
    [
        ("JVM의 .jar", "good", ["컴파일돼요", "다음 버전 하나까지 읽어요"]),
        ("JS의 .klib", "bad", ["읽지 않고 건너뛰어요", "이름을 모른다고 해요"]),
    ],
    note="웹 손님은 라이브러리만큼 새 코틀린을 써야 해요.",
    desc="새 버전으로 만든 라이브러리를 옛 컴파일러가 받을 때 JVM과 JS의 차이",
)

part.branch(
    "45-05_targets",
    "어느 타깃을 넣을까요?",
    "그 타깃에서 테스트를 돌릴 수 있나요?",
    [
        ("넣어요", "돌릴 수 있어요", "한번 넣으면 계속 책임져요", "good"),
        ("다음으로 미뤄요", "아직 없어요", "더하기는 쉬워요", "rest"),
    ],
    note="타깃을 빼면 그 타깃의 손님은 새 판을 받지 못해요.",
    desc="라이브러리에 타깃을 넣을지 미룰지 고르는 갈림길",
)

house = Figure("시작점은 끝에, 함께 쓰는 것은 가운데에", height=372, desc="서버와 앱 모듈이 core와 shared 모듈에 기대는 방향을 그린 그림")
house.box(270, 56, 180, 56, "core", "서버와 앱이 함께 쓰는 규칙", "shared")
house.box(400, 146, 180, 56, "shared", "앱끼리 함께 쓰는 코드", "shared")
house.box(24, 236, 150, 56, "server", "서버의 main", "main")
for left, name, job in ((226, "androidApp", "Activity"), (386, "desktopApp", "데스크톱의 main"), (546, "webApp", "웹의 main")):
    house.box(left, 236, 150, 56, name, job, "main")
    house.arrow(left + 75, 236, 490 + (left - 386) / 4, 202)
house.arrow(99, 236, 290, 112)
house.arrow(470, 146, 400, 112)
house.note("화살표는 기대는 쪽에서 나가요. 시작점에 기대는 모듈은 없어요.")
part.save(house, "45-01_modules")

part.compare(
    "45-01_weight",
    "실행할 때 따라가는 파일",
    [
        ("server", "main", ["jar 20개", "약 10.5MB"]),
        ("desktopApp", "good", ["jar 4개", "약 1.8MB"]),
    ],
    note="한 모듈이었다면 데스크톱 앱도 서버 라이브러리를 데려가요.",
    desc="서버와 데스크톱 앱의 실행 클래스패스 크기 비교",
)

part.rows(
    "45-01_plugins",
    "모듈마다 켜는 플러그인이 달라요",
    [
        ("shared, core", "multiplatform", "shared"),
        ("+ 안드로이드", "안드로이드 라이브러리용을 하나 더", "shared"),
        ("androidApp", "com.android.application", "main"),
        ("desktopApp", "jvm", "main"),
        ("webApp", "multiplatform", "main"),
    ],
    note="멀티플랫폼과 안드로이드 앱은 한 모듈에 못 켜요.",
    desc="공유 모듈과 앱 모듈마다 켜는 Gradle 플러그인",
    left=170,
)

part.branch(
    "45-01_split",
    "공유 모듈을 몇 개로 나눌까요?",
    "누가 함께 쓰나요?",
    [
        ("shared 하나", "앱끼리만", "화면까지 공유해요", "good"),
        ("Logic과 UI로", "화면은 따로", "SwiftUI 앱이 있어요", "main"),
        ("core를 더해요", "서버도 함께", "모델과 검사 규칙", "plan"),
    ],
    note="하나로 시작하고, 받는 쪽이 필요 없는 것을 받게 되면 나눠요.",
    desc="공유 모듈을 하나로 둘지 나눌지 고르는 갈림길",
)

# 45-03
part.chain(
    "45-03_flow",
    "주문 하나가 화면에 뜨기까지",
    [
        ("버튼", "Swift가 눌러요", "plan"),
        ("board.add", "코틀린이 고쳐요", "shared"),
        ("orders", "새 목록을 흘려요", "shared"),
        ("화면", "Swift가 다시 그려요", "plan"),
    ],
    note="값은 한 방향으로만 돌아요. 화면은 목록을 직접 고치지 않아요.",
    desc="SwiftUI 버튼이 코틀린 상태를 고치고 StateFlow가 화면으로 돌아오는 순서",
)

part.branch(
    "45-03_roads",
    "코틀린을 아이폰 앱에 어떻게 넣을까요?",
    "아이폰 개발자가 코틀린도 고치나요?",
    [
        ("함께 고쳐요", "직접 연동", "Xcode가 Gradle을 불러요", "good"),
        ("Swift 패키지로 나눠요", "로컬 패키지", "같은 저장소 안에서", "main"),
        ("받기만 해요", "XCFramework 배포", "도구를 안 깔아도 돼요", "plan"),
    ],
    note="처음이라면 왼쪽부터요. 새 프로젝트를 만들면 이미 왼쪽이에요.",
    desc="팀이 일하는 방식에 따라 직접 연동, 로컬 Swift 패키지, XCFramework 배포를 고르는 갈래",
)

part.chain(
    "45-03_build",
    "Xcode의 실행 버튼을 누르면",
    [
        ("Run Script", "맨 먼저 돌아요", "plan"),
        ("Gradle", "코틀린을 빌드", "shared"),
        ("Cafe 모듈", "Swift가 볼 이름", "good"),
        ("Swift 빌드", "import Cafe", "plan"),
    ],
    note="Run Script가 Swift 빌드보다 뒤에 있으면 Cafe를 못 찾아요.",
    desc="Xcode 빌드가 Gradle을 부르고 Swift를 컴파일해 앱을 만드는 순서",
)

part.timeline(
    "45-03_leave",
    "화면을 닫으면 받는 일도 멈춰요",
    [
        ("코틀린", [(0, None, "라떼", "shared"), (100, None, "모카", "shared"), (200, None, "케이크", "shared")]),
        ("화면", [(0, 200, "받아서 그려요", "good")]),
    ],
    end=300,
    note="케이크는 화면에 오지 않았어요. 코틀린의 목록에는 있어요.",
    desc="화면이 닫힌 뒤에도 코틀린 상태는 바뀌지만 화면은 더 받지 않는 시간 그림",
    step=100,
)

part.rows(
    "45-03_split",
    "어디까지 코틀린이고 어디부터 Swift인가요?",
    [
        ("규칙과 상태", "코틀린. 두 앱에서 같아야 해요", "shared"),
        ("통신과 저장", "코틀린. 재료만 플랫폼이 건네요", "shared"),
        ("화면", "SwiftUI. 아이폰다운 손맛", "plan"),
        ("알림, 카메라, 결제", "Swift. 애플의 새 기능이 먼저 와요", "plan"),
    ],
    note="Compose Multiplatform을 쓰면 셋째 줄도 코틀린으로 옮길 수 있어요.",
    desc="코틀린과 Swift가 나눠 맡는 일",
    left=180,
)

# 45-99
part.rows(
    "45-99_map",
    "여섯 편을 한 장에",
    [
        ("프로젝트", "앱마다 시작점 하나, 공유는 한 모듈", "main"),
        ("무엇을 나눌까", "판단은 공통, 재료는 플랫폼", "shared"),
        ("아이폰", "Xcode가 Gradle을 부르고 상태를 받아요", "plan"),
        ("테스트", "한 번 적고 타깃마다 돌려요", "good"),
        ("게시", "파일은 여럿, 좌표는 하나", "main"),
        ("함정", "갈라지는 자리를 줄여요", "bad"),
    ],
    note="여섯 편이 모두 같은 말을 해요. 갈라지는 자리는 적게, 판단은 한 곳에.",
    desc="45 파트 여섯 노트의 요점",
    left=150,
)

line = Figure("시계만 건네받고, 늦었는지는 한 곳에서 정해요", height=330, desc="JVM 프로그램과 Swift 프로그램이 시계를 건네고 공통 Line이 늦은 번호를 정하는 그림")
line.box(24, 74, 190, 62, "JVM 프로그램", "LocalTime으로 만든 분", "main")
line.box(24, 180, 190, 62, "Swift 프로그램", "Int32 변수의 분", "plan")
line.box(290, 118, 180, 78, "Line", "10분이면 늦은 거예요", "shared")
line.box(546, 118, 150, 78, "늦은 번호 [1]", "두 곳에서 같아요", "good")
line.arrow(214, 105, 290, 142)
line.arrow(214, 211, 290, 172)
line.arrow(470, 157, 546, 157)
line.note("규칙을 바꾸면 두 앱이 함께 바뀌어요.")
part.save(line, "45-99_line")
