package masking.processor

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.processing.SymbolProcessorEnvironment
import com.google.devtools.ksp.processing.SymbolProcessorProvider
import com.google.devtools.ksp.symbol.KSAnnotated

private const val SECRET = "masking.Secret"

/** `@Secret`이 하나라도 있는 클래스마다 `safeText()`를 만든다. */
class SafeTextProcessor(
    private val output: CodeGenerator,
    private val logger: KSPLogger,
) : SymbolProcessor {
    override fun process(resolver: Resolver): List<KSAnnotated> {
        // TODO 2: SECRET이 붙은 프로퍼티를 찾아 클래스마다 파일 하나를 써요. 파일 이름은 Guest라면 GuestSafeText.kt예요.
        return emptyList()
    }
}

class SafeTextProcessorProvider : SymbolProcessorProvider {
    override fun create(environment: SymbolProcessorEnvironment): SymbolProcessor =
        SafeTextProcessor(environment.codeGenerator, environment.logger)
}
