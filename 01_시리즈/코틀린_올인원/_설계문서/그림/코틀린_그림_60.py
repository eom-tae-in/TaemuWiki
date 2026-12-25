"""60 Compose Multiplatform의 그림이에요. 시리즈 폴더에서 python3 _설계문서/그림/코틀린_그림_60.py"""
from kotlin_figure import Figure, Part

part = Part("60_트랙_Compose_Multiplatform")

canvas = Figure("화면 코드는 하나, 그리는 곳은 넷", height=372, desc="공통 화면 함수 하나를 안드로이드, iOS, 데스크톱, 웹이 저마다의 화면에 그리는 그림")
canvas.box(230, 56, 260, 60, "@Composable 함수", "commonMain에 한 번만 적어요", "shared")
for left, name, draws, tone in (
    (24, "안드로이드", "구글의 Compose", "main"),
    (198, "iOS", "Skia로 그려요", "main"),
    (372, "데스크톱", "Skia로 그려요", "main"),
    (546, "웹 · 베타", "Skia로 그려요", "plan"),
):
    canvas.box(left, 206, 150, 60, name, draws, tone)
    canvas.arrow(360 + (left - 285) / 4, 116, left + 75, 206)
canvas.note("운영체제의 버튼을 빌리지 않아요. 버튼도 글자도 직접 그려요.")
part.save(canvas, "60-01_canvas")

part.compare(
    "60-01_origin",
    "같은 한 줄이 받아 오는 파일",
    [
        ("안드로이드에서", "main", ["androidx의 파일을 받아요", "젯브레인스 것은 껍데기 6KB"]),
        ("데스크톱에서", "shared", ["젯브레인스의 화면 코드", "Skia를 품은 43MB"]),
    ],
    note="적는 의존성은 같아요. Gradle이 타깃을 보고 골라요.",
    desc="안드로이드와 데스크톱에서 Compose 의존성이 가리키는 실제 파일",
)

part.chain(
    "60-01_release",
    "구글이 먼저, 젯브레인스가 뒤따라요",
    [
        ("Jetpack Compose", "안드로이드용", "main"),
        ("한 달에서 석 달", "다른 플랫폼에 맞춰요", "rest"),
        ("젯브레인스가 발표", "번호를 맞춰 내요", "shared"),
    ],
    note="새 기능 소개 글이 안드로이드 이야기인지 먼저 봐요.",
    desc="Jetpack Compose가 나온 뒤 Compose Multiplatform이 나오는 차례",
)

part.branch(
    "60-01_choose",
    "화면까지 함께 쓸까요?",
    "무엇이 더 중요한가요?",
    [
        ("화면도 함께", "빠르게 여러 곳에", "Compose Multiplatform", "good"),
        ("규칙만 함께", "플랫폼다운 화면", "화면은 SwiftUI로 따로", "main"),
        ("HTML로", "검색과 첫 화면 속도", "글이 많은 웹사이트", "plan"),
    ],
    note="앱 하나 안에서 섞어도 돼요. 화면마다 고를 수 있어요.",
    desc="화면을 함께 쓸지, 규칙만 함께 쓸지, HTML로 만들지 고르는 갈림길",
)

handoff = Figure("화면은 부탁만, 일은 앱이", height=300, desc="공유 화면이 함수를 받아 부르고 앱 모듈이 플랫폼 기능으로 그 함수를 채우는 그림")
handoff.box(24, 118, 220, 64, "OrderScreen(share)", "shared · 누르면 불러요", "shared", code=True)
for top, name, job in ((62, "데스크톱 앱", "클립보드에 복사해요"), (132, "웹 앱", "브라우저 알림창을 띄워요"), (202, "테스트", "목록에 담아 확인해요")):
    handoff.box(440, top, 256, 56, name, job, "good" if name == "테스트" else "main")
    handoff.arrow(440, top + 28, 244, 150)
