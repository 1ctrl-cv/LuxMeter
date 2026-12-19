package com.b84f2246.luxmeter.ui.screens

/**
 * 解析乘数输入。乘数必须是有限的正数。
 */
internal fun parseMultiplierInput(text: String): Float? =
    parseDecimal(text)?.takeIf { it.isFinite() && it > 0f }

/**
 * 解析偏移输入。偏移可以是任意有限数，包括负数和 0。
 */
internal fun parseOffsetInput(text: String): Float? =
    parseDecimal(text)?.takeIf { it.isFinite() }

private fun parseDecimal(text: String): Float? =
    text.trim().replace(',', '.').toFloatOrNull()
