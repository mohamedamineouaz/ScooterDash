package com.scooterdash

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.delay
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.TilesOverlay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val Panel = Color(0xFF17171F)
val Accent = Color(0xFFC77DFF)

@Composable
fun ScooterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(primary = Accent, background = Color.Black, surface = Panel),
        content = content
    )
}

// ---------- layout editing helpers ----------
fun List<List<TileType>>.moveCol(i: Int, d: Int): List<List<TileType>> {
    val j = i + d
    if (j !in indices) return this
    return toMutableList().also { val t = it[i]; it[i] = it[j]; it[j] = t }
}

fun List<List<TileType>>.removeTile(ci: Int, ti: Int): List<List<TileType>> =
    mapIndexed { c, col -> if (c == ci) col.filterIndexed { t, _ -> t != ti } else col }
        .filter { it.isNotEmpty() }

fun List<List<TileType>>.addTile(ci: Int, t: TileType): List<List<TileType>> =
    mapIndexed { c, col -> if (c == ci) col + t else col }

// ---------- root ----------
@Composable
fun DashboardRoot(hub: LocationHub) {
    val ctx = LocalContext.current
    var cfg by remember { mutableStateOf(ConfigStore.load(ctx)) }
    var edit by remember { mutableStateOf(false) }
    val save: (Config) -> Unit = { cfg = it; ConfigStore.save(ctx, it) }

    Row(Modifier.fillMaxSize().background(Color.Black).padding(8.dp)) {
        Rail(cfg, edit, { edit = !edit }, save)
        Row(Modifier.weight(1f).fillMaxHeight()) {
            cfg.cols.forEachIndexed { ci, col ->
                Column(
                    Modifier.weight(col.maxOf { it.weight }).fillMaxHeight().padding(horizontal = 4.dp)
                ) {
                    col.forEachIndexed { ti, tile ->
                        Box(
                            Modifier.weight(1f).fillMaxWidth().padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(24.dp)).background(Panel)
                        ) {
                            TileContent(tile, hub, cfg.darkMap)
                            if (edit) {
                                Row(
                                    Modifier.align(Alignment.TopEnd).padding(8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Chip("◀") { save(cfg.copy(cols = cfg.cols.moveCol(ci, -1))) }
                                    Chip("▶") { save(cfg.copy(cols = cfg.cols.moveCol(ci, 1))) }
                                    Chip("✕") { save(cfg.copy(cols = cfg.cols.removeTile(ci, ti))) }
                                }
                            }
                        }
                    }
                    if (edit) {
                        AddTile(Modifier.align(Alignment.CenterHorizontally)) { t ->
                            save(cfg.copy(cols = cfg.cols.addTile(ci, t)))
                        }
                    }
                }
            }
            if (edit) {
                AddTile(Modifier.align(Alignment.CenterVertically)) { t ->
                    save(cfg.copy(cols = cfg.cols + listOf(listOf(t))))
                }
            }
        }
    }
}

@Composable
fun TileContent(t: TileType, hub: LocationHub, darkMap: Boolean) {
    when (t) {
        TileType.SPEED -> SpeedTile(hub)
        TileType.MAP -> MapTile(hub, darkMap)
        TileType.MUSIC -> MusicTile()
        TileType.NOTIFS -> NotifsTile()
        TileType.CLOCK -> ClockTile()
    }
}

// ---------- small widgets ----------
@Composable
fun Chip(text: String, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(Color(0xCC000000)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(text, fontSize = 16.sp) }
}

@Composable
fun AddTile(modifier: Modifier, onPick: (TileType) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier.padding(6.dp)) {
        Chip("+") { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            TileType.values().forEach { t ->
                DropdownMenuItem(text = { Text(t.label) }, onClick = { open = false; onPick(t) })
            }
        }
    }
}

@Composable
fun MediaBtn(kind: String, dp: Dp = 52.dp, onClick: () -> Unit) {
    Canvas(Modifier.size(dp).clip(CircleShape).clickable(onClick = onClick).padding(14.dp)) {
        val w = size.width
        val h = size.height
        val c = Color.White
        when (kind) {
            "play" -> drawPath(Path().apply {
                moveTo(0f, 0f); lineTo(w, h / 2); lineTo(0f, h); close()
            }, c)
            "pause" -> {
                drawRect(c, Offset(0f, 0f), Size(w * 0.35f, h))
                drawRect(c, Offset(w * 0.65f, 0f), Size(w * 0.35f, h))
            }
            "next" -> {
                drawPath(Path().apply {
                    moveTo(0f, 0f); lineTo(w * 0.8f, h / 2); lineTo(0f, h); close()
                }, c)
                drawRect(c, Offset(w * 0.85f, 0f), Size(w * 0.15f, h))
            }
            "prev" -> {
                drawPath(Path().apply {
                    moveTo(w, 0f); lineTo(w * 0.2f, h / 2); lineTo(w, h); close()
                }, c)
                drawRect(c, Offset(0f, 0f), Size(w * 0.15f, h))
            }
        }
    }
}

@Composable
fun rememberListenerEnabled(): Boolean {
    val ctx = LocalContext.current
    val enabled by produceState(false) {
        while (true) {
            value = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
            delay(2000)
        }
    }
    return enabled
}

@Composable
fun NeedAccess() {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Text("Notification access needed", fontWeight = FontWeight.Bold)
        Spacer(Modifier.size(8.dp))
        Button(onClick = {
            ctx.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }) { Text("Enable") }
    }
}

