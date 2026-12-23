from kotlin_figure import Part

part = Part("14_프로퍼티·규약·위임")

part.chain(
    "14-10_hidden-helper",
    "by 뒤의 객체는 숨은 필드에 살아요",
    [
        ("profile.nickname", "평범하게 읽어요", "main"),
        ("getNickname()", "대신 물어봐요", "plan"),
        ("nickname$delegate", "진짜 값을 가져요", "good"),
    ],
    note="nickname이라는 필드는 어디에도 없어요.",
    desc="위임 프로퍼티를 읽으면 게터가 숨은 필드의 위임 객체에게 묻는 모습",
)

part.rows(
    "14-10_what-remains",
    "남는 것은 위임마다 달라요",
    [
        ("직접 만든 위임", "숨은 필드 + 이름표", "bad"),
        ("by map", "숨은 필드 + 이름표", "bad"),
        ("by lazy", "숨은 필드", "shared"),
        ("by ::다른프로퍼티", "숨은 필드도 없어요", "good"),
    ],
    note="이름표는 KProperty예요. 이름을 물을 때만 필요해요.",
    desc="위임의 종류에 따라 클래스에 남는 필드의 차이",
)

part.chain(
    "14-10_double-check",
    "lazy는 두 번 확인해요",
    [
        ("확인", "있으면 끝", "good"),
        ("잠그기", "한 스레드만", "shared"),
        ("다시 확인", "그새 생겼나", "main"),
        ("계산", "한 번만", "plan"),
    ],
    note="값이 생긴 뒤에는 첫 칸에서 끝나요. 자물쇠도 안 써요.",
    desc="lazy가 값을 확인하고, 잠그고, 다시 확인하고, 계산하는 순서",
)
