fun minutesOf(text: CharSequence): Int =
    text.toString().substringBefore("분").toInt()
