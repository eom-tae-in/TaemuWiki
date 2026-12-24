"""37 날짜와 시간의 설명 그림. 실행하면 파트의 assets/에 SVG를 다시 만들어요."""
from kotlin_figure import Part

part = Part("37_날짜와_시간")

part.compare(
    "37-01_one-moment",
    "순간은 하나인데 시계는 둘이에요",
    [
        ("서울의 벽시계", "main", ["12월 24일 목요일", "저녁 8시"]),
        ("뉴욕의 벽시계", "shared", ["12월 24일 목요일", "아침 6시"]),
    ],
    note="Instant는 가운데의 한 순간이고, 벽시계는 시간대가 있어야 읽어요.",
    desc="같은 순간을 서울과 뉴욕의 벽시계로 읽으면 다른 시각이 되는 비교",
)

part.timeline(
    "37-01_new-year",
    "새해는 두 번 와요",
    [
        ("서울", [(0, None, "1월 1일 0시", "main")]),
        ("뉴욕", [(0, None, "아직 12월 31일", "rest"), (14, None, "1월 1일 0시", "shared")]),
    ],
    end=20,
    note="벽시계의 숫자는 같은데 순간은 14시간 떨어져 있어요.",
    desc="서울이 새해를 맞은 지 14시간 뒤에 뉴욕이 새해를 맞는 시간표",
    unit="시간",
    step=7,
)

part.rows(
    "37-01_kinds",
    "물음마다 타입이 달라요",
    [
        ("언제 일어났나요?", "Instant", "main"),
        ("며칠인가요?", "LocalDate", "good"),
        ("몇 시인가요?", "LocalTime", "good"),
        ("그곳의 언제인가요?", "LocalDateTime 과 시간대 이름", "plan"),
    ],
    note="Local은 '어디인지 안 적혔다'는 뜻이에요.",
    desc="물음에 따라 Instant, LocalDate, LocalTime, LocalDateTime과 시간대를 고르는 표",
)

part.timeline(
    "37-01_short-day",
    "뉴욕의 하루가 23시간인 날",
    [
        ("하루 뒤", [(0, 23, "일요일 09:00", "good")]),
        ("24시간 뒤", [(0, 24, "일요일 10:00", "now")]),
    ],
    end=26,
    note="새벽 2시가 곧바로 3시가 되어서 한 시간이 사라졌어요.",
    desc="토요일 오전 9시부터 달력으로 하루 뒤와 24시간 뒤가 한 시간 다른 상황",
    unit="시간",
    step=6,
)

part.chain(
    "37-01_rules-change",
    "약속을 미리 순간으로 바꾸면",
    [
        ("아침 9시 약속", "2023년의 규칙으로", "plan"),
        ("순간 하나", "숫자로 저장했어요", "now"),
        ("아침 8시", "2024년의 규칙으로", "bad"),
    ],
    labels=("+06:00", "+05:00"),
    note="앞날의 약속은 벽시계 시각과 시간대 이름으로 저장해요.",
    desc="카자흐스탄의 시간대 규칙이 바뀌어 미리 순간으로 저장한 약속이 한 시간 어긋나는 과정",
)

part.chain(
    "37-02_map",
    "순간에서 달력으로 가는 길",
    [
        ("Instant", "세계에 하나", "main"),
        ("LocalDateTime", "그곳의 달력과 시계", "plan"),
        ("LocalDate", "날짜만", "good"),
    ],
    labels=("TimeZone", ".date"),
    note="돌아올 때는 시간대와 함께 '없는 시각을 어떻게 할지'도 정해요.",
    desc="Instant를 시간대로 LocalDateTime으로 바꾸고 날짜를 꺼내는 흐름",
)

part.rows(
    "37-02_handlers",
    "없는 시각 02:30을 만나면",
    [
        ("USE_OFFSET_BEFORE", "03:30. 시계를 안 돌린 셈 쳐요", "good"),
        ("FIND_EARLIEST…", "03:00. 처음으로 있는 시각이에요", "main"),
        ("REJECT_TRANSITIONS", "예외. 있을 리 없는 곳에 써요", "bad"),
    ],
    note="고르는 것은 우리의 규칙이에요. 라이브러리가 대신 정하지 않아요.",
    desc="서머타임으로 건너뛴 시각을 다루는 세 가지 방법과 결과",
    left=220,
)

