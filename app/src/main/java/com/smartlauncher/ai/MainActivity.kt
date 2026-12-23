package com.smartlauncher.ai

import androidx.compose.foundation.verticalScroll
import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.content.ComponentName
import android.graphics.drawable.Drawable
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.BatteryManager
import android.os.PowerManager
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class AppEntry(val label: String, val packageName: String, val activityName: String)
private data class LauncherTheme(
    val name: String,
    val subtitle: String,
    val colors: List<Color>,
    val accent: Color,
    val muted: Color,
    val font: FontFamily,
    val radius: Int,
    val layout: String,
    val lightStatusIcons: Boolean = false
)

private val launcherThemes = listOf(
    LauncherTheme("Cyberpunk 3D", "NEON • DEPTH • FUTURE", listOf(Color(0xFF050B1C), Color(0xFF101C43), Color(0xFF29104A)), Color(0xFF54E8FF), Color(0xFF9CB8E8), FontFamily.Monospace, 24, "cyber"),
    LauncherTheme("Obsidian Luxury", "TIMELESS • REFINED • GOLD", listOf(Color(0xFF090909), Color(0xFF211B13), Color(0xFF100F0D)), Color(0xFFD8B56D), Color(0xFFC6BDAE), FontFamily.Serif, 18, "luxury"),
    LauncherTheme("Crystal Glass", "SOFT • TRANSLUCENT • CLEAR", listOf(Color(0xFF10243A), Color(0xFF385C79), Color(0xFF182D4A)), Color(0xFFB9F2FF), Color(0xFFD5E8F3), FontFamily.SansSerif, 30, "glass"),
    LauncherTheme("Neon Galaxy", "COSMIC • VIOLET • GLOW", listOf(Color(0xFF09051E), Color(0xFF28104D), Color(0xFF080D2C)), Color(0xFFC99BFF), Color(0xFFB9A9E8), FontFamily.SansSerif, 26, "galaxy"),
    LauncherTheme("Midnight Executive", "DARK • CALM • PROFESSIONAL", listOf(Color(0xFF101820), Color(0xFF1D303A), Color(0xFF0A1118)), Color(0xFF79D7C8), Color(0xFFB5C8CB), FontFamily.SansSerif, 20, "midnight"),
    LauncherTheme("Arctic Minimal", "CLEAN • BRIGHT • FOCUSED", listOf(Color(0xFFDAE8F2), Color(0xFFB7D0E0), Color(0xFFEAF2F7)), Color(0xFF176B87), Color(0xFF36566A), FontFamily.SansSerif, 22, "arctic", true),
    LauncherTheme("Emerald Prestige", "NATURE • DEPTH • ELEGANCE", listOf(Color(0xFF071C18), Color(0xFF123B30), Color(0xFF081A17)), Color(0xFF65D6A7), Color(0xFFA8D3BE), FontFamily.Serif, 24, "emerald"),
    LauncherTheme("Rose Gold", "WARM • MODERN • ELEGANT", listOf(Color(0xFF21151B), Color(0xFF4A2836), Color(0xFF171117)), Color(0xFFE6A5A9), Color(0xFFD9BBC2), FontFamily.Serif, 26, "rose")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { LauncherHome() }
    }
}

