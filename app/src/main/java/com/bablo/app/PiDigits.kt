package com.bablo.app

import java.math.BigInteger

/** Последовательные цифры π. Используется из одного рабочего потока майнера. */
internal class PiDigits {
    private var prefix = ""

    fun read(start: Long, count: Int): IntArray {
        val end = Math.toIntExact(start + count)
        if (end > prefix.length) {
            val expanded = (prefix.length.toLong() * 2).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            prefix = certifiedPrefix(maxOf(end, expanded, 2048))
        }
        return IntArray(count) { prefix[end - count + it] - '0' }
    }

    private fun certifiedPrefix(count: Int): String {
        var guard = 16
        while (true) {
            val places = count - 1 + guard
            val scale = TEN.pow(places)
            val root = sqrtFloor(BigInteger.valueOf(10_005) * scale * scale)
            val terms = places / 14 + 2
            val partial = split(0, terms)
            val adjacent = partial.append(split(terms, terms + 1))
            // Соседние частичные суммы знакопеременного ряда ограничивают его с двух сторон.
            val upperSum = if (terms % 2 == 0) adjacent else partial
            val lowerSum = if (terms % 2 == 0) partial else adjacent
            val divisor = TEN.pow(guard)
            val lower = FACTOR * root * upperSum.q / upperSum.t / divisor
            val upper = FACTOR * (root + ONE) * lowerSum.q / lowerSum.t / divisor
            if (lower == upper) return lower.toString()
            guard += 16
        }
    }

    private data class Sum(val p: BigInteger, val q: BigInteger, val t: BigInteger) {
        fun append(next: Sum) = Sum(p * next.p, q * next.q, t * next.q + p * next.t)
    }

    private fun split(start: Int, end: Int): Sum {
        if (end - start == 1) {
            if (start == 0) return Sum(ONE, ONE, BigInteger.valueOf(13_591_409))
            val k = start.toLong()
            val p = BigInteger.valueOf(6 * k - 5) * BigInteger.valueOf(2 * k - 1) * BigInteger.valueOf(6 * k - 1)
            val q = BigInteger.valueOf(k).pow(3) * CUBED_OVER_24
            val t = p * BigInteger.valueOf(13_591_409L + 545_140_134L * k)
            return Sum(p, q, if (start % 2 == 0) t else -t)
        }
        val middle = start + (end - start) / 2
        return split(start, middle).append(split(middle, end))
    }

    private fun sqrtFloor(value: BigInteger): BigInteger {
        var root = ONE.shiftLeft((value.bitLength() + 1) / 2)
        while (true) {
            val next = (root + value / root).shiftRight(1)
            if (next >= root) return root
            root = next
        }
    }

    private companion object {
        val ONE = BigInteger.ONE
        val TEN = BigInteger.TEN
        val FACTOR = BigInteger.valueOf(426_880)
        val CUBED_OVER_24 = BigInteger.valueOf(10_939_058_860_032_000L)
    }
}