part.save(handoff, "60-02_handoff")

part.rows(
    "60-02_entries",
    "앱마다 화면을 거는 못이 달라요",
    [
        ("안드로이드", "Activity의 setContent { }", "main"),
        ("iOS", "ComposeUIViewController { }", "main"),
        ("데스크톱", "application { Window { } }", "main"),
        ("웹", "ComposeViewport { }", "main"),
    ],
    note="중괄호 안은 넷이 같아요. 공유한 화면 함수를 불러요.",
    desc="플랫폼마다 Compose 화면을 시작하는 함수",
)

part.rows(
    "60-02_plugins",
    "플러그인 셋이 하는 일",
    [
        ("multiplatform", "타깃과 소스셋을 만들어요", "shared"),
        ("plugin.compose", "@Composable 함수를 바꿔 컴파일해요", "main"),
        ("org.jetbrains.compose", "리소스, 앱 묶음, 핫 리로드", "plan"),
    ],
    note="위의 둘은 코틀린과 같은 번호, 아래 하나는 자기 번호를 써요.",
    desc="공유 화면 모듈에 켜는 Gradle 플러그인 세 가지",
    left=210,
)

part.compare(
    "60-02_width",
    "같은 화면, 다른 너비",
    [
        ("360dp", "main", ["라떼", "모카", "녹차"]),
        ("900dp", "good", ["라떼      모카      녹차"]),
    ],
    note="기기 이름을 묻지 않고 지금 너비를 물어요.",
    desc="좁은 화면은 메뉴를 한 줄로, 넓은 화면은 세 칸으로 놓는 비교",
)

part.chain(
    "60-03_flow",
    "파일을 넣으면 이름이 생겨요",
    [
        ("cup.xml", "drawable 폴더에", "plan"),
        ("Res.drawable.cup", "빌드가 만들어요", "main"),
        ("painterResource", "화면에서 불러요", "shared"),
    ],
    note="파일을 지우면 이름도 없어져서 컴파일이 멈춰요.",
    desc="리소스 파일에서 접근 코드가 생기고 화면이 그것을 부르는 차례",
)

part.rows(
    "60-03_folders",
    "종류마다 폴더가 정해져 있어요",
    [
        ("values", "글. 언어마다 번역을 둬요", "shared"),
        ("drawable", "그림. PNG, WebP, 안드로이드 벡터 XML", "shared"),
        ("font", "글꼴. TTF와 OTF", "shared"),
        ("files", "그 밖의 파일. 이름 없이 경로로 읽어요", "bad"),
    ],
    note="files만 경로 글자로 읽어요. 틀리면 실행할 때 알게 돼요.",
    desc="composeResources 아래의 네 폴더와 담는 것",
)

part.rows(
    "60-03_pick",
    "꼬리표가 맞는 폴더를 골라요",
    [
        ("영어 기기", "values-en을 읽어요", "main"),
        ("프랑스어 기기", "values-fr이 없어서 values로 돌아가요", "good"),
        ("어두운 화면", "drawable-dark를 읽어요", "main"),
    ],
    note="꼬리표 없는 폴더가 마지막 그물이에요. 빠짐없이 채워요.",
    desc="기기의 언어와 테마에 따라 고르는 리소스 폴더",
)

part.compare(
    "60-03_hole",
    "번역 폴더에만 있는 글",
    [
        ("영어 기기", "good", ["values-en에 있어요", "Closed today"]),
        ("한국어 기기", "bad", ["values에 없어요", "앱이 멈춰요"]),
    ],
    note="컴파일은 통과해요. 이름은 어느 폴더에 있든 생겨요.",
    desc="기본 폴더에 없는 글이 다른 언어의 기기에서 앱을 멈추게 하는 비교",
)

