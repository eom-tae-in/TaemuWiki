"""48 코드 생성 파트의 그림이에요. 결과는 _examples/codegen-lab을 Kotlin 2.5.0, KSP 2.3.16으로 돌려 본 거예요."""
from kotlin_figure import Part

part = Part("48_코드_생성")

part.chain(
    "48-01_when",
    "빌드에서 실행까지, 끼어드는 자리가 달라요",
    [
        ("컴파일 전", "KSP, kapt가 파일을 써요", "main"),
        ("컴파일 중", "플러그인이 고쳐요", "plan"),
        ("실행 중", "리플렉션이 읽고 불러요", "now"),
    ],
    note="앞에서 할수록 빨리 틀리고, 실행할 때 할 일이 없어요.",
    desc="KSP와 kapt는 컴파일 전, 컴파일러 플러그인은 컴파일 중, 리플렉션은 실행 중에 일하는 순서",
    height=70,
)

part.rows(
    "48-01_first-call",
    "리플렉션은 첫 부름에 값을 치러요",
    [
        ("리플렉션의 첫 부름", "약 250ms", "bad"),
        ("만든 함수의 첫 부름", "약 3ms", "good"),
        ("리플렉션, 그다음부터", "약 370ns", "now"),
        ("만든 함수, 그다음부터", "약 68ns", "good"),
    ],
    note="Apple M1, JDK 21에서 다섯 번씩 재서 모두 비슷했어요.",
    desc="toMap을 리플렉션으로 할 때와 만들어진 함수로 할 때의 걸린 시간",
    left=240,
)

part.rows(
    "48-01_can-see",
    "무엇까지 보고, 무엇까지 바꾸나요",
    [
        ("리플렉션", "컴파일된 클래스를 읽어요. 못 바꿔요", "now"),
        ("kapt", "자바로 옮긴 사본만 봐요. 새 파일만 써요", "shared"),
        ("KSP", "코틀린 선언을 봐요. 새 파일만 써요", "main"),
        ("컴파일러 플러그인", "함수 속까지 봐요. 고칠 수도 있어요", "plan"),
    ],
    note="아래로 갈수록 할 수 있는 일이 많고, 만들기도 어려워요.",
    desc="네 가지 방식이 볼 수 있는 범위와 바꿀 수 있는 범위",
    left=200,
)

part.rows(
    "48-01_mistake",
    "잘못 붙인 스티커를 언제 아나요",
    [
        ("리플렉션", "그 줄이 실행될 때", "bad"),
        ("KSP와 kapt", "빌드할 때, 파일과 줄까지", "good"),
        ("컴파일러 플러그인", "빌드할 때. 검사까지 만들면 편집기에서도", "good"),
    ],
    note="실행할 때 아는 실수는 테스트가 그 줄을 지나야 드러나요.",
    desc="방식마다 실수를 알게 되는 시점",
    left=200,
)

part.branch(
    "48-01_choose",
    "위에서부터 차례로 물어요",
    "되풀이하는 코드를 없애고 싶어요",
    [
        ("세 곳쯤이에요", "손으로 적기", "읽기도 가장 쉬워요", "good"),
        ("이미 있는 도구가 있어요", "그 도구 쓰기", "직렬화, Room, Spring", "good"),
        ("새 파일이면 돼요", "KSP", "선언을 읽고 써요", "main"),
        ("있는 코드를 바꿔야 해요", "컴파일러 플러그인", "마지막 수단이에요", "bad"),
    ],
    note="실행할 때 정해지는 클래스를 다뤄야 하면 리플렉션이에요.",
    desc="되풀이하는 코드를 없애는 방법을 고르는 차례",
)

part.chain(
    "48-02_flow",
    "읽고, 새 파일을 쓰고, 함께 컴파일해요",
    [
        ("Coffee.kt", "@ToMap을 붙였어요", "rest"),
        ("프로세서", "선언을 읽어요", "main"),
        ("새 파일", "toMap()이 들어요", "good"),
        ("컴파일러", "둘을 함께", "shared"),
    ],
    note="Coffee.kt는 한 글자도 바뀌지 않아요.",
    desc="소스를 프로세서가 읽고 새 파일을 만들어 원래 소스와 함께 컴파일하는 순서",
    height=70,
)

