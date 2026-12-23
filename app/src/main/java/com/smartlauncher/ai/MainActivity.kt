package com.smartlauncher.ai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Bundle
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class AppEntry(val label: String, val packageName: String)
private data class LauncherTheme(val name: String, val colors: List<Color>)

private val launcherThemes = listOf(
    LauncherTheme("Cyber Blue", listOf(Color(0xFF061326), Color(0xFF101C3A), Color(0xFF251447))),
    LauncherTheme("Emerald", listOf(Color(0xFF061D1A), Color(0xFF0C3B35), Color(0xFF102A40))),
    LauncherTheme("Royal Violet", listOf(Color(0xFF170D2C), Color(0xFF30205A), Color(0xFF171B3D))),
    LauncherTheme("Crimson", listOf(Color(0xFF210D18), Color(0xFF4A172C), Color(0xFF17152F))),
    LauncherTheme("Midnight", listOf(Color(0xFF05070D), Color(0xFF151923), Color(0xFF252B38))),
    LauncherTheme("Arctic", listOf(Color(0xFF102334), Color(0xFF16445A), Color(0xFF1B3152)))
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
    val prefs = remember { context.getSharedPreferences("launcher_v2", 0) }
    var apps by remember { mutableStateOf(emptyList<AppEntry>()) }
    var query by remember { mutableStateOf("") }
    var drawer by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var selectedTheme by remember { mutableIntStateOf(prefs.getInt("theme", 0).coerceIn(0, launcherThemes.lastIndex)) }
    var iconSize by remember { mutableIntStateOf(prefs.getInt("icon_size", 54).coerceIn(42, 76)) }
    var voiceDialog by remember { mutableStateOf(false) }
    var voiceText by remember { mutableStateOf("শুনছি…") }
    var listening by remember { mutableStateOf(false) }
    var customIcons by remember { mutableStateOf(prefs.all.filterKeys { it.startsWith("icon:") }.mapKeys { it.key.removePrefix("icon:") }.mapValues { it.value as String }) }
    var installedIconPacks by remember { mutableStateOf(emptyList<String>()) }
    var selectedPack by remember { mutableStateOf(prefs.getString("icon_pack", "") ?: "") }
    var packStatus by remember { mutableStateOf("কোনো Icon Pack নির্বাচন করা হয়নি") }

    LaunchedEffect(Unit) {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        apps = pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
            .mapNotNull { item ->
                val label = item.loadLabel(pm)?.toString() ?: return@mapNotNull null
                AppEntry(label, item.activityInfo.packageName)
            }.distinctBy { it.packageName }.sortedBy { it.label.lowercase(Locale.getDefault()) }
        val packs = listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME")
            .flatMap { action -> pm.queryIntentActivities(Intent(action), PackageManager.MATCH_ALL).map { it.activityInfo.packageName } }
            .distinct()
        installedIconPacks = packs
        packStatus = if (packs.isEmpty()) "কোনো compatible ADW/Nova icon pack পাওয়া যায়নি" else "${packs.size}টি compatible icon pack পাওয়া গেছে"
    }

    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startListening(context, { voiceText = it }, { listening = it }, { phrase ->
            voiceText = phrase
            val match = apps.firstOrNull { it.label.contains(phrase, true) || phrase.contains(it.label, true) }
            if (match != null) context.packageManager.getLaunchIntentForPackage(match.packageName)?.let(context::startActivity)
            else voiceText = localAssistantReply(phrase)
        })
        else voiceText = "ভয়েস সার্চের জন্য Microphone permission প্রয়োজন।"
    }

    val pickIcon = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val target = prefs.getString("editing_package", null)
            if (target != null) {
                prefs.edit().putString("icon:$target", uri.toString()).apply()
                customIcons = customIcons + (target to uri.toString())
            }
        }
    }

    val colors = launcherThemes[selectedTheme].colors
    val background = Brush.verticalGradient(colors)
    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF72D7FF), secondary = Color(0xFFB69CFF))) {
        Box(Modifier.fillMaxSize().background(background)) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("SMART", color = Color(0xFF9DE7FF), fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("2.0 AI", color = Color(0xFFB9C9E8), letterSpacing = 2.sp)
                        IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, "Settings", tint = Color.White) }
                    }
                }
                Spacer(Modifier.height(22.dp))
                Text(SimpleDateFormat("EEEE, dd MMMM", Locale.getDefault()).format(Date()), color = Color(0xFFB8C9E8))
                Text(SimpleDateFormat("hh:mm", Locale.getDefault()).format(Date()), color = Color.White, fontSize = 58.sp, fontWeight = FontWeight.Light)
                Text("YOUR PERSONAL AI LAUNCHER", color = Color(0xFF80DFFF), fontSize = 10.sp, letterSpacing = 3.sp)
                Spacer(Modifier.height(18.dp))
                Box(
                    Modifier.size(112.dp).background(Brush.radialGradient(listOf(Color(0xFF65D9FF), Color(0xFF6953B8), Color.Transparent)), CircleShape)
                        .clickable {
                            voiceDialog = true
                            voiceText = "শুনছি…"
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                startListening(context, { voiceText = it }, { listening = it }, { phrase ->
                                    voiceText = phrase
                                    val match = apps.firstOrNull { it.label.contains(phrase, true) || phrase.contains(it.label, true) }
                                    if (match != null) context.packageManager.getLaunchIntentForPackage(match.packageName)?.let(context::startActivity)
                                    else voiceText = localAssistantReply(phrase)
                                })
                            } else permissionRequest.launch(Manifest.permission.RECORD_AUDIO)
                        },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.Mic, "Voice Assistant", tint = Color.White, modifier = Modifier.size(38.dp)) }
                Text("TAP TO TALK • PRIVATE VOICE UI", color = Color(0xFFB9C9E8), fontSize = 9.sp, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search apps…") }, leadingIcon = { Icon(Icons.Default.Search, null) },
                    singleLine = true, shape = RoundedCornerShape(26.dp)
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (drawer) "ALL APPLICATIONS" else "QUICK ACCESS", color = Color.White, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                    TextButton(onClick = { drawer = !drawer }) { Text(if (drawer) "Home" else "All apps") }
                }
                val filtered = apps.filter { it.label.contains(query, true) }
                val visible = if (drawer || query.isNotBlank()) filtered else filtered.take(8)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4), modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(visible, key = { it.packageName }) { app ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable {
                            context.packageManager.getLaunchIntentForPackage(app.packageName)?.let(context::startActivity)
                        }.padding(3.dp)) {
                            AppIcon(app, customIcons[app.packageName], iconSize)
                            Spacer(Modifier.height(5.dp))
                            Text(app.label, color = Color.White, fontSize = 10.sp, maxLines = 1)
                            if (drawer) Text("Edit icon", color = Color(0xFF8FDFFF), fontSize = 8.sp, modifier = Modifier.clickable {
                                prefs.edit().putString("editing_package", app.packageName).apply()
                                pickIcon.launch(arrayOf("image/*"))
                            })
                        }
                    }
                }
                Text("SMART • SIMPLE • YOURS", color = Color(0xFF8195B9), fontSize = 9.sp, letterSpacing = 2.sp)
            }

            if (voiceDialog) {
                AlertDialog(
                    onDismissRequest = { voiceDialog = false },
                    containerColor = Color(0xFF111B35),
                    title = { Text("ALO-STYLE VOICE ASSISTANT", color = Color.White) },
                    text = { Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Mic, null, tint = Color(0xFF79DFFF), modifier = Modifier.size(42.dp))
                        Text(if (listening) "এখন বলুন…" else voiceText, color = Color(0xFFD5E5FF))
                        Text(voiceText, color = Color(0xFF91A8CE), fontSize = 12.sp)
                    } },
                    confirmButton = { TextButton(onClick = { voiceDialog = false }) { Text("বন্ধ করুন") } }
                )
            }

            if (showSettings) {
                AlertDialog(
                    onDismissRequest = { showSettings = false },
                    containerColor = Color(0xFF111B35),
                    title = { Text("Launcher Studio", color = Color.White) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Premium Themes", color = Color(0xFF8FE1FF), fontWeight = FontWeight.Bold)
                            launcherThemes.forEachIndexed { index, theme ->
                                Row(Modifier.fillMaxWidth().clickable {
                                    selectedTheme = index; prefs.edit().putInt("theme", index).apply()
                                }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(28.dp).background(Brush.horizontalGradient(theme.colors), CircleShape))
                                    Spacer(Modifier.width(10.dp))
                                    Text(theme.name, color = Color.White, modifier = Modifier.weight(1f))
                                    RadioButton(selected = selectedTheme == index, onClick = {
                                        selectedTheme = index; prefs.edit().putInt("theme", index).apply()
                                    })
                                }
                            }
                            Divider(color = Color.White.copy(alpha = .15f))
                            Text("App icon size: ${iconSize}dp", color = Color.White)
                            Slider(value = iconSize.toFloat(), onValueChange = { iconSize = it.toInt() }, valueRange = 42f..76f,
                                onValueChangeFinished = { prefs.edit().putInt("icon_size", iconSize).apply() })
                            Text("Icon Packs", color = Color(0xFF8FE1FF), fontWeight = FontWeight.Bold)
                            Text(packStatus, color = Color.LightGray, fontSize = 12.sp)
                            installedIconPacks.forEach { pack ->
                                Row(Modifier.fillMaxWidth().clickable {
                                    selectedPack = pack; prefs.edit().putString("icon_pack", pack).apply()
                                    packStatus = "নির্বাচিত: $pack (এই বিল্ডে pack app শনাক্ত করা হয়েছে; পূর্ণ appfilter mapping পরবর্তী ধাপ)"
                                }, verticalAlignment = Alignment.CenterVertically) {
                                    Text(pack, color = Color.White, modifier = Modifier.weight(1f), fontSize = 11.sp)
                                    RadioButton(selected = selectedPack == pack, onClick = {
                                        selectedPack = pack; prefs.edit().putString("icon_pack", pack).apply()
                                        packStatus = "নির্বাচিত: $pack (পরবর্তী ধাপে appfilter mapping)"
                                    })
                                }
                            }
                        }
                    },
                    confirmButton = { TextButton(onClick = { showSettings = false }) { Text("Done") } }
                )
            }
        }
    }
}