part.chain(
    "60-04_stack",
    "지금 어느 화면인지는 목록 하나예요",
    [
        ("[목록]", "처음", "plain"),
        ("[목록, 라떼]", "라떼를 눌러 더해요", "main"),
        ("[목록]", "뒤로 가며 빼요", "good"),
    ],
    note="맨 끝의 것이 보여요. 화면을 바꾸는 명령은 따로 없어요.",
    desc="메뉴를 누르면 목록에 화면이 하나 더해지고 뒤로 가면 빠지는 차례",
)

part.rows(
    "60-04_keep",
    "무엇이 언제까지 남을까요",
    [
        ("remember", "다른 화면이 위에 덮이면 사라져요", "bad"),
        ("ViewModel", "뒤로 가서 목록에서 빠질 때 사라져요", "main"),
        ("rememberSaveable", "앱이 되살아날 때도 돌아와요", "good"),
    ],
    note="덮인 것과 빠진 것은 달라요. 덮인 화면은 돌아올 수 있어요.",
    desc="기억하는 방법 세 가지와 사라지는 때",
    left=200,
)

part.compare(
    "60-04_owner",
    "라떼를 두 잔으로 만들고 모카를 열면",
    [
        ("화면마다 따로", "good", ["모카 1잔", "모카의 ViewModel이에요"]),
        ("앱에 하나", "bad", ["모카 2잔", "라떼의 것을 이어 써요"]),
    ],
    note="ViewModel의 주인을 화면으로 정해 주는 한 줄이 있어요.",
    desc="ViewModel의 주인이 화면일 때와 앱일 때의 차이",
)

part.rows(
    "60-04_states",
    "수명 주기는 세 칸이면 돼요",
    [
        ("RESUMED", "앞에 있고 누를 수 있어요", "good"),
        ("STARTED", "보이지만 다른 창이 앞에 있어요", "main"),
        ("CREATED", "보이지 않아요. 창을 최소화했어요", "rest"),
    ],
    note="서버를 계속 묻는 일은 보이는 동안에만 해요.",
    desc="화면의 수명 주기 상태 세 가지",
)

part.rows(
    "60-05_wrappers",
    "감싸는 함수는 이름만 달라요",
    [
        ("안드로이드", "AndroidView에 View를 담아요", "main"),
        ("iOS", "UIKitView에 UIView를 담아요", "main"),
        ("데스크톱", "SwingPanel에 Swing 부품을 담아요", "main"),
        ("웹", "HtmlElementView에 HTML 요소를 담아요", "main"),
    ],
    note="넷 다 factory로 한 번 만들고 update로 값을 넣어요.",
    desc="Compose 화면 안에 플랫폼 부품을 넣는 함수 네 가지",
)

calls = Figure("만들기는 한 번, 고치기는 여러 번", height=270, desc="상태가 바뀔 때마다 factory는 한 번만 불리고 update는 매번 불리는 그림")
calls.box(24, 74, 150, 60, "3잔", "처음 그려요", "plain")
calls.box(24, 170, 150, 60, "2잔", "주문했어요", "plain")
calls.box(272, 74, 170, 60, "factory", "부품을 만들어요", "main", code=True)
calls.box(530, 74, 166, 60, "update", "3잔을 넣어요", "good", code=True)
calls.box(530, 170, 166, 60, "update", "2잔을 넣어요", "good", code=True)
calls.arrow(174, 104, 272, 104)
calls.arrow(442, 104, 530, 104)
calls.arrow(174, 200, 530, 200)
part.save(calls, "60-05_calls")

part.compare(
    "60-05_layer",
    "겹쳐 놓으면 누가 위일까요",
    [
        ("Compose끼리", "good", ["나중에 그린 것이 위예요", "메뉴가 글을 덮어요"]),
        ("플랫폼 부품과", "bad", ["부품이 늘 위예요", "메뉴가 부품에 가려요"]),
    ],
    note="데스크톱과 웹 이야기예요. 부품 위에는 아무것도 겹치지 않게 놓아요.",
    desc="데스크톱과 웹에서 플랫폼 부품이 Compose보다 위에 그려지는 비교",
)

