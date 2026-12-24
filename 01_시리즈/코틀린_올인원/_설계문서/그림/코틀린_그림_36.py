"""36 직렬화의 설명 그림. 실행하면 파트의 assets/에 SVG를 다시 만들어요."""
from kotlin_figure import Part

part = Part("36_직렬화")

part.chain(
    "36-01_round-trip",
    "적어서 보내고, 읽어서 다시 만들어요",
    [
        ("객체", "이 프로그램의 메모리", "main"),
        ("글", "파일로, 다른 컴퓨터로", "plan"),
        ("새 객체", "값은 같고 몸은 달라요", "good"),
    ],
    labels=("직렬화", "역직렬화"),
    note="건너가는 것은 객체가 아니라 객체의 설명이에요.",
    desc="메모리의 객체를 글로 바꾸고 그 글로 새 객체를 만드는 왕복",
)

part.compare(
    "36-01_shared",
    "한 사람이 두 사람으로 돌아와요",
    [
        ("보내기 전", "main", ["host와 payer가", "같은 손님 하나를 가리켜요", "=== 가 true"]),
        ("돌아온 뒤", "now", ["이름이 같은", "손님이 둘 생겨요", "== 만 true"]),
    ],
    note="같은 것인지 알아야 하면 번호를 함께 적어요.",
    desc="같은 객체를 가리키던 두 자리가 왕복 뒤에는 값만 같은 두 객체가 되는 비교",
)

part.compare(
    "36-01_when",
    "누가, 언제 방법을 알아내나요?",
    [
        ("실행하면서 들여다봐요", "shared", ["리플렉션으로 필드를 찾아요", "클래스를 고치지 않아요", "틀리면 실행해야 알아요"]),
        ("컴파일하면서 만들어요", "good", ["적고 읽는 코드가 생겨요", "@Serializable을 붙여요", "빠진 것을 컴파일러가 알려요"]),
    ],
    note="kotlinx.serialization은 오른쪽이에요.",
    desc="리플렉션으로 실행 중에 구조를 읽는 방식과 컴파일할 때 코드를 만드는 방식의 비교",
)

part.compare(
    "36-02_two-parts",
    "둘 다 있어야 돌아가요",
    [
        ("플러그인", "main", ["컴파일러에 붙어요", "적고 읽는 코드를 만들어요", "버전은 코틀린과 같게"]),
        ("라이브러리", "plan", ["실행할 때 일해요", "JSON으로 적고 읽어요", "버전은 따로 정해져요"]),
    ],
    note="플러그인을 빠뜨리면 컴파일은 되고 실행할 때 실패해요.",
    desc="직렬화에 필요한 컴파일러 플러그인과 실행 라이브러리의 역할과 버전",
)

part.chain(
    "36-02_decode",
    "글이 객체가 되기까지",
    [
        ("이름 맞추기", "모르는 이름이면 실패", "main"),
        ("타입 맞추기", "글자를 숫자로", "main"),
        ("빠진 것 채우기", "기본값도 없으면 실패", "plan"),
        ("init", "우리 규칙도 확인해요", "good"),
    ],
    note="네 단계를 다 지난 것만 객체가 돼요.",
    desc="JSON을 읽을 때 이름, 타입, 빠진 값, init 검사를 차례로 지나는 흐름",
)

part.rows(
    "36-02_failures",
    "실패의 모습을 알아 두면 덜 놀라요",
    [
        ("이름이 빠졌어요", "MissingFieldException", "bad"),
        ("모르는 이름이 있어요", "unknown key", "bad"),
        ("타입이 달라요", "어느 자리인지 알려 줘요", "now"),
        ("init이 거절했어요", "require의 IllegalArgumentException", "now"),
    ],
    note="네 가지 모두 IllegalArgumentException으로 잡혀요.",
    desc="역직렬화가 실패하는 네 가지 까닭과 나오는 예외",
    left=210,
)

part.compare(
    "36-03_versions",
    "앱과 서버는 같은 날 바뀌지 않아요",
    [
        ("옛 앱이 새 글을 읽어요", "now", ["처음 보는 이름이 와요", "ignoreUnknownKeys로", "건너뛰어요"]),
        ("새 앱이 옛 글을 읽어요", "plan", ["있어야 할 이름이 없어요", "기본값으로", "채워요"]),
    ],
    note="둘 다 준비해 두면 한쪽씩 올릴 수 있어요.",
    desc="옛 앱이 새 JSON을 읽을 때와 새 앱이 옛 JSON을 읽을 때 생기는 일과 대비",
)

