// 노트: 22-07_코틀린_메타데이터(심화)
package meta.metadata

import kotlin.metadata.KmClass
import kotlin.metadata.declaresDefaultValue
import kotlin.metadata.isData
import kotlin.metadata.isNullable
import kotlin.metadata.isSuspend
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.jvm.getterSignature
import kotlin.metadata.jvm.signature
import kotlin.metadata.visibility
import kotlin.reflect.KClass

// region sample
data class Member(val name: String?, internal val age: Int = 20) {
    fun greet(to: String = "여러분"): String = "$to, 안녕하세요"

    suspend fun save() {}
}
// endregion

// region java-view
fun javaView(): List<String> = Member::class.java.declaredMethods
    .map { method -> method.name + method.parameterTypes.joinToString(prefix = "(", postfix = ")") { it.simpleName } }
    .filter { it.startsWith("getAge") || it.startsWith("greet") || it.startsWith("save") }
    .sorted()
// endregion

// region read
fun read(type: KClass<*>): KmClass? {
    val annotation = type.java.getAnnotation(Metadata::class.java) ?: return null
    return (KotlinClassMetadata.readStrict(annotation) as KotlinClassMetadata.Class).kmClass
}
// endregion

// region kotlin-view
fun kotlinView(): List<String> {
    val member = read(Member::class)!!
    val properties = member.properties.map { "${it.name}: null 가능 ${it.returnType.isNullable}, ${it.visibility}, ${it.getterSignature?.name}" }
    val functions = member.functions.filter { it.name == "greet" || it.name == "save" }.map { function ->
        val defaults = function.valueParameters.filter { it.declaresDefaultValue }.map { it.name }
        "${function.name}: suspend ${function.isSuspend}, 기본값 $defaults, ${function.signature?.descriptor}"
    }
    return listOf("data ${member.isData}") + properties + functions
}
// endregion

// region version
fun withVersion(original: Metadata, vararg version: Int): Metadata = Metadata(
    kind = original.kind,
    metadataVersion = version,
    data1 = original.data1,
    data2 = original.data2,
    extraInt = original.extraInt,
)
// endregion