part.compare(
    "60-05_ways",
    "들이는 길과 들어가는 길",
    [
        ("Compose 앱에 부품을", "main", ["SwingPanel, UIKitView", "지도, 카메라, 웹 문서"]),
        ("옛 앱에 Compose를", "shared", ["ComposePanel, ComposeView", "화면을 하나씩 옮길 때"]),
    ],
    note="새 앱은 왼쪽, 이미 있는 앱은 오른쪽부터 시작해요.",
    desc="Compose 안에 플랫폼 부품을 넣는 길과 플랫폼 앱 안에 Compose를 넣는 길",
)

layers = Figure("브라우저 탭 안의 세 겹", height=300, desc="Compose 웹 앱의 페이지에 캔버스와 낭독기용 요소, HTML 부품이 겹쳐 있는 그림")
for top, name, job, tone in (
    (62, "iframe", "우리가 끼워 넣은 HTML 부품", "plan"),
    (120, "canvas", "눈에 보이는 화면 전부. 글도 그림이에요", "main"),
    (178, "div role=button", "화면 낭독기만 읽는 보이지 않는 단추", "good"),
):
    layers.box(24, top, 220, 46, name, "", tone, code=True)
    layers.text(264, top + 28, job, 15)
layers.note("페이지 소스에는 script 한 줄뿐이에요. 글은 실행한 뒤에 생겨요.")
part.save(layers, "60-06_layers")

weight = Figure("처음 열 때 받는 것", height=290, desc="압축한 크기로 skiko 2964KB, 우리 코드 736KB, 시작 스크립트 101KB를 견준 막대")
for top, name, size, tone in ((62, "그리는 엔진", 2964, "rest"), (118, "우리 코드", 736, "main"), (174, "시작 스크립트", 101, "good")):
    weight.text(24, top + 27, name, 15, bold=True)
    width = 400 * size / 2964
    weight.box(150, top, width, 42, "", "", tone)
    weight.text(150 + width + 12, top + 27, f"{size:,}KB", 15)
weight.note("화면이 하나뿐이어도 엔진은 통째로 받아요. 압축한 크기예요.")
part.save(weight, "60-06_weight")

part.chain(
    "60-06_first",
    "첫 화면이 나오기까지",
    [
        ("webApp.js", "가장 먼저", "plain"),
        (".wasm 둘", "엔진과 우리 코드", "main"),
        ("그림과 글", "화면이 부를 때", "shared"),
        ("한글 글꼴", "글자를 만난 뒤", "bad"),
    ],
    note="뒤의 둘은 화면이 뜬 다음에 와요. 그동안 빈칸이 보여요.",
    desc="웹 앱이 파일을 내려받는 차례",
)

part.compare(
    "60-06_fit",
    "어떤 웹에 어울릴까요",
    [
        ("어울려요", "good", ["로그인해서 쓰는 관리 화면", "그림판, 편집기, 상황판", "휴대폰 앱의 웹 판"]),
        ("다른 길로", "bad", ["검색으로 들어오는 글", "한 번 보고 나가는 소개 화면", "느린 회선의 첫 방문"]),
    ],
    note="오래 켜 두고 쓰는 앱이면 처음 받는 값을 갚아요.",
    desc="Compose 웹이 어울리는 앱과 어울리지 않는 페이지",
)

part.chain(
    "60-07_pack",
    "자바까지 함께 넣어 줘요",
    [
        ("jar 묶음", "코드와 라이브러리", "main"),
        ("필요한 자바만", "jlink가 골라요", "plan"),
        ("앱 폴더", "눌러서 켜져요", "shared"),
        ("설치 파일", "dmg, msi, deb", "good"),
    ],
    note="받는 사람은 자바를 몰라도 돼요. 대신 앱이 100MB쯤이에요.",
    desc="jar와 자바 실행 환경을 앱 폴더로 묶고 설치 파일로 만드는 차례",
)