part.pairs(
    "36-03_optional",
    "물음표가 있어도 빠지면 안 돼요",
    [
        ("꼭 있어야 해요", "val memo: String", "빠지면 오류", "now"),
        ("null이라도 있어야", "val memo: String?", "빠지면 오류", "bad"),
        ("없어도 돼요", "val memo: String? = null", "빠지면 null", "good"),
    ],
    note="빠져도 되는지는 물음표가 아니라 기본값이 정해요.",
    desc="널이 될 수 있는 프로퍼티와 기본값이 있는 프로퍼티가 JSON에서 빠졌을 때의 결과",
)

part.compare(
    "36-03_where",
    "어디에 적을까요?",
    [
        ("클래스에 적어요", "main", ["이름, 기본값, 빼기", "누가 읽든 늘 같아요", "@SerialName"]),
        ("Json에 적어요", "plan", ["너그러움, 줄 바꿈", "읽는 곳마다 달라요", "ignoreUnknownKeys"]),
    ],
    note="약속의 모양은 클래스에, 읽는 태도는 Json에 적어요.",
    desc="어노테이션으로 클래스에 적는 설정과 Json 빌더에 적는 설정의 구분",
)

part.pairs(
    "36-04_declared",
    "같은 값인데 이름표가 붙거나 안 붙어요",
    [
        ("카드로 알고 적으면", "encodeToString(card)", "type 없음", "now"),
        ("결제로 알고 적으면", "encodeToString<Payment>(card)", "type 있음", "good"),
    ],
    note="실제 타입이 아니라 코드에 적힌 타입을 봐요.",
    desc="선언된 타입이 CardPayment일 때와 Payment일 때 type이 붙는지의 차이",
)

part.chain(
    "36-04_find",
    "type을 보고 읽을 사람을 골라요",
    [
        ("type: card", "글에서 먼저 찾아요", "main"),
        ("이름표 목록", "card, cash, free", "plan"),
        ("CardPayment", "그 클래스로 읽어요", "good"),
    ],
    note="목록에 없는 이름이면 실패해요.",
    desc="JSON의 type 값으로 목록에서 하위 클래스를 찾아 역직렬화하는 흐름",
)

part.branch(
    "36-04_closed-open",
    "갈래의 목록은 누가 만드나요?",
    "갈래를 모두 알고 있나요?",
    [
        ("다 알아요", "sealed", "컴파일러가 목록을 만들어요", "good"),
        ("다른 모듈이 더해요", "SerializersModule", "우리가 하나씩 등록해요", "plan"),
    ],
    note="고를 수 있으면 sealed가 쉬워요.",
    desc="하위 타입을 모두 알면 sealed로, 아니면 모듈에 등록하는 선택",
)

part.branch(
    "36-05_choose",
    "직접 만들기 전에 쉬운 길부터",
    "글의 모양이 클래스와 어떻게 다른가요?",
    [
        ("이름만 달라요", "@SerialName", "만들 것이 없어요", "good"),
        ("값 하나예요", "글자 하나로", "#ff8c00처럼", "main"),
        ("모양이 달라요", "대리 클래스", "종이에 옮겨 적어요", "plan"),
    ],
    note="JSON만 살짝 다르면 변환기를 끼워요.",
    desc="클래스와 JSON의 차이에 따라 SerialName, 원시 직렬화기, 대리 클래스를 고르는 갈래",
)

part.chain(
    "36-05_surrogate",
    "모양이 맞는 종이에 옮겨 적어요",
    [
        ("OpenHours", "고칠 수 없는 클래스", "main"),
        ("HoursOnPaper", "open과 close만 있어요", "plan"),
        ("JSON", "플러그인이 적어요", "good"),
    ],
    note="읽을 때는 거꾸로 가요.",
    desc="원래 클래스를 대리 클래스로 바꾼 뒤 플러그인이 만든 직렬화기로 적는 흐름",
)

part.rows(
    "36-05_three",
    "직렬화기는 세 가지를 알아요",
    [
        ("descriptor", "글의 모양이 어떤지", "main"),
        ("serialize", "객체를 어떻게 적는지", "plan"),
        ("deserialize", "글에서 어떻게 되살리는지", "good"),
    ],
    note="JSON이라는 말은 어디에도 없어요. 형식은 따로예요.",
    desc="KSerializer가 정하는 세 가지: descriptor, serialize, deserialize",
    left=170,
)

