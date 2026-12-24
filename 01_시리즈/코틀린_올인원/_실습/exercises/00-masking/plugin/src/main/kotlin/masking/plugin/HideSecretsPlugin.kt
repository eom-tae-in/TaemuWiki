package masking.plugin

import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.name.FqName

private val SECRET = FqName("masking.Secret")

class HideSecretsPlugin : CompilerPluginRegistrar() {
    override val pluginId = "masking.hide-secrets"
    override val supportsK2 = true

    override fun ExtensionStorage.registerExtensions(configuration: CompilerConfiguration) {
        IrGenerationExtension.registerExtension(HideSecrets)
    }
}

/** 컴파일러가 만든 `toString()`을 찾아 안쪽만 고친다. */
object HideSecrets : IrGenerationExtension {
    override fun generate(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) {
        // TODO 3: SECRET이 붙은 프로퍼티를 읽는 자리에 글자 "***"를 넣어요.
    }
}
