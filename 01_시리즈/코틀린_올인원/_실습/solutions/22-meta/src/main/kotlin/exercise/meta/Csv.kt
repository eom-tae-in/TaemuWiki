package exercise.meta

import kotlin.reflect.KClass
import kotlin.reflect.KProperty1
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.memberProperties
import kotlin.reflect.full.primaryConstructor

@Target(AnnotationTarget.PROPERTY)
annotation class Column(val title: String, val order: Int)

class Student(
    @Column("학년", order = 2) val grade: Int,
    @Column("이름", order = 1) val name: String,
    @Column("별명", order = 3) val nickname: String?,
    val pin: String,
)

fun <T : Any> columns(type: KClass<T>): List<KProperty1<T, *>> = type.memberProperties
    .mapNotNull { property -> property.findAnnotation<Column>()?.let { it.order to property } }
    .sortedBy { (order, _) -> order }
    .map { (_, property) -> property }

fun <T : Any> csv(type: KClass<T>, rows: List<T>): String {
    val columns = columns(type)
    val header = columns.joinToString(",") { it.findAnnotation<Column>()!!.title }
    val body = rows.map { row -> columns.joinToString(",") { it.get(row)?.toString().orEmpty() } }
    return (listOf(header) + body).joinToString("\n")
}

inline fun <reified T : Any> csv(rows: List<T>): String = csv(T::class, rows)

fun studentOf(cells: Map<String, String>): Student {
    val constructor = Student::class.primaryConstructor!!
    val titles = columns(Student::class).associate { it.name to it.findAnnotation<Column>()!!.title }
    val arguments = constructor.parameters.associateWith { parameter ->
        val text = cells[titles[parameter.name]]
        when {
            parameter.name == "pin" -> "0000"
            parameter.type.classifier == Int::class -> text?.toInt()
            else -> text
        }
    }
    val missing = arguments.filter { (parameter, value) -> value == null && !parameter.type.isMarkedNullable }
        .map { (parameter, _) -> titles[parameter.name] }
    require(missing.isEmpty()) { "$missing 칸이 비었어요" }
    return constructor.callBy(arguments)
}

@Deprecated("csv로 이름을 바꿨어요", ReplaceWith("csv(rows)"))
fun toCsv(rows: List<Student>): String = csv(rows)