part.rows(
    "48-02_modules",
    "모듈은 셋이에요",
    [
        ("annotations", "스티커 @ToMap", "shared"),
        ("processor", "스티커를 찾아 파일을 쓰는 코드", "main"),
        ("app", "스티커를 붙이고 만들어진 함수를 불러요", "good"),
    ],
    note="processor는 빌드할 때만 일해요. 앱에는 들어가지 않아요.",
    desc="KSP 예제의 세 모듈과 하는 일",
    left=170,
)

part.rows(
    "48-02_symbols",
    "소스의 조각마다 짝이 되는 심볼이 있어요",
    [
        ("class Coffee", "KSClassDeclaration", "main"),
        ("val name: String", "KSValueParameter", "main"),
        ("String", "KSTypeReference. resolve()로 뜻을 풀어요", "now"),
        ("함수의 본문", "없어요. KSP는 선언까지만 보여 줘요", "rest"),
    ],
    note="심볼은 소스의 모양을 그대로 따라가요.",
    desc="코틀린 소스의 조각과 그것을 나타내는 KSP 심볼 타입",
    left=190,
)

part.chain(
    "48-02_rounds",
    "새 파일이 없을 때까지 다시 돌아요",
    [
        ("첫째 라운드", "Shelf는 미뤄요", "now"),
        ("둘째 라운드", "Shelf도 이제 써요", "main"),
        ("셋째 라운드", "새 파일이 없어 끝나요", "good"),
    ],
    note="Shelf는 첫째 라운드가 만드는 MappedType을 기다려요.",
    desc="첫 라운드에 미룬 심볼을 다음 라운드에서 처리하는 순서",
    height=70,
)

part.compare(
    "48-02_incremental",
    "Coffee.kt 하나를 고치면 누구를 다시 읽나요",
    [
        ("파일마다 따로 (isolating)", "good", ["CoffeeToMap.kt만 이어져 있어요", "Coffee만 다시 읽어요"]),
        ("한 파일에 모음 (aggregating)", "now", ["MappedType.kt가 셋에 이어져요", "Coffee, Guest, Shelf 모두 읽어요"]),
    ],
    note="모으는 출력 하나를 켰더니 셋을 모두 다시 처리했어요.",
    desc="격리 출력과 모으는 출력에서 파일 하나를 고쳤을 때 다시 처리하는 범위",
)

part.rows(
    "48-02_version",
    "버전 이름을 보면 세대를 알아요",
    [
        ("2.2.20-2.0.4", "앞이 코틀린 버전. 딱 맞춰야 해요", "rest"),
        ("2.3.16", "KSP만의 버전. 따로 올려요", "good"),
    ],
    note="2.3.0부터 바뀌었어요. 옛 KSP1은 이때 물러났어요.",
    desc="코틀린 버전이 붙은 옛 KSP 버전과 따로 매기는 새 KSP 버전",
    left=190,
)

part.chain(
    "48-03_road",
    "코틀린을 자바인 척 옮겨서 건네요",
    [
        ("Coffee.kt", "코틀린 소스", "rest"),
        ("Coffee.java", "속이 빈 사본", "now"),
        ("자바 프로세서", "사본을 읽어요", "shared"),
        ("새 자바 파일", "함께 컴파일", "good"),
    ],
    note="속이 빈 사본을 스텁이라고 불러요. 이것을 만드는 값이 비싸요.",
    desc="kapt가 코틀린 소스를 자바 스텁으로 옮긴 뒤 자바 어노테이션 프로세서를 돌리는 순서",
    height=70,
)

part.pairs(
    "48-03_lost",
    "자바로 옮기면서 잃는 것",
    [
        ("기본값", "copies: Int = 2", "int copies\n기본값이 있는지 몰라요", "bad"),
        ("안쪽의 null", "sizes: List<Int?>", "List<Integer>\nnull이 있는지 몰라요", "bad"),
        ("값 클래스", "val total: UInt", "getter가\n사본에 없어요", "bad"),
    ],
    note="자바 문법에 없는 것은 옮길 수가 없어요.",
    desc="코틀린 선언이 자바 스텁이 되면서 사라지는 정보",
)

part.rows(
    "48-03_tasks",
    "Gradle 태스크로 보면 하나가 더 많아요",
    [
        ("kapt", "스텁 만들기, 프로세서, 컴파일", "now"),
        ("KSP", "프로세서, 컴파일", "good"),
    ],
    note="kapt가 하나라도 남은 모듈은 스텁을 계속 만들어요.",
    desc="kapt와 KSP가 컴파일까지 거치는 Gradle 태스크",
    left=130,
)

