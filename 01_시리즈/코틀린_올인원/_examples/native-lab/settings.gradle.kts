// 노트: 43-01~43-08, 43-99, 45-03, 45-99. 가상 머신 없이 도는 코틀린을 맥에서 만들고 돌려 보는 독립 프로젝트.
// 실행: ../gradlew -p . check
// 애플 실리콘 맥과 Xcode가 있어야 한다. xcode-select가 Xcode를 가리키지 않으면
// DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer 를 앞에 붙인다. 처음 한 번은 컴파일러(1.8GB)를 내려받는다.
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories { mavenCentral() }
}

rootProject.name = "native-lab"

include("hello")   // 43-01 실행 파일 하나를 만들고 열어 보기
include("targets") // 43-02 다른 컴퓨터용으로 만들기
include("memory")  // 43-03 가비지 컬렉션과 새는 메모리
include("threads") // 43-04 스레드 여럿과 디스패처
include("scale")   // 43-05 C로 된 저울 라이브러리 부르기
include("shop")    // 43-06 Swift와 주고받기
include("receipt") // 43-07 실행 파일, 라이브러리, 프레임워크
include("crash")   // 43-08 디버거와 스택 트레이스
include("board")   // 45-03 아이폰 앱에 붙이는 공유 모듈. 앱은 board/iosApp에 있다
include("printer") // 44-03의 expect에 네이티브의 actual을 이어 본다
include("line")    // 45-99 규칙 하나를 JVM과 Swift에서
include("closing") // 43-99 마감 정산 도구
