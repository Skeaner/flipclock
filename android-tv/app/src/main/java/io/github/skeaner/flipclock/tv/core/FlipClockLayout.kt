package io.github.skeaner.flipclock.tv.core

import kotlin.math.max
import kotlin.math.min

data class IntRect(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int
)

data class ClockLayoutResult(
    val hourRect: IntRect,
    val minuteRect: IntRect,
    val secondRect: IntRect?,
    val dateFontSizePx: Float,
    val dateAreaY: Int,
    val dateAreaHeight: Int
)

/**
 * Direct Kotlin port of `_flipclock_clock_update_layout` in `srcs/clock.c`.
 */
object FlipClockLayout {
    fun compute(
        width: Int,
        height: Int,
        showSecond: Boolean,
        showDate: Boolean,
        cardScale: Float,
        dateScale: Float,
        measureDateHeight: (fontSizePx: Float) -> Int
    ): ClockLayoutResult {
        val safeW = max(1, width)
        val safeH = max(1, height)
        val cardsLength = if (showSecond) 3 else 2
        val spacesLength = cardsLength + 1
        val landscape = safeW >= safeH

        var spaceSize: Int
        var cardSize: Int
        if (landscape) {
            spaceSize = safeW / (cardsLength * 8 + spacesLength)
            val minHeight = (safeH * 0.8).toInt()
            val minWidth = safeW * 8 / (cardsLength * 8 + spacesLength)
            cardSize = min(minHeight, minWidth)
        } else {
            spaceSize = safeH / (cardsLength * 8 + spacesLength)
            val minWidth = (safeW * 0.8).toInt()
            val minHeight = safeH * 8 / (cardsLength * 8 + spacesLength)
            cardSize = min(minHeight, minWidth)
        }
        cardSize = max(1, (cardSize * cardScale).toInt())

        var cardsBlockH = if (landscape) {
            cardSize
        } else {
            cardSize * cardsLength + spaceSize * (spacesLength - 2)
        }
        var cardsTop = (safeH - cardsBlockH) / 2

        var dateFontSize = 0f
        var dateAreaY = 0
        var dateAreaH = 0

        if (showDate) {
            dateFontSize = max(1f, cardSize * 0.14f * dateScale)
            var dateH = max(1, measureDateHeight(dateFontSize))
            var dateGap = spaceSize / 2
            val maxTotalH = (safeH * 0.92).toInt()
            var totalH = dateH + dateGap + cardsBlockH
            if (maxTotalH > 0 && totalH > maxTotalH) {
                val shrink = maxTotalH.toDouble() / totalH.toDouble()
                cardSize = max(1, (cardSize * shrink).toInt())
                spaceSize = (spaceSize * shrink).toInt()
                dateGap = spaceSize / 2
                dateFontSize = max(1f, cardSize * 0.14f * dateScale)
                dateH = max(1, measureDateHeight(dateFontSize))
                cardsBlockH = if (landscape) {
                    cardSize
                } else {
                    cardSize * cardsLength + spaceSize * (spacesLength - 2)
                }
                totalH = dateH + dateGap + cardsBlockH
            }
            val blockTop = max(0, (safeH - totalH) / 2)
            dateAreaY = blockTop
            dateAreaH = dateH
            cardsTop = blockTop + dateH + dateGap
        }

        val hourRect: IntRect
        val minuteRect: IntRect
        val secondRect: IntRect?

        if (landscape) {
            val startX = (safeW - cardSize * cardsLength - spaceSize * (spacesLength - 2)) / 2
            hourRect = IntRect(startX, cardsTop, cardSize, cardSize)
            minuteRect = IntRect(startX + cardSize + spaceSize, cardsTop, cardSize, cardSize)
            secondRect = if (showSecond) {
                IntRect(startX + (cardSize + spaceSize) * 2, cardsTop, cardSize, cardSize)
            } else {
                null
            }
        } else {
            val startX = (safeW - cardSize) / 2
            hourRect = IntRect(startX, cardsTop, cardSize, cardSize)
            minuteRect = IntRect(startX, cardsTop + cardSize + spaceSize, cardSize, cardSize)
            secondRect = if (showSecond) {
                IntRect(startX, cardsTop + (cardSize + spaceSize) * 2, cardSize, cardSize)
            } else {
                null
            }
        }

        return ClockLayoutResult(
            hourRect = hourRect,
            minuteRect = minuteRect,
            secondRect = secondRect,
            dateFontSizePx = dateFontSize,
            dateAreaY = dateAreaY,
            dateAreaHeight = dateAreaH
        )
    }
}