part.compare(
    "60-07_module",
    "내 컴퓨터에서는 됐는데요",
    [
        ("run으로 켜면", "good", ["설치된 자바를 다 써요", "java.net.http가 있어요"]),
        ("묶어서 켜면", "bad", ["골라 넣은 자바만 있어요", "NoClassDefFoundError"]),
    ],
    note="배포하기 전에 runDistributable로 한 번 켜 봐요.",
    desc="개발할 때와 묶은 뒤에 쓸 수 있는 자바 모듈의 차이",
)

part.rows(
    "60-07_os",
    "그 운영체제에서만 만들 수 있어요",
    [
        ("맥", "dmg, pkg. 서명과 공증이 필요해요", "main"),
        ("윈도우", "msi, exe. 업데이트하려면 upgradeUuid를 정해요", "main"),
        ("리눅스", "deb, rpm", "main"),
    ],
    note="맥에서 msi를 만들 수 없어요. 빌드 서버를 셋 준비해요.",
    desc="운영체제마다 만들 수 있는 설치 파일",
)

part.rows(
    "60-07_startup",
    "자주 쓰는 클래스를 미리 읽어 둬요",
    [
        ("그대로", "켤 때마다 0.8초쯤", "bad"),
        ("AppCDS 첫 실행", "기록을 남기느라 1초쯤", "plan"),
        ("AppCDS 다음부터", "0.45초쯤, 대신 43MB가 늘어요", "good"),
    ],
    note="예제의 창이 첫 그림을 그릴 때까지 M1 맥에서 잰 값이에요.",
    desc="AppCDS를 켜기 전과 켠 뒤의 시작 시간 비교",
)

part.rows(
    "60-08_ways",
    "고친 화면을 보는 세 가지 길",
    [
        ("미리보기", "화면 한 조각을 예시 값으로", "main"),
        ("Hot Reload", "켜 둔 앱을 그 상태 그대로", "good"),
        ("다시 실행", "처음부터 눌러서 거기까지", "bad"),
    ],
    note="모양은 미리보기로, 움직임은 Hot Reload로 봐요.",
    desc="미리보기, Hot Reload, 다시 실행의 쓰임을 비교",
)

part.chain(
    "60-08_swap",
    "앱을 끄지 않고 갈아 끼워요",
    [
        ("저장", "글 한 줄을 고침", "main"),
        ("컴파일", "바뀐 파일만", "plan"),
        ("교체", "실행 중인 클래스", "shared"),
        ("다시 그림", "바뀐 함수의 자리만", "good"),
    ],
    note="컴파일이 실패하면 앱은 옛 모습으로 계속 돌아요.",
    desc="저장한 코드가 실행 중인 앱에 반영되는 차례",
)

part.rows(
    "60-08_keep",
    "3잔은 어떻게 됐을까요",
    [
        ("Label의 글", "3잔 그대로, 글만 바뀌어요", "good"),
        ("최상위 값 shop", "3잔 그대로, 값이 바뀌어요", "good"),
        ("효과 속의 코드", "아무 일도 없어요", "now"),
        ("Board의 몸통", "상태를 새로 만들어요", "bad"),
    ],
    note="상태를 든 함수를 고치면 그 상태가 처음으로 돌아가요.",
    desc="고친 자리에 따라 상태가 남는지 비교",
)

part.compare(
    "60-08_setup",
    "둘은 필요한 것이 달라요",
    [
        ("미리보기", "main", ["안드로이드 타깃", "IntelliJ나 Android Studio"]),
        ("Hot Reload", "good", ["데스크톱 타깃", "JetBrains Runtime"]),
    ],
    note="휴대폰 앱만 만들어도 데스크톱 타깃을 하나 두면 편해요.",
    desc="미리보기와 Hot Reload에 필요한 타깃과 도구",
)
