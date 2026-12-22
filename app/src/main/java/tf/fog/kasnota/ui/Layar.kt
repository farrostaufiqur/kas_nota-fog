package tf.fog.kasnota.ui

import tf.fog.kasnota.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import android.app.Activity
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.core.view.WindowCompat
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

/** Lebar isi paling besar; di tablet isi ditengahkan, tidak melar selebar layar. */
val LEBAR_ISI = 720.dp

/** Bilah sistem + takik kamera (penting saat mendatar). */
val tepiLayar: WindowInsets
    @Composable get() = WindowInsets.systemBars.union(WindowInsets.displayCutout)

/** Sisi kiri layar, dipakai menu samping. */
val tepiKiri: WindowInsets
    @Composable get() = tepiLayar.only(WindowInsetsSides.Start)

/** Menu di sisi kiri: layar lebar (tablet, lipat terbuka) atau mendatar yang terlalu pendek untuk bilah bawah. */
@Composable
fun layarLebar(): Boolean = LocalConfiguration.current.let {
    it.screenWidthDp >= 600 || (it.screenHeightDp < 480 && it.screenWidthDp > it.screenHeightDp)
}

/**
 * Isi layar di dalam Scaffold: menghindari bilah atas/bawah, menyusut di atas papan ketik (Android 15+ tidak lagi
 * mengecilkan jendela sendiri), dan dibatasi lebarnya di tablet.
 */
fun Modifier.isiLayar(padding: PaddingValues): Modifier = this
    .fillMaxSize()
    .padding(padding)
    .consumeWindowInsets(padding)
    .imePadding()
    .wrapContentWidth(Alignment.CenterHorizontally)
    .widthIn(max = LEBAR_ISI)
    .fillMaxWidth()

/** Label menu: huruf berhenti membesar di layar sempit supaya nama tab tetap utuh ("Pengaturan", bukan "Pengat…"). */
@Composable
fun LabelTab(nama: String) {
    val skala = LocalDensity.current.fontScale
    val batas = if (LocalConfiguration.current.screenWidthDp < 400) 1f else 1.3f
    var ukuran by remember(nama, skala, batas) { mutableStateOf(12f * batas.coerceAtMost(skala) / skala) }
    Text(
        nama, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, letterSpacing = 0.sp,
        fontSize = ukuran.sp,
        // nama panjang ("Transactions") mengecil sedikit, tidak dipotong titik-titik
        onTextLayout = { if (it.isLineEllipsized(0) && ukuran * skala > 9f) ukuran -= 0.5f / skala },
    )
}


/** Teks satu baris yang mengecil sampai muat, supaya nominal tidak patah di layar sempit. Dihitung ulang bila lebarnya berubah. */
@Composable
fun TeksMuat(
    teks: String,
    warna: Color,
    dasar: TextStyle = MaterialTheme.typography.bodySmall,
    tebal: FontWeight = FontWeight.SemiBold,
) {
    val skala = LocalDensity.current.fontScale
    BoxWithConstraints {
        var ukuran by remember(teks, maxWidth, LocalDensity.current.fontScale) { mutableStateOf(dasar.fontSize) }
        Text(
            teks, color = warna, fontWeight = tebal, style = dasar.copy(fontSize = ukuran),
            maxLines = 1, softWrap = false,
            onTextLayout = { if (it.didOverflowWidth && ukuran.value * skala > 7f) ukuran = (ukuran.value - 0.5f).sp },
        )
    }
}

/** Layar berlatar gelap (splash): ikon jam dan baterai putih selama layar ini tampil. */
@Composable
fun IkonBilahTerang() {
    val view = LocalView.current
    DisposableEffect(Unit) {
        val kendali = (view.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) }
        kendali?.isAppearanceLightStatusBars = false
        onDispose { kendali?.isAppearanceLightStatusBars = true }
    }
}

/**
 * Kolom saringan tanggal. Seluruh kolom bisa diketuk, dan tanggal mengecil sampai muat:
 * OutlinedTextField menyisakan terlalu sedikit tempat sehingga di HP kecil tanggalnya terpotong.
 */
@Composable
fun KolomTanggal(label: String, nilai: String, onPilih: () -> Unit, onHapus: () -> Unit, modifier: Modifier = Modifier) {
    val warnaLabel = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        onClick = onPilih,
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.heightIn(min = 56.dp),
    ) {
        Row(Modifier.padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                if (nilai.isEmpty()) {
                    Text(label, color = warnaLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                } else {
                    Text(label, color = warnaLabel, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TeksMuat(nilai, MaterialTheme.colorScheme.onSurface, MaterialTheme.typography.bodyLarge, FontWeight.Normal)
                }
            }
            if (nilai.isEmpty()) {
                Icon(Icons.Filled.DateRange, contentDescription = stringResource(R.string.pick_date), tint = warnaLabel, modifier = Modifier.padding(horizontal = 12.dp))
            } else {
                IconButton(onClick = onHapus) { Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.clear_filter), tint = warnaLabel) }
            }
        }
    }
}
