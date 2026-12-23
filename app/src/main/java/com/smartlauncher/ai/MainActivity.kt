package com.smartlauncher.ai

import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class AppEntry(val label: String, val packageName: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { LauncherHome() }
    }
}

@Composable
private fun LauncherHome() {
    val context = LocalContext.current
    var apps by remember { mutableStateOf(emptyList<AppEntry>()) }
    var query by remember { mutableStateOf("") }
    var drawer by remember { mutableStateOf(false) }
    var voiceStatus by remember { mutableStateOf("আমি কীভাবে সাহায্য করতে পারি?") }

    LaunchedEffect(Unit) {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        apps = context.packageManager.queryIntentActivities(launcherIntent, 0)
            .mapNotNull { item ->
                val label = item.loadLabel(context.packageManager)?.toString() ?: return@mapNotNull null
                AppEntry(label, item.activityInfo.packageName)
            }.distinctBy { it.packageName }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
    }

    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val phrase = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!phrase.isNullOrBlank()) {
            voiceStatus = "তুমি বলেছ: $phrase"
            apps.firstOrNull { it.label.contains(phrase, ignoreCase = true) }?.let { app ->
                context.packageManager.getLaunchIntentForPackage(app.packageName)?.let(context::startActivity)
            }
        }
    }

    val background = Brush.verticalGradient(listOf(Color(0xFF061326), Color(0xFF101C3A), Color(0xFF251447)))
    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF72D7FF), secondary = Color(0xFFB69CFF))) {
        Column(
            modifier = Modifier.fillMaxSize().background(background).padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("SMART", color = Color(0xFF9DE7FF), fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
                Text("AI EDITION", color = Color(0xFFB9C9E8), letterSpacing = 2.sp)
            }
            Spacer(Modifier.height(34.dp))
            Text(SimpleDateFormat("EEEE, dd MMMM", Locale.getDefault()).format(Date()), color = Color(0xFFB8C9E8))
            Text(SimpleDateFormat("hh:mm", Locale.getDefault()).format(Date()), color = Color.White, fontSize =  sixtySp(), fontWeight = FontWeight.Light)
            Text("FUTURISTIC AI LAUNCHER", color = Color(0xFF80DFFF), fontSize = 10.sp, letterSpacing = 3.sp)
            Spacer(Modifier.height(24.dp))
            val launchVoice = {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "বলুন, কোন অ্যাপ খুলব?")
                }
                runCatching { voice.launch(intent) }.onFailure { voiceStatus = "এই ডিভাইসে Voice Recognition পাওয়া যায়নি।" }
            }
            Box(
                Modifier.size(132.dp).background(
                    Brush.radialGradient(listOf(Color(0xFF65D9FF), Color(0xFF6953B8), Color.Transparent)),
                    CircleShape
                ).clickable { launchVoice() },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Mic, contentDescription = "Voice search", tint = Color.White, modifier = Modifier.size(42.dp)) }
            Spacer(Modifier.height(8.dp))
            Text("TAP TO SPEAK", color = Color(0xFFB9C9E8), fontSize = 10.sp, letterSpacing = 2.sp)
            Text(voiceStatus, color = Color.White, fontSize = 12.sp)
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search apps…") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true, shape = RoundedCornerShape(28.dp)
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (drawer) "ALL APPLICATIONS" else "QUICK ACCESS", color = Color.White, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                TextButton(onClick = { drawer = !drawer }) { Text(if (drawer) "Home" else "All apps") }
            }
            val filtered = apps.filter { it.label.contains(query, ignoreCase = true) }
            val visible = if (drawer || query.isNotBlank()) filtered else filtered.take(8)
            LazyVerticalGrid(
                columns = GridCells.Fixed(4), modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(visible, key = { it.packageName }) { app ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable {
                            context.packageManager.getLaunchIntentForPackage(app.packageName)?.let(context::startActivity)
                        }.padding(4.dp)
                    ) {
                        Box(Modifier.size(48.dp).background(Color.White.copy(alpha = .10f), RoundedCornerShape(15.dp)), contentAlignment = Alignment.Center) {
                            Text(app.label.take(1).uppercase(), color = Color(0xFF9DE7FF), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(app.label, color = Color.White, fontSize = 10.sp, maxLines = 1)
                    }
                }
            }
            Text("SMART • SIMPLE • YOURS", color = Color(0xFF8195B9), fontSize = 9.sp, letterSpacing = 2.sp)
        }
    }
}

private fun sixtySp() = 60.sp
