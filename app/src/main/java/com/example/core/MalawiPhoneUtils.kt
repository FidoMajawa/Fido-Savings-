package com.example.core

object MalawiPhoneUtils {

    private val malawiRegex = Regex("^\\+265(88|89|98|99|31)\\d{7}$")

    fun normalize(raw: String): String {
        val digitsOnly = raw.trim().replace(" ", "").replace("-", "")
        return when {
            digitsOnly.startsWith("+265") -> digitsOnly
            digitsOnly.startsWith("265") && digitsOnly.length == 12 -> "+$digitsOnly"
            digitsOnly.startsWith("0") && digitsOnly.length == 10 -> "+265${digitsOnly.substring(1)}"
            digitsOnly.length == 9 && (digitsOnly.startsWith("88") || digitsOnly.startsWith("89") ||
                digitsOnly.startsWith("98") || digitsOnly.startsWith("99") || digitsOnly.startsWith("31")) ->
                "+265$digitsOnly"
            else -> digitsOnly
        }
    }

    fun isValidMalawiPhone(raw: String): Boolean {
        val normalized = normalize(raw)
        return malawiRegex.matches(normalized)
    }

    fun formatDisplay(raw: String): String {
        val norm = normalize(raw)
        return if (norm.startsWith("+265") && norm.length == 13) {
            "+265 ${norm.substring(4, 6)} ${norm.substring(6, 9)} ${norm.substring(9, 13)}"
        } else {
            raw
        }
    }

    fun detectNetwork(raw: String): String {
        val norm = normalize(raw)
        return when {
            norm.startsWith("+26599") || norm.startsWith("+26598") -> "Airtel Malawi"
            norm.startsWith("+26588") || norm.startsWith("+26589") -> "TNM"
            norm.startsWith("+26531") -> "Access / Landline"
            else -> "Malawi Mobile"
        }
    }

    fun maskPhone(raw: String): String {
        val norm = normalize(raw)
        return if (norm.length >= 10) {
            "${norm.take(7)}****${norm.takeLast(2)}"
        } else {
            norm
        }
    }
}
