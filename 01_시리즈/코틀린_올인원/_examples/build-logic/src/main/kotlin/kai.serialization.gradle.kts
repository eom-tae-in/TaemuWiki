// kotlinx.serialization 컴파일러 플러그인. 버전은 코틀린과 같아야 하므로 build-logic에서 함께 가져온다.
// 한 모듈짜리 프로젝트라면 plugins { kotlin("plugin.serialization") version "<코틀린 버전>" } 한 줄로 충분하다.

plugins {
    id("org.jetbrains.kotlin.plugin.serialization")
}
