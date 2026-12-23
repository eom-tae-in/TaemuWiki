#!/usr/bin/env kotlinr
// region days-left
@file:DependsOn("org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0")

import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

val from = LocalDate.parse(args[0])
val until = LocalDate.parse(args[1])
println("${from}부터 ${until}까지 ${from.daysUntil(until)}일")
// endregion
