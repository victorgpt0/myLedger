package com.finance.myledger.domain.rules

import java.util.regex.Pattern

/**
 * Turns one taught M-PESA message into a reusable shape: the boilerplate stays literal while
 * codes, amounts, dates, phone/account numbers and the counterparty become wildcards. All data
 * stays on the device; this is plain text matching, not machine learning.
 */
object MessageTemplate {

    fun build(body: String, counterparty: String? = null): String {
        val namePattern = counterparty?.trim()
            ?.takeIf { it.length >= 3 }
            ?.split(Regex("\\s+"))
            ?.joinToString("\\s+") { Regex.escape(it) }

        val variables = buildList {
            if (namePattern != null) add(namePattern)
            add("""[A-Z0-9]{10}""")
            add("""Ksh\s*[\d,]+\.?\d*""")
            add("""\d{1,2}/\d{1,2}/\d{2,4}""")
            add("""\d{1,2}:\d{2}\s*[AP]M""")
            add("""(?:\+?254|0)[17]\d{8}""")
            add("""\d{4,}""")
        }.sortedByDescending { it.length }

        val matcher = Regex(
            variables.joinToString("|") { "(?:$it)" },
            setOf(RegexOption.IGNORE_CASE)
        )
        val out = StringBuilder("(?s)")
        var cursor = 0
        matcher.findAll(body).forEach { match ->
            out.append(Regex.escape(body.substring(cursor, match.range.first)))
            out.append(".+?")
            cursor = match.range.last + 1
        }
        out.append(Regex.escape(body.substring(cursor)))
        return out.toString()
    }

    fun matches(pattern: String, body: String): Boolean = runCatching {
        Pattern.compile(pattern, Pattern.DOTALL or Pattern.CASE_INSENSITIVE)
            .matcher(body).matches()
    }.getOrDefault(false)
}
