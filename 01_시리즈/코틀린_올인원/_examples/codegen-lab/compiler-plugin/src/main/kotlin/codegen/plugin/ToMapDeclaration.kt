// 노트: 48-05. 앞쪽 단계(FIR): "이 클래스에는 toMap()이 있다"고 알린다. 본문은 없다.
package codegen.plugin

import org.jetbrains.kotlin.GeneratedDeclarationKey
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.extensions.FirDeclarationGenerationExtension
import org.jetbrains.kotlin.fir.extensions.FirDeclarationPredicateRegistrar
import org.jetbrains.kotlin.fir.extensions.MemberGenerationContext
import org.jetbrains.kotlin.fir.extensions.predicate.LookupPredicate
import org.jetbrains.kotlin.fir.extensions.predicateBasedProvider
import org.jetbrains.kotlin.fir.plugin.createMemberFunction
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
import org.jetbrains.kotlin.fir.types.constructClassLikeType
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.name.StandardClassIds

// region declaration
object ToMapKey : GeneratedDeclarationKey()

private val TO_MAP = Name.identifier("toMap")
private val MARKED = LookupPredicate.create { annotated(FqName("codegen.ToMap")) }

class ToMapDeclaration(session: FirSession) : FirDeclarationGenerationExtension(session) {
    override fun FirDeclarationPredicateRegistrar.registerPredicates() = register(MARKED)

    override fun getCallableNamesForClass(classSymbol: FirClassSymbol<*>, context: MemberGenerationContext): Set<Name> =
        if (session.predicateBasedProvider.matches(MARKED, classSymbol)) setOf(TO_MAP) else emptySet()

    override fun generateFunctions(callableId: CallableId, context: MemberGenerationContext?): List<FirNamedFunctionSymbol> {
        val owner = context?.owner ?: return emptyList()
        return listOf(createMemberFunction(owner, ToMapKey, callableId.callableName, mapOfStringToAny()).symbol)
    }
    // endregion

    private fun mapOfStringToAny() = StandardClassIds.Map.constructClassLikeType(
        arrayOf(session.builtinTypes.stringType.coneType, session.builtinTypes.nullableAnyType.coneType),
    )
}
