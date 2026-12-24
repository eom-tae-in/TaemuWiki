// 노트: 48-05. 뒤쪽 단계(IR): 비어 있는 toMap()에 본문을 채운다.
package codegen.plugin

import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.backend.common.lower.DeclarationIrBuilder
import org.jetbrains.kotlin.ir.builders.irBlockBody
import org.jetbrains.kotlin.ir.builders.irCall
import org.jetbrains.kotlin.ir.builders.irCallConstructor
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irGetField
import org.jetbrains.kotlin.ir.builders.irReturn
import org.jetbrains.kotlin.ir.builders.irString
import org.jetbrains.kotlin.ir.builders.irVararg
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin.GeneratedByPlugin
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.constructors
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.properties
import org.jetbrains.kotlin.ir.visitors.IrVisitorVoid
import org.jetbrains.kotlin.ir.visitors.acceptChildrenVoid
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name

// region body
object ToMapBody : IrGenerationExtension {
    override fun generate(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) =
        moduleFragment.acceptChildrenVoid(object : IrVisitorVoid() {
            override fun visitElement(element: IrElement) = element.acceptChildrenVoid(this)

            override fun visitSimpleFunction(declaration: IrSimpleFunction) {
                val origin = declaration.origin
                if (origin is GeneratedByPlugin && origin.pluginKey == ToMapKey) pluginContext.fillBody(declaration)
            }
        })
}
// endregion

// region fill
private fun IrPluginContext.fillBody(function: IrSimpleFunction) {
    val pair = finderForBuiltins().findClass(ClassId.topLevel(FqName("kotlin.Pair")))!!
    val mapOf = finderForBuiltins().findFunctions(CallableId(FqName("kotlin.collections"), Name.identifier("mapOf")))
        .single { it.owner.parameters.singleOrNull()?.varargElementType != null }
    val entryType = pair.typeWith(irBuiltIns.stringType, irBuiltIns.anyNType)

    function.body = DeclarationIrBuilder(this, function.symbol).irBlockBody {
        val entries = function.parentAsClass.properties.mapNotNull { it.backingField }.map { field ->
            irCallConstructor(pair.constructors.single(), listOf(irBuiltIns.stringType, irBuiltIns.anyNType)).apply {
                arguments[0] = irString(field.name.asString())
                arguments[1] = irGetField(irGet(function.dispatchReceiverParameter!!), field)
            }
        }
        +irReturn(irCall(mapOf, function.returnType, listOf(irBuiltIns.stringType, irBuiltIns.anyNType)).apply {
            arguments[0] = irVararg(entryType, entries.toList())
        })
    }
}
// endregion
