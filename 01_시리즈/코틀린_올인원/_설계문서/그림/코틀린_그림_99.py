"""99 레퍼런스 파트의 그림이에요. 결과는 _examples/java-interop의 PairsTest가 근거예요."""
from kotlin_figure import Part

part = Part("99_레퍼런스")

part.rows(
    "99-03_three-kinds",
    "옮길 때 조심할 것은 맨 아래 하나예요",
    [
        ("모양만 달라요", "switch는 when, 삼항은 if", "good"),
        ("문법이 대신해요", "Optional은 ?. 과 ?:", "main"),
        ("뜻이 달라요", "==, split, remove", "bad"),
    ],
    note="위의 둘은 틀리면 컴파일러가 알려 줘요. 맨 아래는 조용히 달라져요.",
    desc="자바 코드를 코틀린으로 옮길 때 만나는 세 종류. 모양만 다른 것, 문법이 대신하는 것, 뜻이 다른 것",
)

part.compare(
    "99-03_same-look",
    "똑같이 적었는데 결과가 달라요",
    [
        ("자바", "rest", ["== : 같은 객체인지", "split: 정규식, 끝의 빈칸 버림", "remove(1): 1번 자리를 지움"]),
        ("코틀린", "main", ["== : 내용이 같은지", "split: 글자 그대로, 빈칸 남김", "remove(1): 값 1을 지움"]),
    ],
    note="오류가 안 나요. 테스트가 없으면 배포한 뒤에 알게 돼요.",
    desc="자바와 코틀린에서 ==, split, remove가 하는 일의 차이",
)

part.branch(
    "99-03_where-static-goes",
    "static이던 것은 넷 중 한 곳으로 가요",
    "이 static은 무엇인가요?",
    [
        ("최상위 함수나 확장 함수", "도우미 함수", "클래스가 필요 없어요", "main"),
        ("companion object", "만드는 함수", "Order.of(…)처럼 써요", "shared"),
        ("const val", "바뀌지 않는 값", "기본 타입과 글만 돼요", "good"),
        ("object", "하나뿐인 객체", "싱글턴을 대신해요", "plan"),
    ],
    note="코틀린에는 static이라는 낱말이 없어요.",
    desc="자바의 static 멤버를 쓰임에 따라 최상위 함수, companion object, const val, object로 옮기는 갈림길",
)

part.timeline(
    "99-03_one-by-one",
    "스트림은 하나씩, 컬렉션은 단계씩 해요",
    [
        ("자바 스트림", [(0, 1, "거르기 1", "main"), (1, 2, "바꾸기 1", "shared"), (2, 3, "거르기 2", "main"), (3, 4, "바꾸기 2", "shared")]),
        ("코틀린 List", [(0, 1, "거르기 1", "main"), (1, 2, "거르기 2", "main"), (2, 3, "바꾸기 1", "shared"), (3, 4, "바꾸기 2", "shared")]),
    ],
    4,
    note="스트림처럼 하려면 asSequence()를 붙여요.",
    desc="원소 둘을 거르고 바꿀 때 자바 스트림과 코틀린 컬렉션이 일하는 순서의 비교",
    unit="번째",
)

part.compare(
    "99-03_group-order",
    "묶은 뒤의 순서도 달라요",
    [
        ("자바 groupingBy", "rest", ["감, 포도, 귤, 사과, 바나나", "해시값이 정한 순서예요"]),
        ("코틀린 groupBy", "good", ["바나나, 사과, 감, 포도, 귤", "처음 나온 순서예요"]),
    ],
    note="넣은 순서는 바나나, 사과, 감, 포도, 귤이에요.",
    desc="같은 목록을 묶었을 때 자바의 HashMap 순서와 코틀린의 처음 나온 순서의 비교",
)

part.compare(
    "99-03_future-to-suspend",
    "기다리는 코드는 줄이 아니라 모양을 옮겨요",
    [
        ("자바", "rest", ["일을 스레드에 맡겨요", "끝나면 할 일을 이어 붙여요", "멈추기와 오류를 따로 챙겨요"]),
        ("코틀린", "main", ["기다리는 함수에 suspend", "위에서 아래로 그냥 적어요", "감싼 스코프가 함께 멈춰요"]),
    ],
    note="thenCombine을 async로 바꾸는 것은 그다음이에요.",
    desc="CompletableFuture로 이어 붙인 자바 코드와 중단 함수로 순서대로 적은 코틀린 코드의 비교",
)