@Composable
private fun LauncherHome() {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = context as? Activity
    val prefs = remember { context.getSharedPreferences("launcher_v2", 0) }
    var apps by remember { mutableStateOf(emptyList<AppEntry>()) }
    var query by remember { mutableStateOf("") }
    var drawer by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var selectedTheme by remember { mutableIntStateOf(prefs.getInt("theme", 0).coerceIn(0, launcherThemes.lastIndex)) }
    var currentHour by remember { mutableIntStateOf(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)) }
    var iconSize by remember { mutableIntStateOf(prefs.getInt("icon_size", 54).coerceIn(42, 76)) }
    var voiceDialog by remember { mutableStateOf(false) }
    var voiceText by remember { mutableStateOf("শুনছি…") }
    var listening by remember { mutableStateOf(false) }
    var customIcons by remember { mutableStateOf(prefs.all.filterKeys { it.startsWith("icon:") }.mapKeys { it.key.removePrefix("icon:") }.mapValues { it.value as String }) }
    var installedIconPacks by remember { mutableStateOf(emptyList<String>()) }
    var selectedPack by remember { mutableStateOf(prefs.getString("icon_pack", "") ?: "") }
    var packStatus by remember { mutableStateOf("কোনো Icon Pack নির্বাচন করা হয়নি") }
    var ambientEnabled by remember { mutableStateOf(prefs.getBoolean("ambient", false)) }
    var focusMode by remember { mutableStateOf(prefs.getBoolean("focus", false)) }
    var wallpaperUri by remember { mutableStateOf(prefs.getString("wallpaper_uri", null)) }
    var wallpaperAccent by remember { mutableIntStateOf(prefs.getInt("wallpaper_accent", 0)) }
    var minutePulse by remember { mutableIntStateOf(0) }
    val powerManager = remember { context.getSystemService(PowerManager::class.java) }
    val batteryManager = remember { context.getSystemService(BatteryManager::class.java) }
    val batteryPercent = remember(minutePulse) { batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100 }
    val lowPower = (powerManager?.isPowerSaveMode == true) || batteryPercent <= 20

    LaunchedEffect(Unit) {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        apps = pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL).mapNotNull { item ->
            val label = item.loadLabel(pm)?.toString() ?: return@mapNotNull null
            AppEntry(label, item.activityInfo.packageName, item.activityInfo.name)
        }.distinctBy { it.packageName }.sortedBy { it.label.lowercase(Locale.getDefault()) }
        installedIconPacks = listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME")
            .flatMap { action -> pm.queryIntentActivities(Intent(action), PackageManager.MATCH_ALL).map { it.activityInfo.packageName } }.distinct()
        packStatus = if (installedIconPacks.isEmpty()) "কোনো compatible ADW/Nova icon pack পাওয়া যায়নি" else "${installedIconPacks.size}টি compatible pack পাওয়া গেছে"
    }

    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startListening(context, { voiceText = it }, { listening = it }, { phrase ->
            voiceText = phrase
            val match = apps.firstOrNull { it.label.contains(phrase, true) || phrase.contains(it.label, true) }
            if (match != null) context.packageManager.getLaunchIntentForPackage(match.packageName)?.let(context::startActivity)
            else voiceText = localAssistantReply(phrase)
        }) else voiceText = "ভয়েস সার্চের জন্য Microphone permission প্রয়োজন।"
    }
    val pickWallpaper = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            wallpaperUri = uri.toString()
            val sampled = runCatching { context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it)?.let { bitmap -> Bitmap.createScaledBitmap(bitmap, 1, 1, true).getPixel(0, 0) } } }.getOrNull()
            if (sampled != null) {
                wallpaperAccent = sampled
                prefs.edit().putString("wallpaper_uri", uri.toString()).putInt("wallpaper_accent", sampled).apply()
            }
        }
    }
    val pickIcon = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            prefs.getString("editing_package", null)?.let { target ->
                prefs.edit().putString("icon:$target", uri.toString()).apply()
                customIcons = customIcons + (target to uri.toString())
            }
        }
    }

    LaunchedEffect(ambientEnabled) {
        if (ambientEnabled) {
            while (true) {
                currentHour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
                minutePulse++
                delay(30_000)
            }
        }
    }
    val ambientThemeIndex = when (currentHour) {
        in 6..9 -> 5
        in 10..15 -> 2
        in 16..18 -> 6
        in 19..21 -> 3
        in 22..23, in 0..5 -> 4
        else -> 0
    }
    val activeThemeIndex = if (ambientEnabled) ambientThemeIndex else selectedTheme
    val baseTheme = launcherThemes[activeThemeIndex]
    val theme = if (wallpaperAccent != 0) baseTheme.copy(accent = blendColors(baseTheme.accent, Color(wallpaperAccent), .28f)) else baseTheme
    val themeBg = wallpaperUri?.let { uri -> remember(uri) { runCatching { context.contentResolver.openInputStream(android.net.Uri.parse(uri))?.use { BitmapFactory.decodeStream(it) } }.getOrNull() } }
    val wallpaperBrush = themeBg?.let { bitmap ->
        val sample = Bitmap.createScaledBitmap(bitmap, 1, 1, true).getPixel(0, 0)
        Brush.linearGradient(listOf(Color(sample).copy(alpha = .90f), theme.colors.last()))
    }
    val isGlass = theme.layout == "glass"
    val cardColor = when (theme.layout) { "glass" -> Color(0xFFDAF4FF).copy(alpha = .16f); "luxury" -> Color(0xFFB99A60).copy(alpha = .10f); "cyber" -> Color(0xFF36DFFF).copy(alpha = .09f); "arctic" -> Color.White.copy(alpha = .70f); "midnight" -> Color(0xFFB6E2E0).copy(alpha = .10f); "emerald" -> Color(0xFF65D6A7).copy(alpha = .10f); "rose" -> Color(0xFFE6A5A9).copy(alpha = .10f); else -> Color(0xFF9D72FF).copy(alpha = .12f) }
    val tileColor = when (theme.layout) { "glass" -> Color(0xFFBDEBFF).copy(alpha = .13f); "luxury" -> Color(0xFFD6B875).copy(alpha = .09f); "cyber" -> Color(0xFF4DEBFF).copy(alpha = .10f); "arctic" -> Color.White.copy(alpha = .76f); "midnight" -> Color(0xFF79D7C8).copy(alpha = .10f); "emerald" -> Color(0xFF65D6A7).copy(alpha = .10f); "rose" -> Color(0xFFE6A5A9).copy(alpha = .10f); else -> Color(0xFFB58BFF).copy(alpha = .12f) }
    val suggestedText = when (theme.layout) { "luxury" -> Color(0xFFF2E5C9); "glass" -> Color(0xFFF0FAFF); "arctic" -> Color(0xFF172B38); else -> Color(0xFFF7F5FF) }
    val themeText = if (theme.colors.first().luminance() > .48f) Color(0xFF10131A) else suggestedText
    val background = if (theme.layout == "arctic") Brush.linearGradient(theme.colors) else wallpaperBrush ?: Brush.linearGradient(theme.colors)
    val motion = rememberInfiniteTransition(label = "battery-aware-motion")
    val micPulse by motion.animateFloat(initialValue = 1f, targetValue = if (lowPower) 1f else 1.07f, animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "mic-pulse")

    SideEffect {
        activity?.window?.let { window ->
            window.statusBarColor = theme.colors.first().toArgbCompat()
            window.navigationBarColor = theme.colors.last().toArgbCompat()
            @Suppress("DEPRECATION")
            view.systemUiVisibility = if (theme.lightStatusIcons) android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR else 0
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = theme.accent, secondary = theme.muted, background = theme.colors.first(), surface = cardColor, onSurface = themeText, onBackground = themeText)) {
        Box(Modifier.fillMaxSize().background(background).pointerInput(focusMode, drawer) {
            var dx = 0f
            var dy = 0f
            detectDragGestures(onDragEnd = {
                if (kotlin.math.abs(dx) > 70f && kotlin.math.abs(dx) > kotlin.math.abs(dy)) drawer = dx < 0f
                else if (dy < -90f) voiceDialog = true
                else if (dy > 90f) showSettings = true
                dx = 0f; dy = 0f
            }) { change, drag -> change.consume(); dx += drag.x; dy += drag.y }
        }) {
            if (theme.layout == "galaxy") {
                Box(Modifier.align(Alignment.TopEnd).size(240.dp).background(Brush.radialGradient(listOf(theme.accent.copy(alpha = .23f), Color.Transparent)), CircleShape))
                Box(Modifier.align(Alignment.BottomStart).size(210.dp).background(Brush.radialGradient(listOf(Color(0xFF4B3BFF).copy(alpha = .20f), Color.Transparent)), CircleShape))
            }
            Column(Modifier.fillMaxSize().padding(horizontal = if (theme.layout == "luxury") 24.dp else 18.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text(if (theme.layout == "luxury") "SMART LAUNCHER" else "SMART", color = theme.accent, fontWeight = FontWeight.Bold, letterSpacing = if (theme.layout == "luxury") 1.sp else 4.sp, fontFamily = theme.font)
                        Text(theme.subtitle, color = theme.muted, fontSize = 8.sp, letterSpacing = 1.3.sp, fontFamily = theme.font)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Palette, "Themes", tint = theme.accent) }
                        IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, "Settings", tint = theme.muted) }
                    }
                }

                Spacer(Modifier.height(if (theme.layout == "luxury") 22.dp else 12.dp))
                if (theme.layout == "luxury") {
                    Text(SimpleDateFormat("EEEE • dd MMMM", Locale.getDefault()).format(Date()).uppercase(), color = theme.muted, fontSize = 10.sp, letterSpacing = 2.sp, fontFamily = theme.font)
                    Text(SimpleDateFormat("hh:mm", Locale.getDefault()).format(Date()), color = theme.accent, fontSize = 64.sp, fontWeight = FontWeight.Light, fontFamily = theme.font)
                    Text("A MORE REFINED HOME", color = theme.muted, fontSize = 9.sp, letterSpacing = 3.sp)
                } else {
                    Text(SimpleDateFormat("EEEE, dd MMMM", Locale.getDefault()).format(Date()), color = theme.muted, fontFamily = theme.font)
                    Text(SimpleDateFormat("hh:mm", Locale.getDefault()).format(Date()), color = themeText, fontSize = 54.sp, fontWeight = FontWeight.Light, fontFamily = theme.font)
                    Text(when (theme.layout) { "cyber" -> "SYSTEM ONLINE • AI INTERFACE"; "glass" -> "A CLEARER WAY TO CONNECT"; else -> "EXPLORE YOUR UNIVERSE" }, color = theme.accent, fontSize = 9.sp, letterSpacing = 2.sp, fontFamily = theme.font)
                }

                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier.size((if (theme.layout == "cyber") 112.dp else 88.dp) * micPulse)
                        .background(Brush.radialGradient(listOf(theme.accent.copy(alpha = .95f), theme.accent.copy(alpha = .20f), Color.Transparent)), CircleShape)
                        .border(1.dp, theme.accent.copy(alpha = .55f), CircleShape)
                        .clickable {
                            voiceDialog = true; voiceText = "শুনছি…"
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                startListening(context, { voiceText = it }, { listening = it }, { phrase ->
                                    voiceText = phrase
                                    val match = apps.firstOrNull { it.label.contains(phrase, true) || phrase.contains(it.label, true) }
                                    if (match != null) context.packageManager.getLaunchIntentForPackage(match.packageName)?.let(context::startActivity)
                                    else voiceText = localAssistantReply(phrase)
                                })
                            } else permissionRequest.launch(Manifest.permission.RECORD_AUDIO)
                        }, contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.Mic, "Voice Assistant", tint = themeText, modifier = Modifier.size(38.dp)) }
                Text(if (focusMode) "FOCUS MODE • DISTRACTIONS REDUCED" else "TAP TO TALK • PRIVATE VOICE UI", color = theme.muted, fontSize = 9.sp, letterSpacing = 1.3.sp)
                Spacer(Modifier.height(10.dp))

                Surface(color = cardColor, shape = RoundedCornerShape(theme.radius.dp), border = androidx.compose.foundation.BorderStroke(1.dp, theme.accent.copy(alpha = .22f)), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(value = query, onValueChange = { query = it; if (it.isNotBlank()) drawer = true }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Search apps…", color = theme.muted) }, leadingIcon = { Icon(Icons.Default.Search, null, tint = theme.accent) }, singleLine = true, shape = RoundedCornerShape(theme.radius.dp), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeText, unfocusedTextColor = themeText, focusedBorderColor = theme.accent, unfocusedBorderColor = Color.Transparent, cursorColor = theme.accent))
                }
                Spacer(Modifier.height(14.dp))
                Surface(color = cardColor, shape = RoundedCornerShape(theme.radius.dp), border = androidx.compose.foundation.BorderStroke(1.dp, theme.accent.copy(alpha = .16f)), modifier = Modifier.fillMaxWidth().weight(1f)) {
                    Column(Modifier.fillMaxSize().padding(12.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (drawer || query.isNotBlank()) "APPLICATION LIBRARY" else if (theme.layout == "luxury") "FAVOURITES" else "QUICK ACCESS", color = theme.accent, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, fontFamily = theme.font)
                            TextButton(onClick = { drawer = !drawer; query = "" }) { Text(if (drawer) "HOME" else "ALL APPS", color = theme.accent, fontFamily = theme.font) }
                        }
                        val filtered = apps.filter { it.label.contains(query, true) }
                        val visible = if (drawer || query.isNotBlank()) filtered else filtered.take(if (focusMode) 6 else if (theme.layout == "luxury") 6 else 8)
                        LazyVerticalGrid(columns = GridCells.Fixed(if (theme.layout == "luxury") 3 else 4), modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(visible, key = { it.packageName }) { app ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { context.packageManager.getLaunchIntentForPackage(app.packageName)?.let(context::startActivity) }.background(tileColor, RoundedCornerShape(if (theme.layout == "glass") 22.dp else if (theme.layout == "cyber") 10.dp else theme.radius.dp)).border(0.6.dp, theme.accent.copy(alpha = .13f), RoundedCornerShape(if (theme.layout == "glass") 22.dp else if (theme.layout == "cyber") 10.dp else theme.radius.dp)).padding(7.dp)) {
                                    AppIcon(app, customIcons[app.packageName], selectedPack, iconSize, theme)
                                    Spacer(Modifier.height(5.dp))
                                    Text(app.label, color = themeText, fontSize = if (theme.layout == "luxury") 9.sp else 10.sp, maxLines = 1, fontFamily = theme.font, fontWeight = if (theme.layout == "cyber") FontWeight.Medium else FontWeight.Normal)
                                    if (drawer) Text("EDIT ICON", color = theme.accent, fontSize = 8.sp, modifier = Modifier.clickable { prefs.edit().putString("editing_package", app.packageName).apply(); pickIcon.launch(arrayOf("image/*")) })
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { drawer = false; query = "" }) { Text("HOME", color = if (!drawer) theme.accent else theme.muted, fontSize = 10.sp) }
                    TextButton(onClick = { drawer = true; query = "" }) { Text("ALL APPS  ⠿", color = if (drawer) theme.accent else theme.muted, fontSize = 10.sp) }
                    TextButton(onClick = { voiceDialog = true }) { Text("VOICE", color = theme.muted, fontSize = 10.sp) }
                }
            }

            if (voiceDialog) {
                androidx.compose.ui.window.Dialog(onDismissRequest = { voiceDialog = false }) {
                    Surface(modifier = Modifier.fillMaxWidth().widthIn(max = 310.dp), color = theme.colors.first(), shape = RoundedCornerShape(26.dp), border = androidx.compose.foundation.BorderStroke(1.dp, theme.accent.copy(alpha = .45f)), tonalElevation = 8.dp) {
                        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Mic, null, tint = theme.accent, modifier = Modifier.size(30.dp))
                            Text("VOICE ASSISTANT", color = theme.accent, fontFamily = theme.font, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(if (listening) "এখন বলুন…" else voiceText, color = themeText, fontFamily = theme.font, fontSize = 13.sp, maxLines = 2)
                            TextButton(onClick = { voiceDialog = false }) { Text("বন্ধ করুন", color = theme.accent) }
                        }
                    }
                }
            }

            if (showSettings) {
                androidx.compose.ui.window.Dialog(onDismissRequest = { showSettings = false }) {
                    Surface(modifier = Modifier.fillMaxWidth().fillMaxHeight(.88f), color = theme.colors.first(), shape = RoundedCornerShape(26.dp), border = androidx.compose.foundation.BorderStroke(1.dp, theme.accent.copy(alpha = .35f))) {
                        Column(Modifier.fillMaxSize().padding(18.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("LAUNCHER STUDIO", color = theme.accent, fontFamily = theme.font, fontWeight = FontWeight.Bold)
                                TextButton(onClick = { showSettings = false }) { Text("DONE", color = theme.accent) }
                            }
                            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AutoAwesome, null, tint = theme.accent)
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text("Adaptive Style Engine", color = themeText, fontWeight = FontWeight.Bold)
                                        Text("সময় ও পছন্দ অনুযায়ী থিম সাজেস্ট করে", color = theme.muted, fontSize = 10.sp)
                                    }
                                }
                                Text("SMART AMBIENT THEME", color = theme.accent, fontWeight = FontWeight.Bold)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("সময় অনুযায়ী থিম বদলাবে", color = themeText, fontSize = 12.sp)
                                        Text("সকাল • দিন • সন্ধ্যা • রাত", color = theme.muted, fontSize = 10.sp)
                                    }
                                    Switch(checked = ambientEnabled, onCheckedChange = { ambientEnabled = it; prefs.edit().putBoolean("ambient", it).apply() })
                                }
                                Text("WALLPAPER COLOR INTELLIGENCE", color = theme.accent, fontWeight = FontWeight.Bold)
                                Text("ওয়ালপেপারের রং থিমের সঙ্গে মিশিয়ে অ্যাকসেন্ট তৈরি", color = theme.muted, fontSize = 10.sp)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { pickWallpaper.launch(arrayOf("image/*")) }) { Text("CHOOSE WALLPAPER", color = theme.accent) }
                                    TextButton(onClick = { wallpaperUri = null; wallpaperAccent = 0; prefs.edit().remove("wallpaper_uri").remove("wallpaper_accent").apply() }) { Text("RESET", color = theme.muted) }
                                }
                                Text("FOCUS MODE", color = theme.accent, fontWeight = FontWeight.Bold)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("কম অ্যাপ, কম বিভ্রান্তি", color = theme.muted, modifier = Modifier.weight(1f), fontSize = 11.sp)
                                    Switch(checked = focusMode, onCheckedChange = { focusMode = it; prefs.edit().putBoolean("focus", it).apply() })
                                }
                                Text("ADAPTIVE CONTRAST • BATTERY-AWARE MOTION", color = theme.accent, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                Text("কনট্রাস্ট: স্বয়ংক্রিয় • ব্যাটারি: ${batteryPercent}% • ${if (lowPower) "লো-পাওয়ার অ্যানিমেশন" else "স্মুথ অ্যানিমেশন"}", color = theme.muted, fontSize = 10.sp)
                                Text("GESTURES: ← App Drawer • ↑ Voice • ↓ Settings", color = theme.muted, fontSize = 9.sp)
                                Divider(color = theme.accent.copy(alpha = .24f))
                                Text("PROFESSIONAL DESIGN LANGUAGES", color = theme.muted, fontSize = 9.sp, letterSpacing = 1.sp)
                                launcherThemes.forEachIndexed { index, item ->
                                    Surface(color = if (selectedTheme == index) item.accent.copy(alpha = .16f) else item.colors.last().copy(alpha = .34f), shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(if (selectedTheme == index) 1.dp else .5.dp, item.accent.copy(alpha = .5f)), modifier = Modifier.fillMaxWidth().clickable {
                                        selectedTheme = index
                                        ambientEnabled = false
                                        prefs.edit().putInt("theme", index).putBoolean("ambient", false).apply()
                                    }) {
                                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(34.dp).background(Brush.linearGradient(item.colors), RoundedCornerShape(10.dp)).border(1.dp, item.accent.copy(alpha = .65f), RoundedCornerShape(10.dp)))
                                            Spacer(Modifier.width(10.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(item.name, color = if (item.layout == "arctic") Color(0xFF172B38) else themeText, fontWeight = FontWeight.SemiBold, fontFamily = item.font)
                                                Text(item.subtitle, color = item.muted, fontSize = 8.sp)
                                            }
                                            if (selectedTheme == index && !ambientEnabled) Icon(Icons.Default.AutoAwesome, null, tint = item.accent)
                                        }
                                    }
                                }
                                Divider(color = theme.accent.copy(alpha = .24f))
                                Text("APP ICON SIZE: ${iconSize}dp", color = themeText)
                                Slider(value = iconSize.toFloat(), onValueChange = { iconSize = it.toInt() }, valueRange = 42f..76f, onValueChangeFinished = { prefs.edit().putInt("icon_size", iconSize).apply() })
                                Text("ICON PACKS • LIVE MAPPING", color = theme.accent, fontWeight = FontWeight.Bold)
                                Text(packStatus, color = theme.muted, fontSize = 11.sp)
                                installedIconPacks.forEach { pack ->
                                    Row(Modifier.fillMaxWidth().clickable { selectedPack = pack; prefs.edit().putString("icon_pack", pack).apply(); packStatus = "সক্রিয়: $pack — সমর্থিত appfilter আইকন প্রয়োগ হবে" }, verticalAlignment = Alignment.CenterVertically) {
                                        Text(pack.substringAfterLast('.'), color = themeText, modifier = Modifier.weight(1f), fontSize = 10.sp)
                                        RadioButton(selected = selectedPack == pack, onClick = { selectedPack = pack; prefs.edit().putString("icon_pack", pack).apply(); packStatus = "নির্বাচিত: $pack" })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppIcon(app: AppEntry, customUri: String?, packName: String, size: Int, theme: LauncherTheme) {
    val context = LocalContext.current
    val shape = when (theme.layout) {
        "cyber" -> RoundedCornerShape(9.dp)
        "luxury" -> RoundedCornerShape(13.dp)
        "glass" -> CircleShape
        else -> RoundedCornerShape(18.dp)
    }
    val bitmap = remember(customUri) { if (customUri != null) runCatching { context.contentResolver.openInputStream(android.net.Uri.parse(customUri))?.use { BitmapFactory.decodeStream(it) } }.getOrNull() else null }
    val drawable = remember(app.packageName, app.activityName, packName) {
        if (packName.isNotBlank()) loadIconPackDrawable(context, packName, app)
            ?: runCatching { context.packageManager.getApplicationIcon(app.packageName) }.getOrNull()
        else runCatching { context.packageManager.getApplicationIcon(app.packageName) }.getOrNull()
    }
    Box(Modifier.size(size.dp).clip(shape).background(theme.accent.copy(alpha = if (theme.layout == "glass") .12f else .07f)).border(0.7.dp, theme.accent.copy(alpha = .20f), shape), contentAlignment = Alignment.Center) {
        when {
            bitmap != null -> Image(bitmap.asImageBitmap(), contentDescription = app.label, modifier = Modifier.fillMaxSize().padding(3.dp).clip(shape))
            drawable != null -> Image(drawable.toBitmap().asImageBitmap(), contentDescription = app.label, modifier = Modifier.fillMaxSize().padding(if (theme.layout == "luxury") 5.dp else 2.dp).clip(shape))
            else -> Text(app.label.take(1), color = theme.accent, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = theme.font)
        }
    }
}

private fun loadIconPackDrawable(context: android.content.Context, packName: String, app: AppEntry): Drawable? {
    return runCatching {
        val pm = context.packageManager
        val packResources = pm.getResourcesForApplication(packName)
        val packContext = context.createPackageContext(packName, android.content.Context.CONTEXT_IGNORE_SECURITY)
        val candidates = listOf("assets/appfilter.xml", "res/xml/appfilter.xml", "appfilter.xml")
        var stream: java.io.InputStream? = null
        for (candidate in candidates) {
            stream = runCatching { packContext.assets.open(candidate) }.getOrNull()
            if (stream != null) break
        }
        if (stream == null) {
            val xmlId = packResources.getIdentifier("appfilter", "xml", packName)
            if (xmlId != 0) stream = packResources.getXml(xmlId).let { parser ->
                val output = java.io.ByteArrayOutputStream()
                val serializer = android.util.Xml.newSerializer()
                serializer.setOutput(output, "UTF-8")
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    when (event) {
                        XmlPullParser.START_DOCUMENT -> serializer.startDocument("UTF-8", true)
                        XmlPullParser.START_TAG -> {
                            serializer.startTag(parser.namespace, parser.name)
                            for (i in 0 until parser.attributeCount) serializer.attribute(parser.getAttributeNamespace(i), parser.getAttributeName(i), parser.getAttributeValue(i))
                        }
                        XmlPullParser.END_TAG -> serializer.endTag(parser.namespace, parser.name)
                        XmlPullParser.TEXT -> serializer.text(parser.text)
                    }
                    event = parser.next()
                }
                serializer.endDocument()
                output.toByteArray().inputStream()
            }
        }
        val input = stream ?: return@runCatching null
        var drawableName: String? = null
        input.use { source ->
            val parser = Xml.newPullParser()
            parser.setInput(source, "UTF-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT && drawableName == null) {
                if (event == XmlPullParser.START_TAG && parser.name == "item") {
                    val component = parser.getAttributeValue(null, "component").orEmpty()
                    val expected = ComponentName(app.packageName, app.activityName).flattenToString()
                    val legacyExpected = "ComponentInfo{$expected}"
                    if (component == expected || component == legacyExpected || component.contains(app.packageName + "/" + app.activityName)) {
                        drawableName = parser.getAttributeValue(null, "drawable")
                    }
                }
                event = parser.next()
            }
        }
        val name = drawableName ?: return@runCatching null
        val id = packResources.getIdentifier(name, "drawable", packName).takeIf { it != 0 }
            ?: packResources.getIdentifier(name, "mipmap", packName)
        if (id == 0) null else packResources.getDrawable(id, null)
    }.getOrNull()
}

private fun startListening(context: android.content.Context, onText: (String) -> Unit, onListening: (Boolean) -> Unit, onFinal: (String) -> Unit) {
    if (!SpeechRecognizer.isRecognitionAvailable(context)) { onText("এই ডিভাইসে Speech Recognition service নেই।"); return }
    val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
    recognizer.setRecognitionListener(object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) { onListening(true); onText("এখন বলুন…") }
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() { onListening(false); onText("আপনার কথা বুঝতে চেষ্টা করছি…") }
        override fun onError(error: Int) { onListening(false); onText("ভয়েস পাওয়া যায়নি। আবার চেষ্টা করুন।"); recognizer.destroy() }
        override fun onResults(results: Bundle?) {
            onListening(false)
            val phrase = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            if (phrase.isNotBlank()) onFinal(phrase) else onText("কথাটি বুঝতে পারিনি।")
            Handler(Looper.getMainLooper()).postDelayed({ recognizer.destroy() }, 700)
        }
        override fun onPartialResults(partialResults: Bundle?) { partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let(onText) }
        override fun onEvent(eventType: Int, params: Bundle?) {}
    })
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
    }
    recognizer.startListening(intent)
}

private fun localAssistantReply(command: String): String {
    val q = command.lowercase(Locale.ROOT)
    return when {
        listOf("সময়", "time", "কটা বাজে").any { q.contains(it) } -> "এখন সময় ${SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())}"
        listOf("তারিখ", "date", "আজ কত").any { q.contains(it) } -> "আজ ${SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date())}"
        listOf("সেটিং", "settings").any { q.contains(it) } -> "Launcher Settings খুলতে উপরের সেটিংস আইকনে চাপ দিন।"
        else -> "আমি আপনার কথা শুনেছি: $command। এখন আমি অ্যাপ খোলা, সময় ও তারিখ জানার মতো স্থানীয় কমান্ড বুঝতে পারি।"
    }
}

private fun blendColors(base: Color, overlay: Color, amount: Float): Color {
    val a = amount.coerceIn(0f, 1f)
    return Color(red = base.red * (1f - a) + overlay.red * a, green = base.green * (1f - a) + overlay.green * a, blue = base.blue * (1f - a) + overlay.blue * a, alpha = 1f)
}

private fun Color.toArgbCompat(): Int = android.graphics.Color.argb((alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt())
