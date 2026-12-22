package tf.fog.kasnota

import androidx.room.DatabaseConfiguration
import androidx.room.InvalidationTracker
import androidx.sqlite.db.SupportSQLiteOpenHelper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tf.fog.kasnota.data.DisplayRow
import tf.fog.kasnota.data.Period
import tf.fog.kasnota.data.computeBerandaSummary
import tf.fog.kasnota.data.computeBucketCounts
import tf.fog.kasnota.data.computeJenisDistribution
import tf.fog.kasnota.data.flatTransaksiForRange
import tf.fog.kasnota.data.listKelompokPage
import tf.fog.kasnota.data.listTransaksiWithSaldo
import tf.fog.kasnota.data.db.AppDatabase
import tf.fog.kasnota.data.db.BukuDao
import tf.fog.kasnota.data.db.BuktiDao
import tf.fog.kasnota.data.db.OpsiDao
import tf.fog.kasnota.data.db.KelompokDao
import tf.fog.kasnota.data.db.KelompokEntity
import tf.fog.kasnota.data.db.TransaksiDao
import tf.fog.kasnota.data.db.TransaksiEntity
import java.lang.reflect.Proxy
import java.time.LocalDate

/** Saldo, rekap periode, persen, dan paginasi. Nominalnya sengaja melewati batas Int (2,147 miliar): bug lama membuat saldo berbalik minus. */
class TransaksiRepoTest {
    private val hariIni = LocalDate.now()
    private val miliar = 1_000_000_000

    private var nomor = 0L
    private fun trx(tgl: LocalDate, masuk: Int = 0, keluar: Int = 0, jenis: String? = null, kelompok: Long? = null, deskripsi: String = "x") =
        TransaksiEntity(
            localId = ++nomor, bukuId = 1, kelompokLocalId = kelompok, tanggal = tgl.toString(), jenis = jenis,
            deskripsi = deskripsi, masuk = masuk, keluar = keluar, updatedAt = "", clientUuid = "$nomor",
        )

    private fun kelompok(id: Long, kegiatan: String, tgl: LocalDate = hariIni) =
        KelompokEntity(localId = id, bukuId = 1, tanggal = tgl.toString(), kegiatan = kegiatan, updatedAt = "", clientUuid = "k$id")

    /** DAO tiruan: hanya fungsi yang dipakai TransaksiRepo; yang lain melempar galat supaya ketahuan. */
    private inline fun <reified T> dao(crossinline jawab: (String, Array<Any?>) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, m, a -> jawab(m.name, a ?: emptyArray()) } as T

    private fun db(transaksi: List<TransaksiEntity>, kelompok: List<KelompokEntity> = emptyList()): AppDatabase {
        val urut = transaksi.sortedWith(compareBy({ it.tanggal }, { it.localId }))
        val t = dao<TransaksiDao> { nama, a ->
            when (nama) {
                "getAllForSaldo" -> urut
                "listForKelompok" -> urut.filter { it.kelompokLocalId == a[0] }
                else -> error("tidak ditiru: $nama")
            }
        }
        val k = dao<KelompokDao> { nama, a ->
            when (nama) {
                "getAll" -> kelompok
                "findByLocalId" -> kelompok.firstOrNull { it.localId == a[0] }
                else -> error("tidak ditiru: $nama")
            }
        }
        return DbTiruan(t, k)
    }

    @Test
    fun saldoDanRekapMelewatiBatasInt() = runBlocking {
        val s = computeBerandaSummary(db(listOf(trx(hariIni, masuk = 2 * miliar), trx(hariIni, masuk = 2 * miliar), trx(hariIni, keluar = 500_000))), 1)
        assertEquals(3_999_500_000L, s.saldo)
        assertEquals(4_000_000_000L, s.pekanIni.masuk)
        assertEquals(500_000L, s.pekanIni.keluar)
    }

    @Test
    fun rekapHanyaMenghitungPeriodenya() = runBlocking {
        val s = computeBerandaSummary(
            db(
                listOf(
                    trx(hariIni.minusDays(6), masuk = 1), trx(hariIni.minusDays(7), masuk = 10),
                    trx(hariIni.minusDays(29), masuk = 100), trx(hariIni.minusDays(30), masuk = 1000),
                    trx(hariIni.minusYears(2), masuk = 10_000),
                )
            ), 1,
        )
        assertEquals(1L, s.pekanIni.masuk)
        assertEquals(111L, s.bulanIni.masuk)
        assertEquals(1111L, s.tahunIni.masuk)
        assertEquals(11_111L, s.saldo)
    }

    @Test
    fun distribusiJenisUrutDanTidakMeluap() = runBlocking {
        val d = computeJenisDistribution(
            db(
                listOf(
                    trx(hariIni, masuk = 2 * miliar, jenis = "Infak"), trx(hariIni, keluar = 2 * miliar, jenis = "Infak"),
                    trx(hariIni, masuk = 25_000_000, jenis = "SPP"), trx(hariIni, keluar = 1000, jenis = " "),
                )
            ), 1, Period.PEKAN,
        )
        assertEquals(listOf(4_000_000_000L, 25_000_000L, 1000L), d.map { it.nominal })
        assertEquals("Infak", d.first().jenis)
        assertEquals(4_025_001_000L, d.sumOf { it.nominal })
    }

