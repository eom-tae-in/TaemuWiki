"""62 실전 사례 파트의 그림이에요. 숫자는 conc.cases 테스트를 애플 M1(코어 8개), Kotlin 2.5.0에서 돌린 값이에요."""
from kotlin_figure import Part

part = Part("62_실전_사례")

part.rows(
    "62-04_sum-waits",
    "가격을 묻는 손님이 늘면 덧셈이 기다려요",
    [
        ("손님 4명", "덧셈까지 1.5ms", "good"),
        ("손님 16명", "덧셈까지 548ms", "now"),
        ("손님 32명", "덧셈까지 1,153ms", "bad"),
    ],
    note="덧셈은 가격과 아무 상관이 없어요. 일꾼 8명을 나눠 쓸 뿐이에요.",
    desc="Default에서 블로킹 호출을 하는 손님 수에 따라 상관없는 덧셈이 기다린 시간",
)

part.compare(
    "62-04_moved",
    "막는 일을 옮기면 계산하는 자리가 비어요",
    [
        ("고치기 전", "bad", ["Default 8명 모두 답을 기다려요", "덧셈은 줄을 서요"]),
        ("고친 뒤", "good", ["답은 IO의 스레드가 기다려요", "덧셈은 바로 해요 (0.5ms)"]),
    ],
    note="손님 32명일 때예요. 가격을 묻는 시간 자체는 줄지 않아요.",
    desc="블로킹 호출을 Default에 두었을 때와 IO로 옮겼을 때의 비교",
)

part.chain(
    "62-04_read-dump",
    "덤프에서 이 셋이 보이면 범인이에요",
    [("worker가 전부", "DefaultDispatcher-…", "main"), ("같은 상태", "WAITING, sleeping", "now"), ("같은 우리 함수", "askShopBlocking", "bad")],
    note="소켓에서 기다리면 RUNNABLE로 나와요. 그때는 맨 위 함수를 봐요.",
    desc="스레드 덤프에서 Default 일꾼의 이름, 상태, 멈춘 함수를 차례로 읽는 방법",
    height=70,
)

part.compare(
    "62-05_closed-but-asking",
    "화면 30개를 닫았는데 30개가 계속 물어요",
    [
        ("GlobalScope", "bad", ["닫은 뒤에도 0.2초에 209번", "메모리에 남은 화면 30개"]),
        ("화면의 스코프", "good", ["닫은 뒤에는 0번", "메모리에 남은 화면 0개"]),
    ],
    note="같은 화면을 열었다 닫기를 30번 되풀이하고 셌어요.",
    desc="GlobalScope로 시작한 화면과 자기 스코프를 가진 화면을 닫은 뒤의 요청 수와 남은 객체 수",
)

part.chain(
    "62-05_who-holds",
    "기다리는 코루틴이 화면을 붙들어요",
    [("시간표", "20ms 뒤에 깨울 것", "rest"), ("코루틴", "delay에서 기다림", "now"), ("화면", "status를 고치려고", "bad"), ("딸린 것들", "사진, 목록 …", "bad")],
    note="앞에서부터 이어져 있어서 가비지 컬렉션이 치우지 못해요.",
    desc="지연 대기열이 코루틴을, 코루틴이 화면 객체를 붙들어 메모리에 남는 참조의 사슬",
    height=70,
)

part.branch(
    "62-05_whose-work",
    "이 일의 주인부터 정해요",
    "화면이 닫히면 이 일도 끝나야 하나요?",
    [
        ("화면의 스코프", "네", "닫을 때 cancel()", "good"),
        ("앱의 스코프", "아니요, 끝까지 해야 해요", "만들어 두고 건네받기", "main"),
        ("GlobalScope", "프로그램 내내 하나만", "까닭을 적고 @OptIn", "rest"),
    ],
    note="주문 저장은 가운데, 주문 상태 묻기는 왼쪽이에요.",
    desc="일이 화면과 함께 끝나야 하는지에 따라 코루틴 스코프를 고르는 갈림길",
)

part.rows(
    "62-06_flashing",
    "세 번 쳤더니 오류가 두 번 번쩍여요",
    [
        ("100ms", "오류: StandaloneCoroutine was cancelled", "bad"),
        ("200ms", "오류: StandaloneCoroutine was cancelled", "bad"),
        ("500ms", "라떼 톨 결과", "good"),
    ],
    note="서버는 멀쩡해요. 앞 글자의 검색을 내가 취소했을 뿐이에요.",
    desc="검색어를 100ms마다 바꿀 때 화면에 표시된 글의 순서",
    left=120,
)

