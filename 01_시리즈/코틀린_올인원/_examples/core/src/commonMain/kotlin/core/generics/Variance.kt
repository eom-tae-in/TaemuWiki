// 노트: 15-03_변성(out과_in)
package core.generics

// region animals
open class Animal(val name: String)

class Cat(name: String) : Animal(name) {
    fun purr(): String = "$name: 가르릉"
}

class Dog(name: String) : Animal(name)
// endregion

// region covariant
fun rollCall(animals: List<Animal>): String = animals.joinToString { it.name }

fun rollCallExample(): String {
    val cats: List<Cat> = listOf(Cat("나비"), Cat("보리"))
    return rollCall(cats)
}
// endregion

// region hole
fun addDog(animals: MutableList<Animal>) {
    animals += Dog("바둑이")
}

fun forcedHole(): List<String> {
    val cats: MutableList<Cat> = mutableListOf(Cat("나비"))
    @Suppress("UNCHECKED_CAST")
    addDog(cats as MutableList<Animal>)
    return cats.map { cat -> cat.purr() }
}
// endregion

// region producer
interface Shelter<out T> {
    fun next(): T
}

class CatShelter : Shelter<Cat> {
    override fun next(): Cat = Cat("나비")
}

fun adopt(shelter: Shelter<Animal>): String = "${shelter.next().name} 입양"

val adopted: String = adopt(CatShelter())
// endregion

// region consumer
interface Clinic<in T> {
    fun treat(patient: T): String
}

class AnimalClinic : Clinic<Animal> {
    override fun treat(patient: Animal): String = "${patient.name} 진료"
}

fun visit(clinic: Clinic<Cat>): String = clinic.treat(Cat("보리"))

val visited: String = visit(AnimalClinic())
// endregion

// region function-types
fun functionTypeExamples(): List<String> {
    val nameOf: (Animal) -> String = { it.name }
    val forCats: (Cat) -> Any = nameOf
    val cats = listOf(Cat("나비"), Cat("보리"))
    val byName: Comparator<Animal> = compareByDescending { it.name }
    return listOf(forCats(cats[0]).toString()) + cats.sortedWith(byName).map { it.name }
}
// endregion

// region out-position
class Holder<out T>(private var stored: T) {
    fun current(): T = stored
    fun isSameAs(other: Any?): Boolean = stored == other
}
// endregion
