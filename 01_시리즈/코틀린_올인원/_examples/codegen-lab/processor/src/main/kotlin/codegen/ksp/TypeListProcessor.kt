// 노트: 48-02. @ToMap이 붙은 클래스의 이름을 파일 하나에 모으는 KSP 프로세서. "모으는 출력"의 예.
package codegen.ksp

import codegen.ToMap
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.processing.SymbolProcessorEnvironment
import com.google.devtools.ksp.processing.SymbolProcessorProvider
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration

class TypeListProcessor(private val output: CodeGenerator, private val packageName: String) : SymbolProcessor {
    override val apiFeatures = ALL_FEATURES
    private var written = false

    // region process
    override fun process(resolver: Resolver): List<KSAnnotated> {
        if (written) return emptyList()
        written = true
        val types = resolver.getSymbolsWithAnnotation(ToMap::class.qualifiedName!!).filterIsInstance<KSClassDeclaration>()
        val sources = types.mapNotNull { it.containingFile }.toList().toTypedArray()
        val names = types.map { "$it" }.sorted().joinToString()
        output.createNewFile(Dependencies(aggregating = true, *sources), packageName, "MappedType")
            .bufferedWriter()
            .use { it.write("package $packageName\n\nenum class MappedType { $names }\n") }
        return emptyList()
    }
    // endregion
}

/** `ksp { arg("typeListPackage", "…") }`를 적었을 때만 일한다. */
class TypeListProcessorProvider : SymbolProcessorProvider {
    // region options
    override fun create(environment: SymbolProcessorEnvironment): SymbolProcessor {
        val packageName = environment.options["typeListPackage"] ?: return NothingToDo
        return TypeListProcessor(environment.codeGenerator, packageName)
    }
    // endregion
}

private object NothingToDo : SymbolProcessor {
    override val apiFeatures = ALL_FEATURES
    override fun process(resolver: Resolver): List<KSAnnotated> = emptyList()
}
