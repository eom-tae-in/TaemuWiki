package masking.plugin

import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrGetField
import org.jetbrains.kotlin.ir.expressions.impl.IrConstImpl
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.visitors.IrElementTransformerVoid
import org.jetbrains.kotlin.ir.visitors.transformChildrenVoid
import org.jetbrains.kotlin.name.FqName

private val SECRET = FqName("masking.Secret")

class HideSecretsPlugin : CompilerPluginRegistrar() {
    override val pluginId = "masking.hide-secrets"
    override val supportsK2 = true

    override fun ExtensionStorage.registerExtensions(configuration: CompilerConfiguration) {
        IrGenerationExtension.registerExtension(HideSecrets)
    }
}

// region find
/** 컴파일러가 만든 `toString()`을 찾아 안쪽만 고친다. */
object HideSecrets : IrGenerationExtension {
    override fun generate(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) =
        moduleFragment.transformChildrenVoid(object : IrElementTransformerVoid() {
            override fun visitSimpleFunction(declaration: IrSimpleFunction): IrStatement {
                val generated = declaration.origin == IrDeclarationOrigin.GENERATED_DATA_CLASS_MEMBER
                if (generated && declaration.name.asString() == "toString") {
                    declaration.transformChildrenVoid(SecretReads(pluginContext))
                }
                return super.visitSimpleFunction(declaration)
            }
        })
}
// endregion

// region replace
/** `@Secret` 프로퍼티를 읽는 자리에 글자 `***`를 넣는다. */
private class SecretReads(private val context: IrPluginContext) : IrElementTransformerVoid() {
    override fun visitGetField(expression: IrGetField): IrExpression {
        val property = expression.symbol.owner.correspondingPropertySymbol?.owner
        if (property == null || !property.isSecret()) return super.visitGetField(expression)
        return IrConstImpl.string(expression.startOffset, expression.endOffset, context.irBuiltIns.stringType, "***")
    }

    /** 표시를 빠뜨리고 덮어쓴 것도 비밀이다. */
    private fun IrProperty.isSecret(): Boolean =
        hasAnnotation(SECRET) || overriddenSymbols.any { it.owner.isSecret() }
}
// endregion
