package com.finanstakip.app

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object Type { const val INCOME = "INCOME"; const val EXPENSE = "EXPENSE"; const val SAVING = "SAVING"
    val all = listOf(INCOME, EXPENSE, SAVING) }

/** Tutar, kayan noktalı hatayı önlemek için kuruş cinsinden Long saklanır. Ay/yıl tarihten türetilip ayrıca kaydedilir. */
@Entity(tableName = "entries", indices = [Index("type"), Index("year", "month")])
data class Entry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val description: String,
    val category: String,
    val amountMinor: Long,
    val dateEpochDay: Long,
    val year: Int,
    val month: Int
)

fun Entry.date(): LocalDate = LocalDate.ofEpochDay(dateEpochDay)

@Dao
abstract class EntryDao {
    @Query("SELECT * FROM entries ORDER BY dateEpochDay DESC") abstract fun observeAll(): Flow<List<Entry>>
    @Insert abstract suspend fun insert(e: Entry)
    @Insert abstract suspend fun insertAll(l: List<Entry>)
    @Update abstract suspend fun update(e: Entry)
    @Delete abstract suspend fun delete(e: Entry)
    @Query("DELETE FROM entries") abstract suspend fun clear()
    @Transaction open suspend fun replaceAll(l: List<Entry>) { clear(); insertAll(l) }
}

@Database(entities = [Entry::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): EntryDao
    companion object {
        @Volatile private var inst: AppDb? = null
        fun get(c: Context): AppDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(c.applicationContext, AppDb::class.java, "finans.db").build().also { inst = it }
        }
    }
}

val MONTHS = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")
val DF: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")
fun typeLabel(t: String) = when (t) { Type.INCOME -> "Gelir"; Type.EXPENSE -> "Gider"; else -> "Birikim" }
fun categories(t: String) = when (t) {
    Type.INCOME -> listOf("Maaş", "Ek Gelir", "Prim", "Serbest İş", "Diğer")
    Type.EXPENSE -> listOf("Kira", "Fatura", "Market", "Ulaşım", "Alışveriş", "Eğlence", "Sağlık", "Diğer")
    else -> listOf("Nakit", "Altın", "Döviz", "Borsa", "Mevduat", "Diğer")
}

/** "1.234,56", "1234,56", "1234.5" gibi girdileri kuruşa çevirir; geçersiz veya <=0 ise null. */
fun parseMinor(s: String): Long? {
    var t = s.trim().replace(" ", "").replace("₺", "")
    if (t.isEmpty()) return null
    t = when {
        ',' in t -> t.replace(".", "").replace(',', '.')
        t.count { it == '.' } == 1 && t.substringAfter('.').length <= 2 -> t
        else -> t.replace(".", "")
    }
    return try {
        BigDecimal(t).setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact().takeIf { it > 0 }
    } catch (e: Exception) { null }
}

fun money(minor: Long): String =
    DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale("tr", "TR"))).format(BigDecimal.valueOf(minor, 2)) + " ₺"
