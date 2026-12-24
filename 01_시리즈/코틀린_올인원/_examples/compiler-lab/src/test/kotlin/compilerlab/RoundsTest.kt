package compilerlab

import compilerlab.recompile.Project
import compilerlab.recompile.SourceFile
import compilerlab.recompile.rounds
import kotlin.test.Test
import kotlin.test.assertEquals

class RoundsTest {
    private fun kiosk(price: String, total: String): Project = mapOf(
        "Prices" to SourceFile(mapOf("priceOf" to price)),
        "Order" to SourceFile(mapOf("total" to total), uses = setOf("priceOf")),
        "Receipt" to SourceFile(mapOf("receipt" to "(Order) -> String"), uses = setOf("total")),
        "Sign" to SourceFile(mapOf("sign" to "() -> String")),
    )
    private val before = kiosk(price = "(String) -> Int", total = "() -> Int")

    @Test fun bodyChangeStopsAtOnce() =
        assertEquals(listOf(setOf("Prices")), rounds(setOf("Prices"), before, before))

    @Test fun inferredTypeSpreadsOneMoreStep() = assertEquals(
        listOf(setOf("Prices"), setOf("Order"), setOf("Receipt")),
        rounds(setOf("Prices"), before, kiosk(price = "(String) -> Long", total = "() -> Long")),
    )

    @Test fun writtenTypeStopsTheSpread() = assertEquals(
        listOf(setOf("Prices"), setOf("Order")),
        rounds(setOf("Prices"), before, kiosk(price = "(String) -> Long", total = "() -> Int")),
    )
}
