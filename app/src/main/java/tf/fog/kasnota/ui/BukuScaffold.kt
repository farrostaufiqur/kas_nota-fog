package tf.fog.kasnota.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import tf.fog.kasnota.R
import tf.fog.kasnota.data.db.AppDatabase
import tf.fog.kasnota.data.db.BukuEntity

private const val TAB_BERANDA = 0
private const val TAB_TRANSAKSI = 1
private const val TAB_KELOMPOK = 2
private const val TAB_PENGATURAN = 3

/** Destinasi utama per buku: 4 tab (Beranda, Transaksi, Kelompok, Pengaturan). Tanpa
 * tombol sinkron/reload di title bar (aplikasi 100% lokal). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BukuScaffold(nav: NavController, db: AppDatabase, bukuId: Int) {
    var tab by rememberSaveable { mutableIntStateOf(TAB_BERANDA) }
    var buku by remember { mutableStateOf<BukuEntity?>(null) }

    LaunchedEffect(bukuId) { buku = db.bukuDao().getById(bukuId) }
    LaunchedEffect(nav.currentBackStackEntry) { buku = db.bukuDao().getById(bukuId) }

    val lebar = layarLebar()
    val tabs = listOf(
        Triple(TAB_BERANDA, Icons.Filled.Home, stringResource(R.string.tab_home)),
        Triple(TAB_TRANSAKSI, Icons.AutoMirrored.Filled.List, stringResource(R.string.tab_transactions)),
        Triple(TAB_KELOMPOK, Icons.Filled.Groups, stringResource(R.string.tab_groups)),
        Triple(TAB_PENGATURAN, Icons.Filled.Settings, stringResource(R.string.tab_settings)),
    )

    Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    if (lebar) {
        NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            windowInsets = tepiLayar.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical),
        ) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                tabs.forEach { (nomor, ikon, nama) ->
                    NavigationRailItem(
                        selected = tab == nomor,
                        onClick = { tab = nomor },
                        icon = { Icon(ikon, contentDescription = null) },
                        label = { LabelTab(nama) },
                    )
                }
            }
        }
    }
    Scaffold(
        modifier = Modifier.weight(1f).then(if (lebar) Modifier.consumeWindowInsets(tepiKiri) else Modifier),
        contentWindowInsets = tepiLayar,
        topBar = {
            TopAppBar(
                windowInsets = tepiLayar.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
                title = {
                    Text(
                        when (tab) {
                            TAB_BERANDA -> buku?.nama ?: stringResource(R.string.tab_home)
                            TAB_TRANSAKSI -> stringResource(R.string.tab_transactions)
                            TAB_KELOMPOK -> stringResource(R.string.tab_groups)
                            else -> stringResource(R.string.tab_settings)
                        },
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        },
        bottomBar = {
            if (!lebar) NavigationBar {
                tabs.forEach { (nomor, ikon, nama) ->
                    NavigationBarItem(
                        selected = tab == nomor,
                        onClick = { tab = nomor },
                        icon = { Icon(ikon, contentDescription = null) },
                        label = { LabelTab(nama) },
                    )
                }
            }
        },
    ) { padding ->
        Box(modifier = Modifier.isiLayar(padding)) {
            when (tab) {
                TAB_BERANDA -> BerandaBody(nav, db, bukuId)
                TAB_TRANSAKSI -> DaftarTransaksiBody(nav, db, bukuId, buku)
                TAB_KELOMPOK -> KelompokListBody(nav, db, bukuId, buku)
                else -> PengaturanBody(nav, db, bukuId)
            }
        }
    }
    }
}
