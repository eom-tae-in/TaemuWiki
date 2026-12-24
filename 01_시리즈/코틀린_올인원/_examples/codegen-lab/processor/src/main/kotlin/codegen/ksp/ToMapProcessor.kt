// 노트: 48-02. @ToMap이 붙은 클래스마다 toMap() 확장 함수를 만드는 KSP 프로세서.
package codegen.ksp

import codegen.ToMap
import com.google.devtools.ksp.buildApiFeatures
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.processing.SymbolProcessorEnvironment
import com.google.devtools.ksp.processing.SymbolProcessorProvider
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.validate

/** backing field와 context 매개변수도 읽겠다고 KSP에 알린다. */
internal val ALL_FEATURES = buildApiFeatures {
    enableBackingFields = true
    enableContextParameters = true
}

// region process
class ToMapProcessor(private val output: CodeGenerator, private val logger: KSPLogger) : SymbolProcessor {
    override val apiFeatures = ALL_FEATURES

    override fun process(resolver: Resolver): List<KSAnnotated> {
        val marked = resolver.getSymbolsWithAnnotation(ToMap::class.qualifiedName!!)
        val (ready, later) = marked.partition { it.validate(apiFeatures = apiFeatures) }
        ready.filterIsInstance<KSClassDeclaration>().forEach(::writeToMap)
        return later
    }
// endregion

    // region write
    private fun writeToMap(type: KSClassDeclaration) {
        val names = type.primaryConstructor?.parameters.orEmpty().map { it.name!!.asString() }
        if (names.isEmpty()) return logger.error("@ToMap은 생성자에 값이 있는 클래스에만 붙여요", type)
        logger.info("toMap을 써요: $type")

        val packageName = type.packageName.asString()
        val entries = names.joinToString("\n") { "    \"$it\" to $it," }
        output.createNewFile(Dependencies(aggregating = false, type.containingFile!!), packageName, "${type}ToMap")
            .bufferedWriter()
            .use { it.write("package $packageName\n\nfun $type.toMap(): Map<String, Any?> = mapOf(\n$entries\n)\n") }
    }
    // endregion
}

// region provider
class ToMapProcessorProvider : SymbolProcessorProvider {
    override fun create(environment: SymbolProcessorEnvironment): SymbolProcessor =
        ToMapProcessor(environment.codeGenerator, environment.logger)
}
// endregion
