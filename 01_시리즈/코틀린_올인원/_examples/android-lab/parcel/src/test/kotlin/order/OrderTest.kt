package order

import android.os.Parcel
import android.os.Parcelable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlinx.parcelize.parcelableCreator

// 노트: 59-14
class OrderTest {
    // region copy
    private inline fun <reified T : Parcelable> throughTheBag(
        value: T,
    ): Pair<List<Any?>, T> {
        val parcel = Parcel()
        value.writeToParcel(parcel, 0)
        parcel.rewind()
        val copy = parcelableCreator<T>().createFromParcel(parcel)
        return parcel.values.toList() to copy
    }
    // endregion

    // region order
    @Test
    fun valuesGoInOneByOne() {
        val (inside, copy) = throughTheBag(Order("라테", 2, memo = null))

        assertEquals(listOf("라테", 2, null), inside)
        assertEquals(Order("라테", 2, memo = null), copy)
    }
    // endregion

    // region body
    @Test
    fun theBodyIsLeftBehind() {
        val cart = Cart("라테").apply { cups = 3 }
        val (inside, copy) = throughTheBag(cart)

        assertEquals(listOf<Any?>("라테"), inside)
        assertEquals(1, copy.cups)
    }
    // endregion

    // region parceler
    @Test
    fun moneyGoesAsANumber() {
        val receipt = Receipt("케이크", Money(32_000))
        val (inside, copy) = throughTheBag(receipt)

        assertEquals(listOf<Any?>("케이크", 32_000L), inside)
        assertEquals(receipt, copy)
    }
    // endregion

    // region sealed
    @Test
    fun oneMarkOnTheParentIsEnough() {
        val (inside, copy) = throughTheBag(Destination.Detail(menuId = 7))
        val (nothing, home) = throughTheBag(Destination.Home)

        assertEquals(listOf<Any?>(7L), inside)
        assertEquals(Destination.Detail(menuId = 7), copy)
        assertEquals(1, nothing.size)
        assertSame(Destination.Home, home)
    }
    // endregion
}