    @Test
    fun saldoBerjalanDanKelompokDigabung() = runBlocking {
        val hal = listTransaksiWithSaldo(
            db(
                listOf(
                    trx(hariIni.minusDays(3), masuk = 2 * miliar, deskripsi = "awal"),
                    trx(hariIni.minusDays(2), masuk = 1 * miliar, kelompok = 7), trx(hariIni.minusDays(1), masuk = 1 * miliar, kelompok = 7),
                    trx(hariIni.minusDays(2), keluar = 300, deskripsi = "beli kertas"),
                ),
                listOf(kelompok(7, "Iuran", hariIni.minusDays(1))),
            ), 1, null, null, null, 1,
        )
        assertEquals(3, hal.total)
        val k = hal.items.first() as DisplayRow.Kelompok
        assertEquals(2, k.count)
        assertEquals(2_000_000_000L, k.masuk)
        assertEquals(3_999_999_700L, k.saldo)
        assertEquals(2_000_000_000L, hal.items.last().saldo)
    }

    @Test
    fun cariTanggalDanPaginasi() = runBlocking {
        val d = db((0 until 45).map { trx(hariIni.minusDays(it.toLong()), masuk = 1000 + it, deskripsi = if (it % 10 == 0) "Listrik" else "Lain") })
        assertEquals(3, listTransaksiWithSaldo(d, 1, null, null, null, 1).pages)
        val akhir = listTransaksiWithSaldo(d, 1, null, null, null, 99)
        assertEquals(3, akhir.page)
        assertEquals(5, akhir.items.size)
        assertEquals(5, listTransaksiWithSaldo(d, 1, null, null, " listrik ", 1).total)
        assertEquals(1, listTransaksiWithSaldo(d, 1, null, null, "1044", 1).total)
        assertEquals(3, listTransaksiWithSaldo(d, 1, hariIni.minusDays(4).toString(), hariIni.minusDays(2).toString(), null, 1).total)
        assertEquals(1, listTransaksiWithSaldo(d, 1, null, null, "tidak ada", 1).pages)
    }

    @Test
    fun daftarKelompokDanJumlahPerHari() = runBlocking {
        val d = db(
            listOf(trx(hariIni, masuk = 2 * miliar, kelompok = 1), trx(hariIni, masuk = 2 * miliar, kelompok = 1), trx(hariIni.minusDays(1), keluar = 5)),
            listOf(kelompok(1, "Iuran Kelas"), kelompok(2, "Wisata")),
        )
        val hal = listKelompokPage(d, 1, null, null, "iuran", 1)
        assertEquals(1, hal.total)
        assertEquals(4_000_000_000L, hal.items.single().masuk)
        val hari = computeBucketCounts(d, 1, Period.PEKAN).map { it.count }
        assertEquals(listOf(0, 0, 0, 0, 0, 1, 2), hari)
        assertEquals(30, computeBucketCounts(d, 1, Period.BULAN).size)
        assertTrue(computeBucketCounts(d, 1, Period.TAHUN).let { it.size == 12 && it.sumOf { b -> b.count } == 3 })
    }

    @Test
    fun laporanMemakaiSaldoSejakAwal() = runBlocking {
        val d = db(
            listOf(
                trx(hariIni.minusDays(9), masuk = 2 * miliar), trx(hariIni.minusDays(2), masuk = 2 * miliar, kelompok = 4),
                trx(hariIni.minusDays(1), keluar = 100), trx(hariIni, masuk = 1),
            ),
            listOf(kelompok(4, "Iuran")),
        )
        val r = flatTransaksiForRange(d, 1, hariIni.minusDays(2).toString(), hariIni.minusDays(1).toString())
        assertEquals(listOf(4_000_000_000L, 3_999_999_900L), r.rows.map { it.saldo })
        assertEquals("Iuran", r.rows.first().kegiatan)
        assertEquals(2_000_000_000L, r.totalMasuk)
        assertEquals(100L, r.totalKeluar)
        assertEquals(3_999_999_900L, r.saldoAkhir)
    }

    @Suppress("OVERRIDE_DEPRECATION")
    private class DbTiruan(private val t: TransaksiDao, private val k: KelompokDao) : AppDatabase() {
        override fun transaksiDao(): TransaksiDao = t
        override fun kelompokDao(): KelompokDao = k
        override fun bukuDao(): BukuDao = error("tidak ditiru")
        override fun opsiDao(): OpsiDao = error("tidak ditiru")
        override fun buktiDao(): BuktiDao = error("tidak ditiru")
        override fun clearAllTables() = Unit
        override fun createInvalidationTracker() = InvalidationTracker(this, "transaksi")
        override fun createOpenHelper(config: DatabaseConfiguration): SupportSQLiteOpenHelper = error("tidak ditiru")
    }
}
