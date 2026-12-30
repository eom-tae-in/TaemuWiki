"""43 Kotlin/Native의 그림이에요. 시리즈 폴더에서 python3 _설계문서/그림/코틀린_그림_43.py"""
from kotlin_figure import Figure, Part

part = Part("43_Kotlin_Native")

# 43-01
part.compare(
    "43-01_inside",
    "켜려면 무엇이 있어야 하나요?",
    [
        ("JVM으로 만들면", "main", ["hello.jar 2KB", "표준 라이브러리 1.9MB", "그리고 자바가 깔려 있어야 해요"]),
        ("네이티브로 만들면", "good", ["hello.kexe 539KB", "이 파일 하나면 켜져요", "대신 이 맥과 같은 컴퓨터에서만"]),
    ],
    note="오른쪽은 짐을 다 싸 들고 다녀요. 어디서 돌지는 만들 때 정해요.",
    desc="JVM으로 만든 프로그램과 네이티브 실행 파일이 켜질 때 필요한 것의 비교",
)

part.chain(
    "43-01_pipeline",
    "소스가 기계어가 되기까지",
    [
        ("Main.kt", "내가 쓴 코드", "main"),
        ("klib", "코틀린의 중간 표현", "shared"),
        ("LLVM", "줄이고 기계어로", "plan"),
        ("hello.kexe", "실행 파일", "good"),
    ],
    note="klib까지는 다른 플랫폼과 닮았고, LLVM부터가 네이티브만의 길이에요.",
    desc="코틀린 소스가 klib과 LLVM을 거쳐 실행 파일이 되는 순서",
)

part.rows(
    "43-01_contents",
    "실행 파일 안에 든 것과 빌려 쓰는 것",
    [
        ("내 코드", "main과 Menu, total", "main"),
        ("표준 라이브러리", "println처럼 실제로 쓴 부분만", "shared"),
        ("런타임", "가비지 컬렉션, 예외, 스레드 관리", "plan"),
        ("맥에서 빌리는 것", "libSystem, Foundation. 맥마다 이미 있어요", "rest"),
    ],
    note="위의 셋이 파일 하나에 들어 있어요. 넷째는 운영체제의 것이에요.",
    desc="네이티브 실행 파일에 든 내 코드, 표준 라이브러리, 런타임과 운영체제에서 빌리는 라이브러리",
)

part.rows(
    "43-01_startup",
    "한 줄을 찍고 끝나기까지",
    [
        ("네이티브", "8ms, 메모리 6MB", "good"),
        ("Node.js만 켜기", "48ms, 메모리 44MB", "rest"),
        ("JVM", "86ms, 메모리 46MB", "main"),
    ],
    note="Apple M1에서 21번씩 재고 가운데 값을 골랐어요. 켜지는 시간만의 이야기예요.",
    desc="네이티브, Node.js, JVM에서 한 줄을 찍고 끝나는 시간과 메모리의 비교",
)

part.branch(
    "43-01_when",
    "네이티브가 답인가요?",
    "어디서 도나요?",
    [
        ("아이폰, 애플 워치", "네이티브", "JVM을 못 올려요", "good"),
        ("터미널 도구, 작은 기기", "네이티브", "파일 하나로 건네요", "good"),
        ("서버", "JVM 먼저", "라이브러리와 도구가 많아요", "main"),
    ],
    note="서버를 빨리 켜고 싶은 것뿐이라면 GraalVM 네이티브 이미지도 있어요.",
    desc="도는 곳에 따라 네이티브와 JVM을 고르는 갈래",
)

# 43-02
part.compare(
    "43-02_name",
    "linuxArm64는 두 낱말이에요",
    [
        ("linux: 운영체제", "main", ["파일을 여는 방법", "화면에 쓰는 방법", "실행 파일의 모양"]),
        ("Arm64: CPU", "plan", ["알아듣는 기계어", "x64와는 말이 달라요"]),
    ],
    note="둘 다 맞아야 켜져요. 그래서 타깃 하나에 파일이 하나씩 나와요.",
    desc="타깃 이름이 운영체제와 CPU의 두 부분으로 이루어진 모습",
)

