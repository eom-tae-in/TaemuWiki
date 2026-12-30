// 노트: 48-05. @ToMap이 붙은 클래스 안에 toMap() 멤버를 만드는 컴파일러 플러그인.
package codegen.plugin

import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrar
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrarAdapter

// region register
class ToMapPlugin : CompilerPluginRegistrar() {
    override val pluginId = "codegen.to-map"
    override val supportsK2 = true

    override fun ExtensionStorage.registerExtensions(configuration: CompilerConfiguration) {
        FirExtensionRegistrarAdapter.registerExtension(object : FirExtensionRegistrar() {
            override fun ExtensionRegistrarContext.configurePlugin() { +::ToMapDeclaration }
        })
        IrGenerationExtension.registerExtension(ToMapBody)
    }
}
// endregion