@Composable
private fun AppIcon(app: AppEntry, customUri: String?, size: Int) {
    val context = LocalContext.current
    val bitmap = remember(customUri) {
        if (customUri != null) runCatching {
            context.contentResolver.openInputStream(android.net.Uri.parse(customUri))?.use { BitmapFactory.decodeStream(it) }
        }.getOrNull() else null
    }
    if (bitmap != null) {
        Image(bitmap.asImageBitmap(), contentDescription = app.label, modifier = Modifier.size(size.dp).background(Color.White.copy(alpha = .10f), RoundedCornerShape(16.dp)))
    } else {
        val drawable = remember(app.packageName) { runCatching { context.packageManager.getApplicationIcon(app.packageName) }.getOrNull() }
        if (drawable != null) Image(drawable.toBitmap().asImageBitmap(), contentDescription = app.label, modifier = Modifier.size(size.dp))
        else Box(Modifier.size(size.dp).background(Color.White.copy(alpha = .10f), RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
            Text(app.label.take(1), color = Color(0xFF9DE7FF), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun startListening(
    context: android.content.Context,
    onText: (String) -> Unit,
    onListening: (Boolean) -> Unit,
    onFinal: (String) -> Unit
) {
    if (!SpeechRecognizer.isRecognitionAvailable(context)) {
        onText("এই ডিভাইসে Speech Recognition service নেই।")
        return
    }
    val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
    recognizer.setRecognitionListener(object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) { onListening(true); onText("এখন বলুন…") }
        override fun onBeginningOfSpeech() { }
        override fun onRmsChanged(rmsdB: Float) { }
        override fun onBufferReceived(buffer: ByteArray?) { }
        override fun onEndOfSpeech() { onListening(false); onText("আপনার কথা বুঝতে চেষ্টা করছি…") }
        override fun onError(error: Int) { onListening(false); onText("ভয়েস পাওয়া যায়নি। আবার চেষ্টা করুন।"); recognizer.destroy() }
        override fun onResults(results: Bundle?) {
            onListening(false)
            val phrase = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            if (phrase.isNotBlank()) onFinal(phrase) else onText("কথাটি বুঝতে পারিনি।")
            Handler(Looper.getMainLooper()).postDelayed({ recognizer.destroy() }, 700)
        }
        override fun onPartialResults(partialResults: Bundle?) {
            partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let(onText)
        }
        override fun onEvent(eventType: Int, params: Bundle?) { }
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
        listOf("সময়", "time", "কটা বাজে").any { q.contains(it) } ->
            "এখন সময় ${SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())}"
        listOf("তারিখ", "date", "আজ কত").any { q.contains(it) } ->
            "আজ ${SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date())}"
        listOf("সেটিং", "settings").any { q.contains(it) } -> "Launcher Settings খুলতে উপরের সেটিংস আইকনে চাপ দিন।"
        else -> "আমি আপনার কথা শুনেছি: $command। এখন আমি অ্যাপ খোলা, সময় ও তারিখ জানার মতো স্থানীয় কমান্ড বুঝতে পারি।"
    }
}