part.rows(
    "43-02_tiers",
    "JetBrains가 어디까지 확인해 주나요?",
    [
        ("1 등급", "빌드하고 돌려 보는 검사를 늘 해요. 맥, 아이폰", "good"),
        ("2 등급", "빌드는 늘 검사, 돌려 보기는 아닐 수도. 리눅스", "shared"),
        ("3 등급", "검사를 약속하지 않아요. 윈도우", "now"),
        ("없어질 것", "인텔 맥, 안드로이드 NDK", "bad"),
    ],
    note="등급은 코틀린 쪽의 약속이에요. 내 앱의 테스트는 등급과 상관없이 돌려요.",
    desc="Kotlin/Native 타깃의 지원 등급과 예",
    left=120,
)

part.rows(
    "43-02_hosts",
    "이 컴퓨터에서 무엇까지 만들 수 있나요?",
    [
        ("애플 실리콘 맥", "전부. 애플 것은 Xcode도 있어야 해요", "good"),
        ("리눅스 x64", "애플 것만 빼고 전부", "shared"),
        ("윈도우 x64", "애플 것만 빼고 전부", "shared"),
        ("인텔 맥", "2.5.0부터 못 써요", "bad"),
    ],
    note="아이폰 앱을 만들려면 결국 맥이 한 대 있어야 해요.",
    desc="컴파일러를 돌리는 컴퓨터마다 만들 수 있는 최종 파일의 범위",
    left=150,
)

tree = Figure("가까운 것끼리 폴더를 나눠 써요", height=310, desc="commonMain 아래 nativeMain, 그 아래 appleMain, linuxMain, mingwMain이 있고 appleMain 아래 iosMain과 macosMain이 있는 소스셋 그림")
tree.box(270, 56, 180, 44, "nativeMain", "네이티브 모두", "shared")
tree.box(60, 146, 180, 44, "appleMain", "Foundation", "main")
tree.box(280, 146, 170, 44, "linuxMain", "리눅스", "plan")
tree.box(490, 146, 170, 44, "mingwMain", "윈도우", "plan")
tree.box(24, 236, 130, 40, "iosMain", "", "main")
tree.box(170, 236, 130, 40, "macosMain", "", "main")
tree.arrow(320, 100, 170, 146)
tree.arrow(360, 100, 365, 146)
tree.arrow(400, 100, 560, 146)
tree.arrow(130, 190, 95, 236)
tree.arrow(170, 190, 225, 236)
part.save(tree, "43-02_source-sets")

part.branch(
    "43-02_choose",
    "어느 타깃부터 켤까요?",
    "누구에게 주나요?",
    [
        ("아이폰 앱", "iosArm64", "시뮬레이터용도 함께", "good"),
        ("리눅스 서버의 도구", "linuxX64", "CI에서 돌려 봐요", "shared"),
        ("맥을 쓰는 동료", "macosArm64", "내 맥에서 바로 돌아요", "main"),
    ],
    note="쓰지 않을 타깃은 켜지 않아요. 하나마다 빌드 시간이 늘어요.",
    desc="받는 사람에 따라 iosArm64, linuxX64, macosArm64를 고르는 갈래",
)

# 43-03
reach = Figure("닿을 수 있으면 남고, 못 닿으면 치워요", height=300, desc="전역 목록에서 닿는 화면과 주문은 남고 아무도 가리키지 않는 화면과 주문은 치워지는 그림")
reach.box(24, 70, 160, 48, "OrderFeed", "전역 목록", "plan")
reach.box(264, 70, 180, 48, "Screen", "등록을 안 푼 화면", "bad")
reach.box(524, 70, 172, 48, "주문 1,000개", "딸려서 남아요", "bad")
reach.arrow(184, 94, 264, 94, "가리켜요")
reach.arrow(444, 94, 524, 94)
reach.box(264, 170, 180, 48, "Screen", "등록을 푼 화면", "rest")
reach.box(524, 170, 172, 48, "주문 1,000개", "함께 치워요", "rest")
reach.arrow(444, 194, 524, 194)
reach.text(24, 199, "아무도 안 가리켜요", 14, "rest")
reach.note("위의 화면은 닫혔는데도 남아요. 메모리가 샌다는 것이 이 모습이에요.")
part.save(reach, "43-03_reach")

