// 01-01 CPU·메모리·저장장치 — 장난감 컴퓨터 모형
// CPU 하나(누산기 + 프로그램 카운터)와 메모리 칸 8개로 이루어진, 실제 컴퓨터를 아주 작게 줄인 모형이에요.
// 명령어 형식(세 자리 숫자)은 이 예제에서 정한 것이고, 실제 CPU의 명령어 집합과는 달라요.
package core.foundations.computer

// region encoding
// 명령어 하나는 세 자리 숫자다. 백의 자리 = 무엇을 할지(연산 코드), 나머지 두 자리 = 몇 번 칸인지(주소).
const val HALT = 0    // 000: 멈춘다
const val LOAD = 1    // 1xx: xx번 칸의 값을 누산기로 읽어 온다
const val ADD = 2     // 2xx: xx번 칸의 값을 누산기에 더한다
const val STORE = 3   // 3xx: 누산기의 값을 xx번 칸에 쓴다
// endregion

// region program
/** 5번 칸과 6번 칸을 더해 7번 칸에 쓰는 프로그램. 명령어(0~3번 칸)와 데이터(5~7번 칸)가 같은 메모리에 있다. */
fun addProgram(): IntArray = intArrayOf(
    105,  // 0번 칸: LOAD 5  — 5번 칸의 값을 누산기로
    206,  // 1번 칸: ADD 6   — 6번 칸의 값을 누산기에 더한다
    307,  // 2번 칸: STORE 7 — 누산기의 값을 7번 칸에 쓴다
    0,    // 3번 칸: HALT    — 멈춘다
    0,    // 4번 칸: 비어 있음
    20,   // 5번 칸: 데이터
    22,   // 6번 칸: 데이터
    0,    // 7번 칸: 결과가 들어갈 자리
)
// endregion

/** 명령어 하나를 실행한 직후의 상태 기록. pc는 방금 실행한 명령어의 주소예요. */
data class Step(val pc: Int, val instruction: String, val accumulator: Int, val memory: List<Int>)

fun describeInstruction(code: Int): String = when (code / 100) {
    HALT -> "HALT"
    LOAD -> "LOAD ${code % 100}"
    ADD -> "ADD ${code % 100}"
    STORE -> "STORE ${code % 100}"
    else -> "?? $code"
}

// region cycle
fun execute(memory: IntArray, maxSteps: Int = 100): List<Step> {
    val steps = mutableListOf<Step>()
    var pc = 0            // 프로그램 카운터: 다음에 읽을 명령어의 주소
    var accumulator = 0   // 누산기: CPU 안에 있는 작은 저장 칸(레지스터)
    while (steps.size < maxSteps) {
        val at = pc
        val code = memory[pc]          // ① 인출: pc번 칸에서 명령어를 읽는다
        val op = code / 100            // ② 해독: 무엇을 할지
        val address = code % 100       //         어느 칸에 할지
        pc += 1                        //    다음 명령어를 가리키게 해 둔다
        when (op) {                    // ③ 실행
            LOAD -> accumulator = memory[address]
            ADD -> accumulator += memory[address]
            STORE -> memory[address] = accumulator
            HALT -> {
                steps += Step(at, "HALT", accumulator, memory.toList())
                return steps
            }
            else -> error("알 수 없는 명령어 $code (주소 $at)")
        }
        steps += Step(at, describeInstruction(code), accumulator, memory.toList())
    }
    error("$maxSteps 단계 안에 멈추지 않았어요")
}
// endregion

// region boot
/** 저장장치에 있는 프로그램 이미지를 메모리로 복사한다. CPU는 메모리에 있는 것만 읽을 수 있다. */
fun boot(storage: List<Int>): IntArray = storage.toIntArray()
// endregion

// region boot-and-run
fun bootAndRun(): Pair<List<Int>, List<Int>> {
    val storage = addProgram().toList()   // 저장장치: 전원이 꺼져도 남는다
    val memory = boot(storage)            // 전원을 켜면 프로그램을 메모리로 복사한다
    execute(memory)                       // CPU가 메모리에서 명령어를 하나씩 읽어 실행한다
    return storage to memory.toList()     // 바뀐 것은 메모리뿐이다. 저장장치에 다시 쓰지 않았다
}
// endregion

// region broken-program
/** HALT를 빠뜨린 프로그램. 3번 칸에 데이터(905)가 있어서 CPU는 그것도 명령어로 읽으려 한다. */
fun programWithoutHalt(): IntArray = intArrayOf(
    105,  // LOAD 5
    206,  // ADD 6
    307,  // STORE 7
    905,  // 원래는 데이터였던 값 — CPU는 이것이 데이터인지 모른다
    0, 20, 22, 0,
)
// endregion
