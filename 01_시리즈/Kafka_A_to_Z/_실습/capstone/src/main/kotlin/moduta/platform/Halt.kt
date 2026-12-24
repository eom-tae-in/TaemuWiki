package moduta.platform

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component

/** 실습용. 정해 둔 자리에 오면 뒷정리 없이 죽어요. kill -9를 그 자리에서 맞은 것과 같아요. */
@Component
class Halt(@Value("\${moduta.halt-at}") private val point: String) {
    fun at(here: String) { if (here == point) { println("여기서 죽어요: $here"); System.out.flush(); Runtime.getRuntime().halt(137) } }
}
