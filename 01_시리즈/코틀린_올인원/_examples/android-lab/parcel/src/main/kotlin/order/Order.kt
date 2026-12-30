package order

import android.os.Parcel
import android.os.Parcelable
import kotlinx.parcelize.IgnoredOnParcel
import kotlinx.parcelize.Parceler
import kotlinx.parcelize.Parcelize
import kotlinx.parcelize.TypeParceler

// region order
@Parcelize
data class Order(
    val menu: String,
    val cups: Int,
    val memo: String?,
) : Parcelable
// endregion

// region by-hand
class HandOrder(val menu: String, val cups: Int) : Parcelable {
    override fun describeContents() = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeString(menu)
        dest.writeInt(cups)
    }

    companion object CREATOR : Parcelable.Creator<HandOrder> {
        override fun createFromParcel(source: Parcel) =
            HandOrder(menu = source.readString()!!, cups = source.readInt())

        override fun newArray(size: Int) = arrayOfNulls<HandOrder>(size)
    }
}
// endregion

// region body
@Parcelize
class Cart(val menu: String) : Parcelable {
    var cups = 1

    @IgnoredOnParcel
    val label = "$menu 장바구니"
}
// endregion

// region parceler
data class Money(val won: Long)   // 고칠 수 없는 라이브러리의 클래스

object MoneyParceler : Parceler<Money> {
    override fun Money.write(parcel: Parcel, flags: Int) =
        parcel.writeLong(won)

    override fun create(parcel: Parcel) = Money(parcel.readLong())
}

@Parcelize
@TypeParceler<Money, MoneyParceler>
data class Receipt(val menu: String, val paid: Money) : Parcelable
// endregion

// region sealed
@Parcelize
sealed interface Destination : Parcelable {
    data object Home : Destination
    data class Detail(val menuId: Long) : Destination
}
// endregion
