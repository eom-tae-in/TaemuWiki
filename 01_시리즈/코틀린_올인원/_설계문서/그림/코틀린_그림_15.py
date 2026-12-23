from kotlin_figure import Part

part = Part("15_제네릭")

part.pairs(
    "15-08_variance-to-java",
    "in과 out은 자바의 ?로 번역돼요",
    [
        ("받을 때 out", "List<Item>", "? extends Item", "main"),
        ("받을 때 in", "Sink<Pen>", "? super Pen", "shared"),
        ("돌려줄 때", "List<Item>", "Item 그대로", "good"),
        ("고칠 수 있는 것", "MutableList<Item>", "Item 그대로", "rest"),
    ],
    note="자바에는 선언하는 곳의 in과 out이 없어서 쓰는 곳에 적어요.",
    desc="코틀린의 변성이 자바 시그니처의 와일드카드로 바뀌는 네 가지 경우",
)

part.branch(
    "15-08_when-wildcard",
    "넓힐 수 있을 때만 ?를 붙여요",
    "out 자리에 온 타입이…",
    [
        ("? extends Item", "open이에요", "하위 타입이 있어요", "main"),
        ("Pen 그대로", "final이에요", "하위 타입이 없어요", "good"),
    ],
    note="자바 쪽 코드를 덜 번거롭게 하려는 규칙이에요.",
    desc="타입 인자가 open인지 final인지에 따라 와일드카드가 붙는지 갈리는 모습",
)

part.chain(
    "15-08_bridge",
    "다리가 옛 모양을 새 모양으로 이어요",
    [
        ("Source로 부름", "Object next()", "rest"),
        ("다리 메서드", "그대로 넘겨요", "plan"),
        ("내가 쓴 것", "Pen next()", "good"),
    ],
    note="다리는 컴파일러가 만들고 호출 기록에도 보여요.",
    desc="Object를 돌려주는 다리 메서드가 Pen을 돌려주는 진짜 메서드로 이어 주는 모습",
)