part.timeline(
    "43-03_concurrent",
    "일하는 동안 옆에서 찾고 치워요",
    [
        ("내 코드", [(0, 2, "주문 만들기", "main"), (2, 2.3, "", "bad"), (2.3, 6, "계속 만들기", "main"), (6, 6.3, "", "bad"), (6.3, 10, "계속 만들기", "main")]),
        ("GC 스레드", [(2.3, 6, "남길 것 찾기", "good"), (6.3, 10, "나머지 치우기", "plan")]),
    ],
    end=10,
    note="빨간 두 칸이 모두가 멈추는 때예요. 보이도록 실제보다 넓게 그렸어요.",
    desc="앱 스레드가 두 번 잠깐 멈추고 GC 스레드가 옆에서 남길 것을 찾고 나머지를 치우는 시간 그림",
    step=10,
)

part.rows(
    "43-03_kinds",
    "같은 일, 다른 청소 방법",
    [
        ("cms (기본)", "1.26초, 35MB. 일하는 동안 표시해요", "good"),
        ("pmcs", "1.18초, 27MB. 멈추고 여럿이 표시해요", "shared"),
        ("stwms", "1.66초, 27MB. 멈추고 치우기까지 해요", "now"),
        ("noop", "0.48초, 769MB. 안 치워요", "bad"),
    ],
    note="주문 500만 개를 만들고 10만 개만 남기는 일이에요. M1, 배포용 빌드, 세 번의 가운데 값.",
    desc="GC 종류 넷의 걸린 시간과 메모리 비교",
    left=130,
)

part.compare(
    "43-03_arc",
    "Swift와 코틀린은 치우는 때가 달라요",
    [
        ("Swift: 세어서 치워요", "plan", ["나를 가리키는 수를 세요", "0이 되면 그 자리에서 치워요", "서로 가리키면 0이 안 돼요"]),
        ("코틀린: 찾아서 치워요", "main", ["가끔 닿는 것을 모두 찾아요", "못 닿는 것을 한꺼번에 치워요", "서로 가리켜도 치워요"]),
    ],
    note="둘은 저절로 맞물려요. 다만 둘에 걸친 고리는 코틀린도 못 풀어요.",
    desc="Swift의 참조 계수와 코틀린의 추적형 가비지 컬렉션 비교",
)

# 43-04
part.rows(
    "43-04_where",
    "어느 스레드에서 도나요?",
    [
        ("Default", "계산. 맥과 아이폰에서는 시스템의 스레드 묶음", "main"),
        ("IO", "기다리는 일. 파일, 네트워크", "shared"),
        ("Main", "화면. 앱의 메인 줄이 돌아야 움직여요", "plan"),
        ("Worker", "옛 도구. 새 코드에서는 안 써요", "rest"),
    ],
    note="쓰는 법은 안드로이드와 같아요. 셋째 줄만 조심해요.",
    desc="네이티브에서 코루틴 디스패처가 쓰는 스레드",
    left=120,
)

part.compare(
    "43-04_race",
    "표 40만 장을 네 사람이 팔았어요",
    [
        ("tickets.plain++", "bad", ["읽고, 더하고, 적어요", "세 번 돌려 26만에서 30만", "나머지는 서로 덮어썼어요"]),
        ("incrementAndFetch()", "good", ["한 번에 끝나는 더하기", "세 번 모두 40만", "잃어버린 표가 없어요"]),
    ],
    note="JVM과 똑같은 문제이고, 고치는 법도 같아요.",
    desc="여러 스레드가 함께 더할 때 그냥 더하기와 원자적 더하기의 결과 비교",
)

part.chain(
    "43-04_main-line",
    "Dispatchers.Main은 부탁을 줄에 놓기만 해요",
    [
        ("launch(Main)", "부탁을 놓아요", "main"),
        ("메인 줄", "기다려요", "now"),
        ("줄을 돌리는 사람", "앱이면 화면 틀이", "good"),
    ],
    note="터미널 프로그램과 테스트에는 셋째 사람이 없어서 끝없이 기다려요.",
    desc="메인 디스패처에 놓은 일이 메인 줄에서 기다리다 실행 루프가 꺼내는 순서",
)