part.compare(
    "37-02_month-end",
    "1월 31일에 시작한 정기 결제",
    [
        ("앞의 결제일에서 한 달", "bad", ["1월 31일", "2월 28일", "3월 28일"]),
        ("첫 결제일에서 두 달", "good", ["1월 31일", "2월 28일", "3월 31일"]),
    ],
    note="한 번 줄어든 날짜는 스스로 돌아오지 않아요.",
    desc="월말에서 한 달씩 이어 더할 때와 첫날에서 세어 더할 때의 결제일 비교",
)

part.compare(
    "37-03_moved",
    "이사한 것은 두 타입이에요",
    [
        ("kotlin.time", "main", ["Instant, Clock", "Duration, TimeSource", "늘 있어요"]),
        ("kotlinx.datetime", "plan", ["LocalDate, LocalDateTime", "TimeZone, 달력 계산", "의존성을 더해요"]),
    ],
    note="순간은 표준 라이브러리에, 달력은 kotlinx-datetime에 있어요.",
    desc="표준 라이브러리로 옮겨 간 타입과 kotlinx-datetime에 남은 타입",
)

part.chain(
    "37-03_order",
    "오류부터, 경고는 그다음",
    [
        ("버전을 올려요", "이 일만 따로", "main"),
        ("오류를 고쳐요", "import와 이름", "bad"),
        ("경고를 고쳐요", "시간대와 없는 시각", "now"),
        ("돌려 봐요", "옛 라이브러리 찾기", "good"),
    ],
    note="컴파일만 되면 끝이 아니에요. 남의 라이브러리는 실행해야 드러나요.",
    desc="kotlinx-datetime의 버전을 올릴 때 밟는 네 단계",
)

part.branch(
    "37-03_class-missing",
    "실행하다 클래스를 못 찾아요",
    "Instant를 못 찾은 코드가 누구 것인가요?",
    [
        ("우리 코드", "import를 고쳐요", "kotlin.time에서 가져와요", "good"),
        ("새 버전이 있는 라이브러리", "그 버전을 올려요", "가장 나은 길이에요", "main"),
        ("새 버전이 없는 라이브러리", "compat 버전을 써요", "옛 클래스가 들어 있어요", "now"),
    ],
    note="compat 버전은 잠깐 건너는 다리예요.",
    desc="NoClassDefFoundError가 났을 때 코드의 주인에 따라 고르는 방법",
)

part.rows(
    "37-04_sneaks",
    "시간이 몰래 들어오는 네 자리",
    [
        ("지금", "Clock.System.now()", "bad"),
        ("여기", "이 컴퓨터의 시간대", "bad"),
        ("기다리기", "delay, 되풀이하는 일", "now"),
        ("달력", "월말, 2월 29일, 서머타임", "now"),
    ],
    note="앞의 둘은 밖에서 받고, 뒤의 둘은 값을 골라 시험해요.",
    desc="코드에 시간이 숨어드는 네 가지 자리",
)

part.compare(
    "37-04_inject",
    "시계를 누가 고르나요?",
    [
        ("안에서 본 시계", "bad", ["테스트가 자정을", "기다려야 해요"]),
        ("밖에서 받은 시계", "good", ["테스트가 자정으로", "데려다 놓아요"]),
    ],
    note="운영에는 Clock.System을, 테스트에는 움직이는 시계를 건네요.",
    desc="시계를 코드 안에서 직접 볼 때와 매개변수로 받을 때의 테스트 비교",
)

part.chain(
    "37-04_virtual",
    "가상 시간을 벽시계로 바꿔요",
    [
        ("가상 시간", "테스트가 밀어요", "main"),
        ("asClock", "시작한 때를 알려 줘요", "plan"),
        ("Clock", "코드가 보는 지금", "good"),
    ],
    note="기다림과 지금이 같은 시계를 봐요.",
    desc="runTest의 가상 시간에 시작 시각을 더해 코드가 볼 시계로 바꾸는 흐름",
)

part.timeline(
    "37-04_midnight",
    "같은 6시간, 다른 대답",
    [
        ("서울", [(0, None, "08:59 도장", "main"), (6, None, "14:59 이미 찍음", "now")]),
        ("뉴욕", [(0, None, "18:59 도장", "main"), (6, None, "00:59 새 도장", "good")]),
    ],
    end=9,
    note="하루의 경계는 시간대가 정해요. 테스트에 시간대를 적어요.",
    desc="여섯 시간이 지난 뒤 서울에서는 같은 날이고 뉴욕에서는 다음 날인 상황",
    unit="시간",
    step=3,
)
