package exercise.meta

import kotlin.reflect.KClass
import kotlin.reflect.KProperty1

/** 문제 1. 프로퍼티에만 붙일 수 있게 고쳐요. 지금은 아무 데나 붙어요. */
annotation class Column(val title: String, val order: Int)

class Student(
    @Column("학년", order = 2) val grade: Int,
    @Column("이름", order = 1) val name: String,
    @Column("별명", order = 3) val nickname: String?,
    val pin: String,
)

/** 문제 2. @Column이 붙은 프로퍼티만 order가 작은 것부터 돌려줘요. */
fun <T : Any> columns(type: KClass<T>): List<KProperty1<T, *>> = TODO("문제 2")

/** 문제 3. 첫 줄은 제목, 다음 줄부터 값이에요. 쉼표로 잇고, null은 빈칸으로 적어요. */
fun <T : Any> csv(type: KClass<T>, rows: List<T>): String = TODO("문제 3")

/** 문제 4. csv<Student>(rows)처럼 클래스를 적지 않고 부를 수 있게 해요. */
inline fun <reified T : Any> csv(rows: List<T>): String = TODO("문제 4")

/** 문제 5. 제목과 값의 짝으로 Student를 만들어요. 별명은 없어도 되고, pin은 "0000"으로 채워요. */
fun studentOf(cells: Map<String, String>): Student = TODO("문제 5")

/** 문제 6. csv로 이름이 바뀌었다고 알려요. 경고만 내고, IDE가 csv(rows)로 고칠 수 있게 해요. */
fun toCsv(rows: List<Student>): String = TODO("문제 6")