part.compare(
    "43-04_history",
    "옛날 글은 이 표로 걸러 읽어요",
    [
        ("1.7.20보다 옛날", "rest", ["얼리지 않은 객체는 못 나눠요", "`freeze(), @SharedImmutable", "코루틴도 native-mt 판이 따로"]),
        ("지금", "good", ["객체를 그냥 나눠 써요", "대신 동시에 고치는 것은 내 책임", "코루틴은 평소 판 그대로"]),
    ],
    note="freeze가 나오는 글은 예전 이야기예요. 지금 부르면 아무 일도 안 해요.",
    desc="예전 메모리 관리자의 얼리기 규칙과 지금의 규칙 비교",
)

# 43-05
part.chain(
    "43-05_bridge",
    "헤더를 읽고 코틀린 선언을 만들어 줘요",
    [
        ("scale.h", "C의 선언", "plan"),
        ("cinterop", "읽고 옮겨요", "shared"),
        ("scale 패키지", "코틀린 선언", "good"),
    ],
    note="무엇을 읽을지는 scale.def에 적어요. 한 번 맞추면 빌드가 알아서 해요.",
    desc="C 헤더를 cinterop이 읽어 코틀린 패키지로 만드는 순서",
)

part.rows(
    "43-05_types",
    "C의 것이 코틀린에서 이렇게 보여요",
    [
        ("int, double", "Int, Double", "good"),
        ("#define 숫자", "const val", "good"),
        ("struct Reading", "class Reading. 점을 찍어 칸을 읽어요", "shared"),
        ("const char *", "CPointer<ByteVar>?. toKString()으로 글자로", "now"),
        ("int *, 구조체 *", "CValuesRef<…>?. 자리를 만들어 건네요", "now"),
        ("함수 포인터", "CPointer<CFunction<…>>", "bad"),
    ],
    note="아래로 갈수록 손이 가요. 포인터는 모두 null일 수 있어요.",
    desc="C 타입과 코틀린 타입의 짝",
    left=170,
)

part.rows(
    "43-05_scope",
    "빌린 자리는 블록이 끝나면 돌려줘요",
    [
        ("memScoped {", "빌리기 시작", "plan"),
        ("alloc<Reading>()", "C가 적을 빈 칸을 빌려요", "main"),
        ("scale_read(…)", "C가 그 칸에 값을 적어요", "shared"),
        ("Weight(…)", "코틀린 객체로 옮겨 담아요", "good"),
        ("}", "빈 칸을 돌려줘요", "plan"),
    ],
    note="블록 밖으로 들고 나갈 것은 넷째 줄에서 만든 코틀린 객체예요.",
    desc="memScoped 안에서 자리를 빌려 C에 건네고 코틀린 객체로 옮기는 순서",
)

part.chain(
    "43-05_ticket",
    "내 목록을 C에게 맡겼다 돌려받아요",
    [
        ("내 목록", "코틀린 객체", "main"),
        ("StableRef", "번호표를 뽑아요", "plan"),
        ("C 함수", "들고만 있어요", "shared"),
        ("되찾기", "번호표로 목록을", "good"),
    ],
    note="다 쓰면 dispose()로 번호표를 없애요. 안 없애면 목록이 영영 남아요.",
    desc="코틀린 객체를 StableRef로 바꿔 C에 맡기고 콜백에서 되찾는 순서",
)

part.branch(
    "43-05_who-frees",
    "이 메모리는 누가 치우나요?",
    "누가 만들었나요?",
    [
        ("memScoped 안의 alloc", "블록이", "끝나면 저절로", "good"),
        ("nativeHeap.alloc", "내가", "free를 직접 불러요", "now"),
        ("C 함수가 돌려준 것", "설명서대로", "free인지 아닌지 달라요", "bad"),
    ],
    note="코틀린 객체만 GC가 치워요. C의 메모리는 GC가 몰라요.",
    desc="메모리를 만든 쪽에 따라 치우는 책임이 갈리는 그림",
)

# 43-06
part.compare(
    "43-06_two-roads",
    "Swift로 가는 길이 둘이에요",
    [
        ("Objective-C를 거쳐요", "main", ["오래 써 온 길", "enum이 클래스로 보여요", "Int?가 KotlinInt로 보여요"]),
        ("Swift export로 바로", "good", ["2.5.0에서 Beta", "enum은 Swift의 enum으로", "Int?는 Int32?로"]),
    ],
    note="안쪽 코틀린 코드는 같아요. Swift에서 보이는 모습이 달라요.",
    desc="Objective-C를 거치는 길과 Swift export의 비교",
)

