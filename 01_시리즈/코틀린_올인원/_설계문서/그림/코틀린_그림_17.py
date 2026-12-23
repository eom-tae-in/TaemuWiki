from kotlin_figure import Part

part = Part("17_inline_함수")

part.compare(
    "17-07_before-after",
    "부르는 대신 베껴 넣어요",
    [
        ("보통 함수", "bad", ["상자(Ref)를 만들어요", "람다 객체를 만들어요", "숫자마다 invoke를 불러요"]),
        ("inline 함수", "good", ["반복문이 그대로 있어요", "객체가 하나도 없어요", "sum은 그냥 int예요"]),
    ],
    note="결과는 같아요. 만들어진 명령만 달라요.",
    desc="같은 일을 보통 함수와 inline 함수로 했을 때 만들어지는 것의 차이",
)

part.chain(
    "17-07_fake-lines",
    "베낀 줄은 파일 끝 뒤의 번호를 받아요",
    [
        ("원래 줄", "35번 줄", "rest"),
        ("베낀 곳", "47번으로 적혀요", "bad"),
        ("대응표", "47은 35예요", "plan"),
        ("IDE", "35로 보여 줘요", "good"),
    ],
    note="파일은 41줄인데 오류 목록에는 47이 나와요.",
    desc="inline으로 복사된 코드의 줄 번호가 파일 길이를 넘고 대응표로 되찾는 과정",
)

part.pairs(
    "17-07_reified",
    "T 자리에 진짜 타입을 적어 넣어요",
    [
        ("함수 원본", "this is T", "표시만 있어요", "rest"),
        ("부른 자리", "value.isA<String>()", "String인지 봐요", "good"),
    ],
    note="그래서 자바는 reified 함수를 부르지 못해요.",
    desc="reified 타입 매개변수가 부른 자리에서 실제 타입의 instanceof로 바뀌는 모습",
)
