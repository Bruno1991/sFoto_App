package br.saile.sfoto.comum

import java.util.Locale

/** Formatação padronizada (pt-BR) usada em todo o app. */
object Formats {
    val PT_BR: Locale = Locale.forLanguageTag("pt-BR")

    fun bytes(value: Long): String {
        if (value <= 0) return "0 MB"
        val mb = value / (1024.0 * 1024.0)
        return when {
            mb >= 1024 -> String.format(PT_BR, "%.2f GB", mb / 1024)
            mb >= 1 -> String.format(PT_BR, "%.1f MB", mb)
            else -> String.format(PT_BR, "%.0f KB", value / 1024.0)
        }
    }
}
