"""35 표준 라이브러리 둘러보기의 설명 그림. 실행하면 파트의 assets/에 SVG를 다시 만들어요."""
from kotlin_figure import Part

part = Part("35_표준_라이브러리_둘러보기")

part.rows(
    "35-01_map",
    "하고 싶은 일로 찾아요",
    [
        ("모으고 거르기", "collections, sequences, ranges", "main"),
        ("글 다루기", "text", "main"),
        ("계산하기", "math, random", "plan"),
        ("시간 재기", "time", "plan"),
        ("읽고 쓰기", "io, io.path, io.encoding", "shared"),
        ("약속 만들기", "properties, reflect, contracts", "rest"),
    ],
    note="앞에 kotlin.을 붙이면 패키지 이름이에요.",
    desc="하고 싶은 일과 표준 라이브러리 패키지의 짝: 컬렉션, 텍스트, 수학, 시간, 입출력, 언어 도구",
    left=160,
)

part.compare(
    "35-01_import",
    "그냥 쓰는 것과 불러와야 하는 것",
    [
        ("그냥 써요", "good", ["목록, 글자, 범위", "println, require", "자주 쓰는 여덟 패키지"]),
        ("import가 필요해요", "now", ["kotlin.math", "kotlin.time, kotlin.random", "kotlin.uuid"]),
    ],
    note="빨간 줄이 나오면 없는 것이 아니라 안 불러온 거예요.",
    desc="기본으로 가져오는 패키지와 직접 import해야 하는 패키지의 비교",
)

part.compare(
    "35-01_common",
    "어디서나 있나요, 한 곳에만 있나요?",
    [
        ("공통", "main", ["목록, 글자, 시간, 난수", "모든 타깃에서 같은 이름", "여러 플랫폼 코드에 써요"]),
        ("한 플랫폼에만", "shared", ["io.path, streams — JVM", "js — JavaScript", "그 플랫폼의 코드에만"]),
    ],
    note="JVM만 쓴다면 자바 라이브러리도 다 쓸 수 있어요.",
    desc="공통 표준 라이브러리와 플랫폼 전용 패키지의 비교",
)

part.compare(
    "35-02_two-questions",
    "얼마나? 와 언제? 는 다른 물음이에요",
    [
        ("얼마나 걸렸나", "main", ["Duration — 길이", "TimeSource — 스톱워치", "뒤로 가지 않아요"]),
        ("언제였나", "shared", ["Instant — 한 순간", "Clock — 벽시계", "맞추면 뒤로 가기도 해요"]),
    ],
    note="재는 데 벽시계를 쓰지 않아요.",
    desc="길이를 재는 Duration과 TimeSource, 순간을 나타내는 Instant와 Clock의 비교",
)

part.pairs(
    "35-02_unit",
    "단위가 숫자를 떠나지 않아요",
    [
        ("단위가 없는 부탁", "remindLater(5)", "5초? 5분?", "bad"),
        ("단위가 있는 부탁", "remind(5.minutes)", "5분", "good"),
        ("단위를 빠뜨리면", "remind(5)", "컴파일 오류", "now"),
    ],
    note="이름에 Seconds를 붙이는 대신 타입에 맡겨요.",
    desc="Int로 시간을 받으면 단위를 모르고 Duration으로 받으면 단위가 드러나며 빠뜨리면 컴파일 오류가 나는 비교",
)

part.timeline(
    "35-02_backwards",
    "일하는 중에 벽시계를 맞췄어요",
    [
        ("진짜 시간", [(0, 5, "5초 동안 일했어요", "good")]),
        ("스톱워치", [(0, 5, "5초", "main")]),
        ("벽시계", [(0, None, "09:00:10", "now"), (5, None, "08:59:40", "bad")]),
    ],
    end=8,
    note="벽시계로 빼면 -30초가 나와요.",
    desc="5초 동안 일하는 사이 벽시계가 뒤로 맞춰져 시작보다 끝이 이르게 기록되는 상황",
    unit="초",
    step=2,
)

part.chain(
    "35-02_fake-time",
    "3분을 기다리지 않고 3분을 시험해요",
    [
        ("암호를 만들어요", "3분 동안 유효", "main"),
        ("2분을 더해요", "아직 열려요\n1분 남음", "good"),
        ("1분을 더해요", "안 열려요", "bad"),
    ],
    note="시계를 밖에서 받으면 테스트가 시간을 정해요.",
    desc="TestTimeSource에 시간을 더해 가며 유효 시간이 지나는 것을 시험하는 순서",
    height=84,
)

part.rows(
    "35-03_four-tools",
    "작은 도구 넷",
    [
        ("Random", "뽑기, 섞기", "main"),
        ("Uuid", "겹치지 않는 이름표", "plan"),
        ("kotlin.math", "반올림, 거리, 각도", "good"),
        ("Base64, 16진수", "바이트를 글자로", "shared"),
    ],
    note="모두 import만 하면 어느 플랫폼에서나 써요.",
    desc="35-03에서 다루는 도구 넷: Random, Uuid, kotlin.math, Base64와 HexFormat",
    left=170,
)

part.branch(
    "35-03_which-random",
    "이 무작위 값을 남이 맞히면?",
    "남이 맞히면 어떻게 되나요?",
    [
        ("괜찮아요", "Random", "게임, 섞기", "good"),
        ("겹치면 안 돼요", "Uuid", "주문 번호", "plan"),
        ("큰일 나요", "보안용 난수", "비밀번호, 열쇠", "bad"),
    ],
    note="Random은 보기보다 맞히기 쉬워요.",
    desc="무작위 값의 쓰임에 따라 Random, Uuid, 보안용 난수 중 고르는 기준",
)

