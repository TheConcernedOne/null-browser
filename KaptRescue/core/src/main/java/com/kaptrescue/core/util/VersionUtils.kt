package com.kaptrescue.core.util

fun String.compareVersion(other: String): Int {
    val thisParts = this.split(".").map { it.toIntOrNull() ?: 0 }
    val otherParts = other.split(".").map { it.toIntOrNull() ?: 0 }
    val maxSize = maxOf(thisParts.size, otherParts.size)
    for (i in 0 until maxSize) {
        val thisVal = thisParts.getOrElse(i) { 0 }
        val otherVal = otherParts.getOrElse(i) { 0 }
        if (thisVal != otherVal) return thisVal.compareTo(otherVal)
    }
    return 0
}