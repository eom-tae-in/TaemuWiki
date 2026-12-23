// 노트: 15-03_변성(out과_in)
package core.generics.errors

// region variance-rules
open class Animal(val name: String)

class Cat(name: String) : Animal(name)

val cats: MutableList<Cat> = mutableListOf(Cat("나비"))
val animals: MutableList<Animal> = cats // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)

interface Shelter<out T> {
    fun next(): T
    fun accept(animal: T) // ❌ 컴파일 오류(TYPE_VARIANCE_CONFLICT_ERROR)
}

interface Clinic<in T> {
    fun treat(patient: T): String
    val last: T // ❌ 컴파일 오류(TYPE_VARIANCE_CONFLICT_ERROR)
}

fun narrow(clinic: Clinic<Cat>): Clinic<Animal> = clinic // ❌ 컴파일 오류(RETURN_TYPE_MISMATCH)
// endregion