// ---------- tiles ----------
@Composable
fun SpeedTile(hub: LocationHub) {
    val v by hub.speedKmh.collectAsState()
    val loc by hub.location.collectAsState()
    Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        Text(v.toInt().toString(), fontSize = 88.sp, fontWeight = FontWeight.Bold)
        Text(if (loc == null) "searching GPS…" else "km/h", color = Color.Gray, fontSize = 18.sp)
    }
}

@Composable
fun ClockTile() {
    val now by produceState(System.currentTimeMillis()) {
        while (true) { value = System.currentTimeMillis(); delay(1000) }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now)),
            fontSize = 64.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun MusicTile() {
    val enabled = rememberListenerEnabled()
    val m by DashState.music.collectAsState()
    if (!enabled) { NeedAccess(); return }
    Box(Modifier.fillMaxSize()) {
        m.art?.let {
            Image(bitmap = it.asImageBitmap(), contentDescription = null,
                modifier = Modifier.fillMaxSize().alpha(0.45f), contentScale = ContentScale.Crop)
        }
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
            Text(m.title.ifEmpty { "Nothing playing" }, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(m.artist, color = Color.LightGray, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MediaBtn("prev") { DashState.controller?.transportControls?.skipToPrevious() }
                MediaBtn(if (m.playing) "pause" else "play") {
                    val tc = DashState.controller?.transportControls
                    if (m.playing) tc?.pause() else tc?.play()
                }
                MediaBtn("next") { DashState.controller?.transportControls?.skipToNext() }
            }
        }
    }
}

@Composable
fun NotifsTile() {
    val enabled = rememberListenerEnabled()
    val list by DashState.notifs.collectAsState()
    if (!enabled) { NeedAccess(); return }
    if (list.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No notifications", color = Color.Gray)
        }
    } else {
        LazyColumn(Modifier.fillMaxSize().padding(12.dp)) {
            items(list, key = { it.key }) { n ->
                Column(Modifier.padding(vertical = 6.dp)) {
                    Text(n.app, color = Accent, fontSize = 12.sp)
                    Text(n.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(n.text, color = Color.LightGray, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun MapTile(hub: LocationHub, dark: Boolean) {
    val ctx = LocalContext.current
    val loc by hub.location.collectAsState()
    val mapView = remember {
        Configuration.getInstance().load(ctx, ctx.getSharedPreferences("osm", 0))
        Configuration.getInstance().userAgentValue = ctx.packageName
        MapView(ctx).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            controller.setZoom(17.0)
        }
    }
    val marker = remember { Marker(mapView) }

    DisposableEffect(Unit) {
        mapView.overlays.add(marker)
        mapView.onResume()
        onDispose {
            mapView.overlays.remove(marker)
            mapView.onPause()
            mapView.onDetach()
        }
    }
    LaunchedEffect(dark) {
        mapView.overlayManager.tilesOverlay.setColorFilter(if (dark) TilesOverlay.INVERT_COLORS else null)
        mapView.invalidate()
    }
    LaunchedEffect(loc) {
        loc?.let { l ->
            val p = GeoPoint(l.latitude, l.longitude)
            marker.position = p
            mapView.controller.animateTo(p)
            if (l.hasBearing() && l.speed > 1.5f) mapView.mapOrientation = -l.bearing
            mapView.invalidate()
        }
    }
    AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
}

// ---------- left rail: app shortcuts + settings ----------
@Composable
fun Rail(cfg: Config, edit: Boolean, onEdit: () -> Unit, onCfg: (Config) -> Unit) {
    val ctx = LocalContext.current
    var picker by remember { mutableStateOf<String?>(null) } // "add" or "launch"
    fun launch(pkg: String) {
        ctx.packageManager.getLaunchIntentForPackage(pkg)?.let {
            ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    Column(
        Modifier.width(72.dp).fillMaxHeight().padding(end = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            cfg.apps.forEach { pkg ->
                AppIcon(pkg) { if (edit) onCfg(cfg.copy(apps = cfg.apps - pkg)) else launch(pkg) }
            }
        }
        if (edit) {
            Chip(if (cfg.darkMap) "☾" else "☀") { onCfg(cfg.copy(darkMap = !cfg.darkMap)) }
            Chip("+") { picker = "add" }
        }
        Chip("⊞") { picker = "launch" }
        Chip(if (edit) "✓" else "⚙") { onEdit() }
    }

    picker?.let { mode ->
        AppPicker(onDismiss = { picker = null }) { pkg ->
            picker = null
            if (mode == "add") onCfg(cfg.copy(apps = (cfg.apps + pkg).distinct())) else launch(pkg)
        }
    }
}

@Composable
fun AppIcon(pkg: String, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val bmp = remember(pkg) {
        runCatching { ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull()
    }
    if (bmp != null) {
        Image(bitmap = bmp, contentDescription = null,
            modifier = Modifier.size(52.dp).clip(CircleShape).clickable(onClick = onClick))
    }
}

@Composable
fun AppPicker(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val ctx = LocalContext.current
    val apps = remember {
        val pm = ctx.packageManager
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(i, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != ctx.packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        text = {
            LazyColumn(Modifier.heightIn(max = 260.dp)) {
                items(apps) { (pkg, label) ->
                    Text(label, Modifier.fillMaxWidth().clickable { onPick(pkg) }.padding(14.dp), fontSize = 18.sp)
                }
            }
        }
    )
}