part.rows(
    "43-06_names",
    "같은 선언이 Swift에서 이렇게 보여요",
    [
        ("Int?", "KotlinInt?  →  Int32?", "main"),
        ("Size.LARGE", ".large  →  .LARGE", "main"),
        ("Payment.Paid", "PaymentPaid  →  .paid(…)", "main"),
        ("greeting()", "ShopKt.greeting()  →  greeting()", "main"),
        ("size: Size = SMALL", "기본값은 둘 다 사라져요", "bad"),
    ],
    note="화살표 왼쪽이 Objective-C를 거친 모습, 오른쪽이 Swift export예요.",
    desc="코틀린 선언이 두 방식에서 Swift에 보이는 이름 비교",
    left=180,
)

part.branch(
    "43-06_throws",
    "코틀린이 던진 예외는 어디로 가나요?",
    "@Throws에 적었나요?",
    [
        ("적은 예외", "Swift의 catch로", "do, try, catch로 받아요", "good"),
        ("안 적은 예외", "앱이 꺼져요", "catch가 있어도 소용없어요", "bad"),
    ],
    note="Swift 컴파일러는 '던지지 않는 함수'라고만 알려 줘요.",
    desc="@Throws에 적은 예외는 Swift로 가고 안 적은 예외는 앱을 끄는 갈래",
)

part.timeline(
    "43-06_cancel",
    "0.1초 뒤에 그만두라고 했어요",
    [
        ("Objective-C", [(0, 1.0, "끝까지 볶아요", "bad")]),
        ("Swift export", [(0, 0.1, "", "good"), (0.1, None, "불을 껐어요", "good")]),
    ],
    end=1.0,
    note="위쪽은 Swift의 Task만 취소됐어요. 코루틴에는 말이 전해지지 않아요.",
    desc="Swift Task를 취소했을 때 Objective-C를 거친 코루틴은 끝까지 돌고 Swift export는 멈추는 시간 그림",
    unit="초",
    step=0.5,
)

# 43-07
part.branch(
    "43-07_who",
    "누가 가져다 쓰나요?",
    "받는 쪽은?",
    [
        ("사람, 터미널", "executable", ".kexe, .exe", "main"),
        ("C, C++, 파이썬", "sharedLib", "또는 staticLib와 헤더", "plan"),
        ("아이폰 앱", "framework", ".framework", "good"),
        ("다른 코틀린", ".klib", "안 적어도 나와요", "shared"),
    ],
    note="같은 코드에서 넷 다 만들 수 있어요. 받는 쪽만 보고 골라요.",
    desc="받는 쪽에 따라 실행 파일, 라이브러리, 프레임워크, klib을 고르는 갈래",
)

part.rows(
    "43-07_sizes",
    "영수증 프로그램의 크기",
    [
        ("개발용 실행 파일", "1,456KB", "now"),
        ("배포용 실행 파일", "543KB", "good"),
        ("smallBinary 켜기", "503KB. 실험적", "good"),
        ("배포용 .dylib", "678KB", "shared"),
        ("배포용 .a", "1,322KB. 앱에 넣으면 쓴 것만 남아요", "shared"),
    ],
    note="2.5.0, macosArm64에서 만든 파일이에요. 디버그 정보는 옆의 dSYM에 따로 있어요.",
    desc="같은 코드로 만든 최종 바이너리 종류별 크기",
    left=180,
)

part.compare(
    "43-07_static-shared",
    "라이브러리를 언제 합치나요?",
    [
        ("정적 .a", "main", ["앱을 만들 때 앱 안으로 들어가요", "앱 하나 812KB", "파일 하나만 건네면 돼요"]),
        ("동적 .dylib", "plan", ["앱을 켤 때 찾아서 이어요", "앱 33KB + 라이브러리 678KB", "라이브러리만 바꿀 수 있어요"]),
    ],
    note="못 찾으면 켜지지 않는 것이 동적 쪽의 흔한 사고예요.",
    desc="정적 라이브러리와 동적 라이브러리의 비교",
)

