package com.example.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object Formatters {
    private val inrFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
        maximumFractionDigits = 0
    }

    private val indianPhoneRegex = Regex("^[6-9][0-9]{9}$")

    fun formatInr(amount: Long): String = inrFormat.format(amount)
    fun formatInr(amount: Int): String = inrFormat.format(amount)

    fun formatInrCompact(amount: Long): String = when {
        amount >= 100_000 -> String.format(Locale("en", "IN"), "₹%.1fL", amount / 100_000.0)
        amount >= 1_000 -> {
            val k = amount / 1_000.0
            if (k % 1.0 == 0.0) "₹${k.toInt()}k" else String.format(Locale("en", "IN"), "₹%.1fk", k)
        }
        else -> "₹$amount"
    }

    fun bhkLabel(bhk: Long): String = when {
        bhk <= 0L -> "Room / 1 RK"
        bhk >= 4L -> "4+ BHK"
        else -> "$bhk BHK"
    }

    fun bhkChipLabel(bhk: Int): String = when {
        bhk <= 0 -> "Room / 1 RK"
        bhk >= 4 -> "4+ BHK"
        else -> "$bhk BHK"
    }

    fun isValidIndianPhone(raw: String): Boolean =
        indianPhoneRegex.matches(raw.trim())

    fun sanitizePhoneDigits(raw: String): String =
        raw.filter { it.isDigit() }.take(10)

    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        if ((lat1 == 0.0 && lon1 == 0.0) || (lat2 == 0.0 && lon2 == 0.0)) return Double.MAX_VALUE
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        val c = 2 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return r * c
    }

    fun formatDistance(km: Double): String = when {
        km >= 1000.0 || km == Double.MAX_VALUE -> "Nearby"
        km < 1.0 -> "${(km * 1000).toInt().coerceAtLeast(50)} m away"
        else -> String.format(Locale.US, "%.1f km away", km)
    }

    fun todayIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date())
    }

    fun upcomingVisitDates(days: Int = 14): List<Pair<String, String>> {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val displayFmt = SimpleDateFormat("EEE, d MMM", Locale.ENGLISH)
        val cal = Calendar.getInstance()
        return (0 until days).map { offset ->
            cal.time = Date()
            cal.add(Calendar.DAY_OF_YEAR, offset)
            val iso = isoFmt.format(cal.time)
            val label = when (offset) {
                0 -> "Today"
                1 -> "Tomorrow"
                else -> displayFmt.format(cal.time)
            }
            iso to label
        }
    }

    fun formatDisplayDate(iso: String): String {
        return try {
            val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val outFmt = SimpleDateFormat("EEE, d MMM yyyy", Locale.ENGLISH)
            val date = inFmt.parse(iso) ?: return iso
            outFmt.format(date)
        } catch (_: Exception) {
            iso
        }
    }

    fun formatTime(epochMillis: Long?): String {
        if (epochMillis == null || epochMillis <= 0L) return ""
        val calNow = Calendar.getInstance()
        val calMsg = Calendar.getInstance().apply { timeInMillis = epochMillis }
        return if (calNow.get(Calendar.YEAR) == calMsg.get(Calendar.YEAR) &&
            calNow.get(Calendar.DAY_OF_YEAR) == calMsg.get(Calendar.DAY_OF_YEAR)
        ) {
            SimpleDateFormat("h:mm a", Locale.ENGLISH).format(Date(epochMillis))
        } else {
            SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date(epochMillis))
        }
    }

    val defaultTimeSlots = listOf(
        "9:00 AM - 10:00 AM",
        "10:30 AM - 11:30 AM",
        "12:00 PM - 1:00 PM",
        "3:00 PM - 4:00 PM",
        "5:00 PM - 6:00 PM",
        "6:30 PM - 7:30 PM"
    )
}

object Base64BitmapCache {
    private val cache = object : LruCache<String, Bitmap>(40) {}

    fun decode(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        val key = "${base64.length}_${base64.hashCode()}"
        cache.get(key)?.let { return it }
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (bitmap != null) {
                cache.put(key, bitmap)
            }
            bitmap
        } catch (_: Exception) {
            null
        }
    }
}