part.compare(
    "35-03_v4-v7",
    "이름표에 시각이 들어 있나요?",
    [
        ("v4 — random()", "main", ["모두 무작위", "차례를 알 수 없어요", "만든 때가 안 드러나요"]),
        ("v7 — generateV7()", "shared", ["앞부분이 만든 시각", "나중 것이 더 커요", "만든 때가 드러나요"]),
    ],
    note="데이터베이스의 열쇠는 v7, 밖에 보일 것은 v4부터 생각해요.",
    desc="UUID 버전 4와 버전 7의 비교",
)

part.compare(
    "35-03_round",
    "반올림도 약속이 달라요",
    [
        ("roundToInt()", "main", ["2.5 → 3", "-2.5 → -2", "딱 반이면 큰 쪽으로"]),
        ("round()", "plan", ["2.5 → 2.0", "3.5 → 4.0", "딱 반이면 짝수 쪽으로"]),
    ],
    note="돈을 다룬다면 어느 쪽인지 먼저 정해요.",
    desc="roundToInt와 round가 딱 절반인 값을 다르게 반올림하는 비교",
)

part.rows(
    "35-04_layers",
    "표준 라이브러리만으로 어디까지 되나요?",
    [
        ("화면에 쓰기", "println — 어디서나", "good"),
        ("키보드 읽기", "readlnOrNull — JVM, Native, WasmWASI", "now"),
        ("파일", "kotlin.io.path — JVM만", "shared"),
        ("여러 플랫폼의 파일", "kotlinx-io, Okio — 따로 더해요", "plan"),
    ],
    note="아래로 갈수록 되는 곳이 줄거나 라이브러리가 필요해요.",
    desc="입출력 종류별로 표준 라이브러리가 지원하는 플랫폼과 별도 라이브러리",
    left=190,
)

part.chain(
    "35-04_use-lines",
    "열고, 한 줄씩 쓰고, 꼭 닫아요",
    [
        ("파일을 열어요", "useLines가", "main"),
        ("한 줄씩 줘요", "블록 안에서만", "shared"),
        ("닫아요", "예외가 나도", "good"),
    ],
    note="줄을 블록 밖으로 들고 나가면 이미 닫혀 있어요.",
    desc="useLines가 파일을 열어 블록에 줄을 차례로 주고 끝나면 닫는 과정",
    height=74,
)

part.branch(
    "35-04_how-to-read",
    "파일이 얼마나 큰가요?",
    "메모리에 다 올려도 되나요?",
    [
        ("네, 작아요", "readText()", "설정, 메모", "good"),
        ("한 줄씩 볼래요", "useLines { }", "로그, 장부", "main"),
        ("글이 아니에요", "readBytes, 스트림", "그림, 압축", "plan"),
    ],
    note="크기를 모르면 가운데부터 생각해요.",
    desc="파일 크기와 내용에 따라 readText, useLines, readBytes 중 고르는 기준",
)

part.chain(
    "35-04_safe-write",
    "쓰다가 꺼져도 옛 파일이 남게",
    [
        ("초안에 써요", "12-24.txt.draft", "plan"),
        ("다 썼어요", "아직 옛 파일이\n그대로 있어요", "main"),
        ("바꿔치기", "이름만 바꿔요", "good"),
    ],
    note="바로 덮어쓰면 반만 적힌 파일이 남을 수 있어요.",
    desc="초안 파일에 다 쓴 뒤 이름을 바꿔 원래 파일을 대체하는 순서",
    height=84,
)

part.rows(
    "35-05_page",
    "함수 하나의 쪽에서 볼 곳",
    [
        ("플랫폼 표시", "Common, JVM, JS … 어디서 되나", "main"),
        ("이름 위의 @", "@Experimental…이면 동의가 필요해요", "now"),
        ("Deprecated", "언제부터, 대신 무엇을", "bad"),
        ("Since Kotlin", "이 버전부터 있어요", "plan"),
        ("Throws", "언제 실패하나", "shared"),
    ],
    note="설명을 읽기 전에 이 다섯을 먼저 훑어요.",
    desc="API 레퍼런스의 함수 페이지에서 먼저 확인할 다섯 곳",
    left=150,
)

part.pairs(
    "35-05_versions",
    "같은 코드가 버전마다 달라요",
    [
        ("2.5로 컴파일", "Uuid.generateV7()", "그냥 돼요", "good"),
        ("2.4로 컴파일", "Uuid.generateV7()", "동의가 필요", "now"),
        ("2.4로 컴파일", "TAU", "없는 이름", "bad"),
    ],
    note="Since Kotlin 2.5의 뜻이 둘로 갈려요.",
    desc="API 버전 2.5와 2.4에서 generateV7과 TAU의 컴파일 결과가 다른 비교",
)

part.compare(
    "35-05_common-but",
    "공통이라고 어디서나 되는 것은 아니에요",
    [
        ("Common 표시", "good", ["이름이 어디에나 있어요", "공통 코드가 컴파일돼요"]),
        ("설명 속 한 줄", "bad", ["JS에서는 지원하지 않아요", "실행하면 예외예요"]),
    ],
    note="readlnOrNull이 그런 함수예요.",
    desc="Common으로 표시되지만 JS에서는 지원하지 않는 함수가 있다는 비교",
)