part.rows(
    "62-06_three-fixes",
    "하나를 고치면 다른 하나가 사라져요",
    [
        ("모두 잡기", "내 취소까지 오류로 보여요", "bad"),
        ("취소 다시 던지기", "시간 초과가 조용히 사라져요", "now"),
        ("ensureActive()", "취소는 멈추고 시간 초과는 보여요", "good"),
    ],
    note="시간 초과도 CancellationException의 한 종류예요.",
    desc="취소 예외를 다루는 세 방법에서 취소와 시간 초과가 어떻게 되는지",
)

part.branch(
    "62-06_who-cancelled",
    "예외의 이름 말고 내 상태를 물어요",
    "지금 이 코루틴이 취소됐나요?",
    [
        ("여기서 끝나요", "네", "화면에 아무 말도 안 해요", "rest"),
        ("실패로 다뤄요", "아니요", "시간 초과, 연결 끊김 …", "main"),
    ],
    note="이 물음을 하는 함수가 ensureActive()예요.",
    desc="예외를 잡았을 때 현재 코루틴의 취소 여부로 나누는 갈림길",
)

part.rows(
    "62-07_three-presses",
    "단추를 세 번 눌렀는데 알림은 한 번이에요",
    [
        ("StateFlow<String?>", "1번", "bad"),
        ("null로 지웠다 넣기", "1번", "bad"),
        ("SharedFlow", "3번. 화면이 없으면 0번", "now"),
        ("번호 붙인 목록", "3번. 화면이 없어도 기다려요", "good"),
    ],
    note="100ms마다 한 번씩 세 번 눌렀어요.",
    desc="알림을 담는 네 가지 방법에서 단추를 세 번 눌렀을 때 화면에 뜬 알림의 수",
    left=210,
)

part.chain(
    "62-07_same-value",
    "같은 값이면 문 앞에서 돌려보내요",
    [("담았어요", "두 번째 값", "main"), ("지금 값과 ==", "담았어요", "now"), ("버려요", "아무도 못 봐요", "bad")],
    note="상태로서는 맞는 동작이에요. 달라진 것이 없으니까요.",
    desc="StateFlow가 새 값을 현재 값과 비교해 같으면 버리는 과정",
    height=70,
)

part.compare(
    "62-07_blink",
    "눈 깜짝할 사이의 null은 못 봐요",
    [
        ("넣는 쪽이 한 일", "main", ["null을 넣어요", "담았어요를 넣어요"]),
        ("받는 쪽이 본 것", "bad", ["담았어요", "아까도 담았어요였네"]),
    ],
    note="받는 쪽은 깨어났을 때의 마지막 값만 봐요.",
    desc="StateFlow에 null과 같은 글자를 잇달아 넣었을 때 수집하는 쪽이 보는 값",
)

part.compare(
    "62-08_two-trees",
    "인자로 넘기면 나무가 둘로 갈라져요",
    [
        ("launch(SupervisorJob() + …)", "bad", ["계정 스코프에 달린 것 0개", "로그아웃해도 계속 올려요", "한 장 실패하면 다 멈춰요"]),
        ("supervisorScope { }", "good", ["계정 스코프에 달려 있어요", "로그아웃하면 멈춰요", "한 장 실패해도 나머지는 올려요"]),
    ],
    note="묶음을 어디에 매달았는지가 달라요.",
    desc="SupervisorJob을 인자로 넘겼을 때와 supervisorScope를 썼을 때의 취소와 실패 전파 비교",
)

part.chain(
    "62-08_who-is-supervised",
    "감독받는 것은 사진이 아니라 묶음이에요",
    [("SupervisorJob()", "감독", "main"), ("launch 묶음", "감독받는 자식", "now"), ("사진 한 장씩", "보통 Job의 자식", "bad")],
    note="사진이 실패하면 묶음이 실패하고, 묶음이 다른 사진을 멈춰요.",
    desc="인자로 넘긴 SupervisorJob 아래에 묶음 코루틴이 있고 그 아래에 사진 코루틴이 있는 구조",
    height=70,
)

part.rows(
    "62-08_who-warns",
    "컴파일러는 한 모양만 알아봐요",
    [
        ("launch(SupervisorJob())", "폐기 예정 경고", "good"),
        ("launch(SupervisorJob() + 처리기)", "조용해요", "bad"),
        ("withContext(SupervisorJob())", "조용해요", "bad"),
    ],
    note="더하기를 하면 타입이 CoroutineContext가 돼서 못 알아봐요.",
    desc="Job을 넘기는 세 모양 가운데 컴파일러가 경고하는 것",
    left=290,
)