part.rows(
    "43-07_xcframework",
    "ReceiptKit.xcframework를 열어 봤어요",
    [
        ("Info.plist", "어느 폴더가 어느 기기용인지", "plan"),
        ("ios-arm64", "진짜 아이폰용 684KB", "good"),
        ("ios-arm64-simulator", "시뮬레이터용 657KB", "shared"),
        ("dSYMs", "폴더마다 하나씩. 꺼졌을 때 써요", "rest"),
    ],
    note="Xcode가 지금 돌릴 기기에 맞는 폴더를 골라요.",
    desc="XCFramework 안의 기기별 폴더",
    left=200,
)

# 43-08
part.compare(
    "43-08_two-builds",
    "같은 자리에서 죽었는데 남는 것이 달라요",
    [
        ("개발용 빌드", "good", ["`tableOf … Main.kt:5:20", "`serve … Main.kt:9:21", "`main … Main.kt:14:14"]),
        ("배포용 빌드", "bad", ["`main + 1995", "함수들이 하나로 합쳐졌어요", "줄 번호는 dSYM에 있어요"]),
    ],
    note="그래서 배포할 때마다 dSYM을 함께 보관해요.",
    desc="개발용과 배포용 빌드의 스택 트레이스 비교",
)

part.chain(
    "43-08_symbolicate",
    "주소를 줄 번호로 되돌려요",
    [
        ("main + 1995", "사용자가 보낸 기록", "bad"),
        ("atos와 dSYM", "보관해 둔 짝", "plan"),
        ("Main.kt:5", "합쳐진 함수까지", "good"),
    ],
    note="dSYM은 그 빌드의 것이어야 해요. 다시 만든 것은 주소가 달라요.",
    desc="배포용 기록의 주소를 dSYM으로 소스 줄 번호로 바꾸는 순서",
)

part.branch(
    "43-08_questions",
    "증상부터 골라요",
    "무엇이 이상한가요?",
    [
        ("꺼졌어요", "기록과 dSYM", "첫 줄의 예외부터", "main"),
        ("값이 이상해요", "lldb", "멈추고 값을 봐요", "shared"),
        ("느려요", "Instruments", "시간을 쓰는 함수", "plan"),
        ("메모리가 늘어요", "GC 로그", "남는 양이 자라나요?", "good"),
    ],
    note="도구를 바꾸기 전에 개발용 빌드에서도 같은지 먼저 봐요.",
    desc="증상에 따라 기록, lldb, Instruments, GC 로그를 고르는 갈래",
)

part.rows(
    "43-08_lldb",
    "lldb에서 자주 쓰는 여섯 마디",
    [
        ("b Main.kt:9", "그 줄에서 멈춰 주세요", "main"),
        ("run", "시작", "main"),
        ("bt", "어떻게 여기까지 왔나요?", "shared"),
        ("frame variable", "지금 이 함수의 변수들", "shared"),
        ("n, s", "다음 줄로, 안으로", "main"),
        ("c", "다음에 멈출 때까지 계속", "main"),
    ],
    note="IntelliJ와 Xcode의 버튼도 속으로는 이 말을 보내요.",
    desc="lldb 명령 여섯과 뜻",
    left=170,
)

# 43-99
part.rows(
    "43-99_map",
    "여덟 편을 한 장에",
    [
        ("무엇인가", "가상 머신 없이 켜지는 파일 하나", "main"),
        ("어디서 도나", "운영체제와 CPU마다 따로 만들어요", "main"),
        ("메모리", "GC가 옆에서 치워요. C의 것만 빼고", "shared"),
        ("스레드", "객체는 나눠 쓰고, 고칠 때 조심해요", "shared"),
        ("C와 Swift", "헤더를 읽거나 만들어 줘요", "plan"),
        ("내보내기", "받는 쪽을 보고 고르고 dSYM을 남겨요", "good"),
    ],
    note="안쪽은 평범한 코틀린이에요. 바깥과 닿는 곳만 네이티브의 일이에요.",
    desc="43 파트 여덟 노트의 요점",
    left=130,
)

part.chain(
    "43-99_closing",
    "마감 정산 도구의 길",
    [
        ("계산대 파일들", "C의 fopen으로", "plan"),
        ("한 줄씩 글자로", "toKString", "shared"),
        ("여럿이 더하기", "Dispatchers.IO", "main"),
        ("합계나 코드 2", "종료 코드", "good"),
    ],
    note="포인터는 둘째 칸을 넘어오지 않아요.",
    desc="정산 도구가 파일을 읽어 합계를 내거나 종료 코드로 끝나는 순서",
)
