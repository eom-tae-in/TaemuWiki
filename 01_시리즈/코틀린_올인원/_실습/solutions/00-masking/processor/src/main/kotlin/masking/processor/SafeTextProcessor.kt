package masking.processor

import com.google.devtools.ksp.getAllSuperTypes
import com.google.devtools.ksp.getDeclaredProperties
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
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSPropertyDeclaration
import com.google.devtools.ksp.symbol.KSTypeAlias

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
        val secrets = secretNames(owner)
        val (hidden, readable) = owner.getAllProperties().partition { it.isPrivate() }
        hidden.firstOrNull { it.simpleName.asString() in secrets }?.let {
            return logger.error("private 프로퍼티는 만들어진 함수가 읽지 못해요", it)
        }
        val packageName = owner.packageName.asString()
        val values = readable.joinToString { property ->
            val name = property.simpleName.asString()
            if (name in secrets) "$name=\${mask(\"\$$name\")}" else "$name=\$$name"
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
/** 이 클래스나 부모 가운데 한 곳에서라도 비밀이라고 표시한 이름 */
private fun secretNames(owner: KSClassDeclaration): Set<String> =
    (sequenceOf(owner) + owner.getAllSuperTypes().mapNotNull { it.declaration.actualClass() })
        .flatMap { it.getDeclaredProperties() }
        .filter { it.isMarked() }
        .map { it.simpleName.asString() }
        .toSet()

private fun KSPropertyDeclaration.isMarked(): Boolean =
    annotations.any { it.annotationType.resolve().declaration.qualifiedName?.asString() == SECRET }

private tailrec fun KSDeclaration.actualClass(): KSClassDeclaration? = when (this) {
    is KSClassDeclaration -> this
    is KSTypeAlias -> type.resolve().declaration.actualClass()
    else -> null
}
// endregion

class SafeTextProcessorProvider : SymbolProcessorProvider {
    override fun create(environment: SymbolProcessorEnvironment): SymbolProcessor =
        SafeTextProcessor(environment.codeGenerator, environment.logger)
}