part.branch(
    "48-03_choose",
    "라이브러리마다 이렇게 물어요",
    "kapt(…) 한 줄을 만났어요",
    [
        ("KSP를 지원해요", "ksp(…)로 바꾸기", "대부분 이 한 단어로 끝나요", "good"),
        ("다른 도구로 바꿀 수 있어요", "갈아타기", "코틀린을 아는 라이브러리로", "main"),
        ("둘 다 안 돼요", "그 모듈만 kapt로", "작은 모듈로 떼어 놔요", "now"),
    ],
    note="kapt와 KSP는 한 모듈에서도 함께 돌아요.",
    desc="kapt로 적힌 의존성을 옮기는 방법을 고르는 차례",
)

part.compare(
    "48-03_agp",
    "안드로이드 빌드 도구 9부터 자리가 바뀌었어요",
    [
        ("그전", "rest", ["코틀린 플러그인을 따로 넣어요", "kotlin-kapt를 써요"]),
        ("AGP 9.0부터", "now", ["코틀린이 들어 있어요", "kotlin-kapt는 못 써요", "legacy-kapt가 대신해요"]),
    ],
    note="legacy-kapt는 옮길 때까지 버티는 자리예요.",
    desc="AGP 9.0 전후로 안드로이드 모듈에서 kapt를 쓰는 방법의 차이",
)

part.rows(
    "48-04_what",
    "이름마다 하는 일이 하나씩이에요",
    [
        ("all-open", "final을 떼요", "main"),
        ("no-arg", "빈 생성자를 더해요", "main"),
        ("SAM-with-receiver", "람다의 it을 this로 바꿔요", "main"),
        ("serialization", "변환 함수를 클래스에 넣어요", "main"),
        ("power-assert", "실패 메시지에 중간값을 그려요", "main"),
    ],
    note="소스에는 흔적이 없어요. 빌드 파일을 봐야 알아요.",
    desc="공식 컴파일러 플러그인 다섯이 바꾸는 것",
    left=220,
)

part.compare(
    "48-04_open",
    "스티커가 붙은 클래스만 열려요",
    [
        ("@Extendable class OrderService", "good", ["클래스와 함수가 open", "스프링이 상속할 수 있어요"]),
        ("class Receipt", "rest", ["그대로 final", "아무 일도 없어요"]),
    ],
    note="같은 모듈의 두 클래스를 리플렉션으로 확인했어요.",
    desc="all-open 플러그인이 어노테이션이 붙은 클래스만 여는 비교",
)

part.pairs(
    "48-04_noarg",
    "빈 생성자로 만들면 아무 값도 없어요",
    [
        ("문자열", "val name: String", "null\nString인데도요", "bad"),
        ("숫자", "val visits: Int", "0", "now"),
        ("초기화", "val label = \"$name 님\"", "null\n이 줄이 안 돌았어요", "bad"),
    ],
    note="라이브러리가 곧바로 값을 채워 넣는다는 약속이에요.",
    desc="no-arg 플러그인이 만든 생성자로 객체를 만들었을 때의 프로퍼티 값",
)

part.rows(
    "48-04_wrap",
    "스프링과 JPA용은 묶음이에요",
    [
        ("plugin.spring", "all-open + 스프링의 스티커 목록", "good"),
        ("plugin.jpa", "all-open + no-arg + JPA의 스티커 목록", "good"),
    ],
    note="@Service나 @Entity를 우리가 적어 줄 필요가 없어요.",
    desc="kotlin-spring과 kotlin-jpa 플러그인이 감싸고 있는 것",
    left=190,
)

part.branch(
    "48-04_choose",
    "겪는 증상에서 거꾸로 찾아요",
    "라이브러리가 우리 클래스를 거절해요",
    [
        ("상속을 못 한대요", "all-open", "스프링용도 있어요", "main"),
        ("빈 생성자가 없대요", "no-arg", "JPA용도 있어요", "main"),
        ("Serializer가 없대요", "serialization", "플러그인을 빠뜨렸어요", "main"),
        ("자바 getter가 안 보여요", "lombok", "자바가 Lombok일 때", "now"),
    ],
    note="메시지는 플러그인 이름을 안 알려 줘요.",
    desc="오류 증상별로 필요한 공식 컴파일러 플러그인",
)

