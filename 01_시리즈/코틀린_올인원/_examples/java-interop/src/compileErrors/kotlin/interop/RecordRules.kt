// 노트: 40-09_jvmTarget과_툴체인
// 컴파일 옵션: -jvm-target=11
package interop.errors.records

// region record
@JvmRecord // ❌ 컴파일 오류(JVM_RECORDS_ILLEGAL_BYTECODE_TARGET)
data class Seat(val row: Int, val name: String)
// endregion
