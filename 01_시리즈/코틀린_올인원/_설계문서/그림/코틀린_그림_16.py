from kotlin_figure import Part

part = Part("16_확장과_수신_객체")

part.pairs(
    "16-10_receiver-first",
    "점 앞의 값이 첫 번째 인자예요",
    [
        ("부르기", '"가 나".firstWord()', 'firstWord(글)', "main"),
        ("프로퍼티", '"가 나".wordCount', "getWordCount(글)", "main"),
        ("클래스 안의 확장", "line.stamped()", "stamped(line)", "shared"),
        ("컨텍스트 매개변수", '"하루".greeting()', "clock이 먼저", "plan"),
    ],
    note="String 클래스에는 아무것도 더하지 않았어요.",
    desc="확장 함수의 호출이 JVM에서 첫 인자를 받는 메서드 호출로 바뀌는 네 경우",
)

part.compare(
    "16-10_static-choice",
    "확장은 적힌 타입을 보고 골라요",
    [
        ("멤버 함수", "good", ["실제 객체에게 물어요", "Circle이면 원"]),
        ("확장 함수", "bad", ["컴파일할 때 정해져요", "Shape라고 적혔으면 도형"]),
    ],
    note="명령도 달라요. 멤버는 invokevirtual, 확장은 invokestatic이에요.",
    desc="멤버 함수는 실행할 때 실제 타입으로, 확장 함수는 컴파일할 때 선언 타입으로 고르는 차이",
)

part.chain(
    "16-10_file-to-class",
    "클래스 이름은 파일이 정해요",
    [
        ("TextTools.kt", "cut()", "rest"),
        ("@file:JvmName", "이름을 고정해요", "plan"),
        ("TextTools", "shorten()", "good"),
    ],
    note="적지 않으면 TextToolsKt가 돼요.",
    desc="파일 이름과 JvmName 어노테이션이 자바에서 보이는 클래스와 메서드 이름을 정하는 모습",
)
