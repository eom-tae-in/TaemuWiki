package kiosk

import kiosk.printer.Drawer
import kiosk.printer.ReceiptOptions
import kiosk.printer.printReceipt
import kiosk.printer.tips

// region options
fun receiptOptions(change: ReceiptOptions.() -> Unit): ReceiptOptions =
    js("({})").unsafeCast<ReceiptOptions>().apply(change)

fun narrowReceipt(title: String): String =
    printReceipt(title, receiptOptions { width = 8 })
// endregion

// region drawer
fun drawerOf(vararg coins: Int): Drawer =
    Drawer("돌이").apply { coins.forEach { put(it) } }
// endregion

// region dynamic
fun tipRate(): Double = tips.rate
fun misspelled(): Double = tips.rrate
fun noteLength(): Int = tips.note.length
// endregion
