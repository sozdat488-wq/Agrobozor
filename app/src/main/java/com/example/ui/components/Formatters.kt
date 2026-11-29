package com.example.ui.components

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatSum(amount: Long): String {
    val digits = amount.toString()
    val sb = StringBuilder()
    var count = 0
    for (i in digits.length - 1 downTo 0) {
        sb.append(digits[i])
        count++
        if (count % 3 == 0 && i != 0) {
            sb.append(' ')
        }
    }
    return "${sb.reverse()} so'm"
}

fun formatCompactNumber(amount: Int): String {
    return formatSum(amount.toLong()).removeSuffix(" so'm")
}

fun formatOrderDate(timestamp: Long): String {
    val formatter = SimpleDateFormat("dd MMM, HH:mm", Locale("uz"))
    return formatter.format(Date(timestamp))
}