part.chain(
    "48-05_two-stages",
    "앞에서 이름을 만들고, 뒤에서 속을 채워요",
    [
        ("소스", "@ToMap만 있어요", "rest"),
        ("앞쪽 (FIR)", "toMap() 이름", "main"),
        ("뒤쪽 (IR)", "toMap() 본문", "plan"),
        ("Coffee.class", "toMap() 포함", "good"),
    ],
    note="이름이 먼저 있어야 다른 코드가 toMap()을 부를 수 있어요.",
    desc="컴파일러 플러그인이 FIR 단계에서 선언을, IR 단계에서 본문을 만드는 순서",
    height=70,
)

part.compare(
    "48-05_half",
    "한쪽만 있으면 이렇게 멈춰요",
    [
        ("본문만 채우기", "bad", ["이름이 없어요", "Unresolved reference 'toMap'"]),
        ("이름만 만들기", "bad", ["속이 없어요", "Function has no body"]),
    ],
    note="등록하는 줄을 하나씩 지우고 돌려 봤어요.",
    desc="앞쪽 확장이나 뒤쪽 확장 하나만 등록했을 때의 오류",
)

part.rows(
    "48-05_points",
    "앞쪽에서 끼어들 수 있는 자리",
    [
        ("AdditionalCheckers", "검사를 더해요", "good"),
        ("DeclarationGeneration", "함수, 클래스를 만들어요", "main"),
        ("StatusTransformer", "open 같은 상태를 바꿔요", "main"),
        ("SupertypeGeneration", "상위 타입을 더해요", "main"),
    ],
    note="뒤쪽의 자리는 IrGenerationExtension 하나예요.",
    desc="FIR 확장점 가운데 자주 쓰는 넷과 하는 일",
    left=250,
)

part.rows(
    "48-05_breaks",
    "우리 예제도 옛 컴파일러에서는 안 돼요",
    [
        ("2.2.0", "pluginId가 아직 없어요", "bad"),
        ("2.3.0", "finderForBuiltins()가 아직 없어요", "bad"),
        ("2.4.0부터", "2.5.0까지 그대로 돌아요", "good"),
    ],
    note="50줄 남짓한 플러그인이 1년 반 사이에 겪은 일이에요.",
    desc="예제 플러그인이 쓰는 API가 코틀린 버전마다 있는지 없는지",
    left=170,
)

part.branch(
    "48-05_choose",
    "만들기 전에 세 번 물어요",
    "컴파일러 플러그인을 만들까요",
    [
        ("새 파일이면 충분해요", "KSP", "버전 걱정이 훨씬 적어요", "good"),
        ("검사만 하고 싶어요", "린터", "detekt나 Android lint", "good"),
        ("있는 플러그인이 해 줘요", "그것 쓰기", "공식 목록부터 봐요", "good"),
        ("셋 다 아니에요", "만들기", "고칠 사람부터 정해요", "bad"),
    ],
    note="공식 문서도 마지막 수단이라고 적어요.",
    desc="컴파일러 플러그인을 직접 만들기 전에 확인할 대안",
)

part.rows(
    "48-99_map",
    "만들 것의 자리를 보면 도구가 정해져요",
    [
        ("소스 옆의 새 파일", "KSP. 남은 옛 도구는 kapt", "main"),
        ("클래스 안", "컴파일러 플러그인. 공식부터 찾아요", "plan"),
        ("미리 만들 수 없는 것", "리플렉션. 실행할 때 읽어요", "now"),
    ],
    note="세 곳쯤이면 손으로 적는 것이 답이에요.",
    desc="만들 코드가 놓일 자리에 따라 고르는 도구",
    left=210,
)

part.rows(
    "48-99_new-field",
    "Coffee에 hot 칸을 더하고 toMap()을 불렀어요",
    [
        ("손으로 적은 함수", "hot이 없어요. 아무 말도 없어요", "bad"),
        ("KSP와 kapt", "새 파일을 다시 써서 hot이 있어요", "good"),
        ("컴파일러 플러그인", "클래스 안의 함수에 hot이 있어요", "good"),
        ("리플렉션", "실행할 때 읽어서 hot이 있어요", "good"),
    ],
    note="toMap()을 고친 사람은 없어요. 칸만 하나 더했어요.",
    desc="클래스에 프로퍼티를 더했을 때 방식마다 toMap 결과에 나타나는지",
    left=200,
)