part.rows(
    "36-06_same",
    "같은 기록을 형식만 바꿔 적었어요",
    [
        ("JSON", "52바이트 · 사람이 읽어요", "main"),
        ("CBOR", "45바이트 · 이름까지 담아요", "plan"),
        ("ProtoBuf", "24바이트 · 이름 대신 번호예요", "good"),
    ],
    note="클래스는 그대로예요. 형식만 갈아 끼워요.",
    desc="같은 Reading 객체를 세 형식으로 적었을 때의 크기와 특징",
    left=150,
)

part.compare(
    "36-06_numbers",
    "무엇으로 짝을 찾나요?",
    [
        ("JSON, CBOR", "main", ["이름으로 찾아요", "sensor를 place로 바꾸면", "못 읽어요"]),
        ("ProtoBuf", "plan", ["번호로 찾아요", "이름은 바꿔도 돼요", "번호를 다시 쓰면 안 돼요"]),
    ],
    note="무엇이 약속인지가 형식마다 달라요.",
    desc="JSON과 CBOR은 이름으로, ProtoBuf는 번호로 프로퍼티를 찾는 차이",
)

part.branch(
    "36-06_choose",
    "특별한 까닭이 없으면 JSON",
    "누가 읽나요?",
    [
        ("사람도, 웹도", "JSON", "안정적이고 어디나 있어요", "good"),
        ("프로그램끼리만", "ProtoBuf, CBOR", "작아요. 아직 실험적이에요", "plan"),
        ("설정 파일", "HOCON", "주석을 써요. JVM만 돼요", "shared"),
    ],
    note="작아서 얻는 것보다 읽기 어려워 잃는 것이 클 때가 많아요.",
    desc="읽는 쪽에 따라 JSON, ProtoBuf나 CBOR, HOCON을 고르는 갈래",
)

part.rows(
    "36-07_parts",
    "@Serializable 한 줄이 만드는 것",
    [
        ("Ticket.serializer()", "담당을 돌려줘요", "main"),
        ("Ticket$$serializer", "모양을 알고, 적고, 읽어요", "main"),
        ("write$Self", "객체 안에서 하나씩 적어요", "plan"),
        ("숨은 생성자", "온 것과 빠진 것을 따져요", "good"),
    ],
    note="이름은 지금 컴파일러의 것이에요. 부르지 않아요.",
    desc="플러그인이 Ticket 클래스에 더하는 네 가지",
    left=220,
)

part.chain(
    "36-07_mask",
    "무엇이 왔는지 불을 켜 둬요",
    [
        ("00", "아직 아무것도", "rest"),
        ("01", "movie가 왔어요", "main"),
        ("01 & 1", "꼭 필요한 건 왔어요", "good"),
        ("01 & 2 = 0", "seats는 기본값 1", "plan"),
    ],
    note="프로퍼티마다 스위치가 하나씩 있어요.",
    desc="역직렬화하며 받은 프로퍼티를 비트로 기록하고 생성자가 그것을 보고 기본값을 채우는 흐름",
)

part.rows(
    "36-07_distrust",
    "모르는 사람이 보낸 글이라면",
    [
        ("너무 커요", "읽기 전에 크기를 재요", "bad"),
        ("너무 깊어요", "400겹이 넘으면 거절해요", "good"),
        ("뜻이 이상해요", "init과 업무 규칙으로 봐요", "now"),
        ("오류 글이 새요", "입력이 그대로 들어가요", "bad"),
    ],
    note="라이브러리가 막아 주는 것은 두 번째뿐이에요.",
    desc="믿을 수 없는 입력을 읽을 때의 네 가지 위험과 대비",
    left=170,
)

part.rows(
    "36-99_map",
    "36 파트를 네 줄로",
    [
        ("적기 전에", "무엇이 약속인지 정해요", "main"),
        ("클래스", "@Serializable, @SerialName", "main"),
        ("Json", "너그러움을 한 번만 정해요", "plan"),
        ("받을 때", "실패를 값으로 바꿔요", "good"),
    ],
    note="직접 만드는 직렬화기는 그다음이에요.",
    desc="직렬화 파트의 네 줄 정리: 약속, 클래스 설정, Json 설정, 받는 쪽의 실패 처리",
    left=150,
)

part.chain(
    "36-99_inbox",
    "들어온 글을 두 번 걸러요",
    [
        ("글", "무엇이든 올 수 있어요", "bad"),
        ("DeliveryNote", "모양이 맞아요", "plan"),
        ("Delivery", "뜻도 맞아요", "good"),
    ],
    labels=("Json", "우리 규칙"),
    note="앱 안에서는 마지막 것만 써요.",
    desc="받은 글을 전송용 클래스로 읽고 규칙을 확인해 앱의 객체로 바꾸는 흐름",
)
