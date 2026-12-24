package masking.processor

import com.google.devtools.ksp.isPrivate
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.processing.SymbolProcessorEnvironment
import com.google.devtools.ksp.processing.SymbolProcessorProvider
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSPropertyDeclaration

private const val SECRET = "masking.Secret"

/** `@Secret`이 하나라도 있는 클래스마다 `safeText()`를 만든다. */
class SafeTextProcessor(
    private val output: CodeGenerator,
    private val logger: KSPLogger,
) : SymbolProcessor {

    // region process
    override fun process(resolver: Resolver): List<KSAnnotated> {
        resolver.getSymbolsWithAnnotation(SECRET)
            .filterIsInstance<KSPropertyDeclaration>()
            .mapNotNull { it.parentDeclaration as? KSClassDeclaration }
            .distinct()
            .forEach(::writeSafeText)
        return emptyList()
    }
    // endregion

    // region write
    private fun writeSafeText(owner: KSClassDeclaration) {
        val (hidden, readable) = owner.getAllProperties().partition { it.isPrivate() }
        hidden.firstOrNull { it.isSecret() }?.let {
            return logger.error("private 프로퍼티는 만들어진 함수가 읽지 못해요", it)
        }
        val packageName = owner.packageName.asString()
        val values = readable.joinToString { property ->
            val name = property.simpleName.asString()
            if (property.isSecret()) "$name=\${mask(\"\$$name\")}" else "$name=\$$name"
        }
        output.createNewFile(
            Dependencies(aggregating = false, owner.containingFile!!), packageName, "${owner}SafeText",
        ).bufferedWriter().use {
            it.write(
                "package $packageName\n\nimport masking.mask\n\n" +
                    "internal fun $owner.safeText(): String = \"$owner($values)\"\n",
            )
        }
    }
    // endregion
}

// region secret
/** 물려받거나 덮어쓴 비밀도 비밀이다. */
private fun KSPropertyDeclaration.isSecret(): Boolean =
    generateSequence(this) { it.findOverridee() }.any { property ->
        property.annotations.any { it.annotationType.resolve().declaration.qualifiedName?.asString() == SECRET }
    }
// endregion

class SafeTextProcessorProvider : SymbolProcessorProvider {
    override fun create(environment: SymbolProcessorEnvironment): SymbolProcessor =
        SafeTextProcessor(environment.codeGenerator, environment.logger)
}
