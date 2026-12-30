package com.example.domain

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import java.security.SecureRandom
import kotlin.math.log2

object QrAndDevUtils {
    private val secureRandom = SecureRandom()

    fun generateQrBitmap(
        content: String,
        sizePx: Int = 512,
        fgColor: Int = AndroidColor.BLACK,
        bgColor: Int = AndroidColor.WHITE,
        marginModules: Int = 2
    ): Bitmap? {
        if (content.isBlank()) return null
        return runCatching {
            val hints = mapOf(
                com.google.zxing.EncodeHintType.MARGIN to marginModules.coerceIn(0, 8),
                com.google.zxing.EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(sizePx * sizePx) { i ->
                val x = i % sizePx
                val y = i / sizePx
                if (matrix[x, y]) fgColor else bgColor
            }
            Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            }
        }.getOrNull()
    }

    fun decodeQrBitmap(bitmap: Bitmap): String? {
        return runCatching {
            val w = bitmap.width
            val h = bitmap.height
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            val source = RGBLuminanceSource(w, h, pixels)
            val binary = BinaryBitmap(HybridBinarizer(source))
            MultiFormatReader().decode(binary).text
        }.getOrNull()
    }

    fun generatePassword(
        length: Int = 16,
        upper: Boolean = true,
        lower: Boolean = true,
        digits: Boolean = true,
        symbols: Boolean = true
    ): String {
        val pool = buildString {
            if (upper) append("ABCDEFGHIJKLMNOPQRSTUVWXYZ")
            if (lower) append("abcdefghijklmnopqrstuvwxyz")
            if (digits) append("0123456789")
            if (symbols) append("!@#\$%^&*()-_=+[]{};:,.?")
        }.ifEmpty { "abcdefghijklmnopqrstuvwxyz0123456789" }
        return (1..length.coerceIn(4, 128)).map { pool[secureRandom.nextInt(pool.length)] }.joinToString("")
    }

    data class PasswordStrength(val score: Int, val label: String, val entropyBits: Int)

    fun evaluatePasswordStrength(password: String): PasswordStrength {
        if (password.isEmpty()) return PasswordStrength(0, "Empty", 0)
        var charset = 0
        if (password.any { it.isLowerCase() }) charset += 26
        if (password.any { it.isUpperCase() }) charset += 26
        if (password.any { it.isDigit() }) charset += 10
        if (password.any { !it.isLetterOrDigit() }) charset += 32
        val entropy = (password.length * log2(charset.coerceAtLeast(1).toDouble())).toInt()
        val (score, label) = when {
            entropy < 30 -> 1 to "Weak"
            entropy < 50 -> 2 to "Fair"
            entropy < 75 -> 3 to "Strong"
            else -> 4 to "Very Strong"
        }
        return PasswordStrength(score, label, entropy)
    }

    fun toTitleCase(input: String): String =
        input.lowercase().split(Regex("\\s+")).joinToString(" ") { w ->
            w.replaceFirstChar { it.uppercase() }
        }

    fun toSnakeCase(input: String): String =
        input.trim().replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').lowercase()

    fun toKebabCase(input: String): String =
        input.trim().replace(Regex("[^a-zA-Z0-9]+"), "-").trim('-').lowercase()

    fun toCamelCase(input: String): String {
        val parts = input.trim().split(Regex("[^a-zA-Z0-9]+")).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return ""
        return parts.first().lowercase() + parts.drop(1).joinToString("") { w ->
            w.lowercase().replaceFirstChar { it.uppercase() }
        }
    }
}
