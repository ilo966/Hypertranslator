package com.ilo966.hypertranslator

import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONObject
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class Language(val name: String, val code: String)
private val languages = listOf(
    Language("English", "en"), Language("Russian", "ru"), Language("Kazakh", "kk"),
    Language("Arabic", "ar"), Language("Spanish", "es"), Language("French", "fr"),
    Language("German", "de"), Language("Italian", "it"), Language("Turkish", "tr"),
    Language("Chinese (Simplified)", "zh-CN"), Language("Japanese", "ja"),
    Language("Korean", "ko"), Language("Portuguese", "pt"), Language("Ukrainian", "uk"),
    Language("Hindi", "hi"), Language("Uzbek", "uz"), Language("Polish", "pl"),
    Language("Dutch", "nl"), Language("Indonesian", "id"), Language("Bengali", "bn")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { HypertranslatorApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HypertranslatorApp() {
    var source by remember { mutableStateOf(languages[0]) }
    var target by remember { mutableStateOf(languages[1]) }
    var input by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var darkMode by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    val history = remember { mutableStateListOf<Pair<String, String>>() }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    val bg = if (darkMode) Color(0xFF101318) else Color(0xFFF7F8FC)
    val surface = if (darkMode) Color(0xFF1B2028) else Color.White
    val textColor = if (darkMode) Color(0xFFF1F3F8) else Color(0xFF202632)
    val muted = if (darkMode) Color(0xFFAAB3C2) else Color(0xFF6B7280)
    val accent = Color(0xFF4263EB)

    MaterialTheme(colorScheme = if (darkMode) darkColorScheme(primary = Color(0xFF91A7FF), background = bg, surface = surface) else lightColorScheme(primary = accent, background = bg, surface = surface)) {
        Scaffold(containerColor = bg, topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = RoundedCornerShape(12.dp), color = accent, modifier = Modifier.size(36.dp)) {
                            Box(contentAlignment = Alignment.Center) { Text("文", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp) }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Hypertranslator", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = textColor)
                            Text("Your words, understood.", fontSize = 11.sp, color = muted)
                        }
                    }
                },
                actions = {
                    TextButton(onClick = {
                        if (Settings.canDrawOverlays(context)) {
                            context.startService(Intent(context, FloatingTranslateService::class.java))
                        } else {
                            context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                        }
                    }) { Text("Float") }
                    IconButton(onClick = { showHistory = !showHistory }) { Icon(Icons.Default.History, "History", tint = textColor) }
                    TextButton(onClick = { darkMode = !darkMode }) { Text(if (darkMode) "Light" else "Dark") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = bg)
            )
        }) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Text("Break the language barrier", fontSize = 25.sp, fontWeight = FontWeight.Bold, color = textColor)
                    Spacer(Modifier.height(5.dp))
                    Text("Translate words and phrases in seconds.", color = muted, fontSize = 14.sp)
                }
                item {
                    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = surface)) {
                        Column(Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                LanguagePicker("From", source, { source = it }, darkMode, Modifier.weight(1f))
                                IconButton(onClick = {
                                    val oldSource = source
                                    source = target
                                    target = oldSource
                                    if (output.isNotBlank()) { input = output; output = "" }
                                    error = ""
                                }) { Icon(Icons.Default.SwapHoriz, "Swap languages", tint = accent) }
                                LanguagePicker("To", target, { target = it }, darkMode, Modifier.weight(1f))
                            }
                            HorizontalDivider(Modifier.padding(vertical = 14.dp), color = if (darkMode) Color(0xFF343B48) else Color(0xFFE8EBF1))
                            Text("YOUR TEXT", fontSize = 10.sp, color = muted, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Spacer(Modifier.height(10.dp))
                            Box {
                                if (input.isEmpty()) Text("Type something to translate…", color = muted, fontSize = 17.sp)
                                BasicTextField(
                                    value = input,
                                    onValueChange = { if (it.length <= 5000) input = it },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 130.dp),
                                    textStyle = androidx.compose.ui.text.TextStyle(color = textColor, fontSize = 18.sp, lineHeight = 26.sp),
                                    cursorBrush = androidx.compose.ui.graphics.SolidColor(accent)
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("${input.length} / 5000", fontSize = 11.sp, color = muted)
                                TextButton(onClick = { input = ""; output = ""; error = "" }) {
                                    Icon(Icons.Default.Delete, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp)); Text("Clear")
                                }
                            }
                            Button(
                                onClick = {
                                    if (input.isBlank()) { error = "Enter some text first."; return@Button }
                                    if (source.code == target.code) { error = "Choose two different languages."; return@Button }
                                    scope.launch {
                                        loading = true; error = ""
                                        try {
                                            val result = withContext(Dispatchers.IO) { translateText(input.trim(), source.code, target.code) }
                                            output = result
                                            history.add(0, input.trim() to result)
                                            if (history.size > 20) history.removeAt(history.lastIndex)
                                        } catch (e: Exception) {
                                            error = e.message ?: "Translation failed. Please try again."
                                        } finally { loading = false }
                                    }
                                },
                                enabled = !loading,
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                if (loading) CircularProgressIndicator(modifier = Modifier.size(19.dp), strokeWidth = 2.dp, color = Color.White)
                                else Icon(Icons.Default.Translate, null)
                                Spacer(Modifier.width(9.dp))
                                Text(if (loading) "Translating…" else "Translate", fontWeight = FontWeight.SemiBold)
                            }
                            if (error.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                Text(error, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                            }
                        }
                    }
                }
                if (output.isNotBlank()) {
                    item {
                        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = surface)) {
                            Column(Modifier.padding(18.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(target.name.uppercase(), color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                    IconButton(onClick = { clipboard.setText(AnnotatedString(output)) }) {
                                        Icon(Icons.Default.ContentCopy, "Copy translation", tint = muted)
                                    }
                                }
                                Text(output, color = textColor, fontSize = 20.sp, lineHeight = 29.sp)
                                Spacer(Modifier.height(8.dp))
                                Text("Machine translation", color = muted, fontSize = 11.sp)
                            }
                        }
                    }
                }
                if (showHistory && history.isNotEmpty()) {
                    item { Text("Recent translations", color = textColor, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
                    items(history) { entry ->
                        Card(colors = CardDefaults.cardColors(containerColor = surface), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().clickable { input = entry.first; output = entry.second }) {
                            Column(Modifier.padding(14.dp)) {
                                Text(entry.first, color = muted, maxLines = 2, fontSize = 13.sp)
                                Spacer(Modifier.height(5.dp))
                                Text(entry.second, color = textColor, maxLines = 3, fontSize = 15.sp)
                            }
                        }
                    }
                }
                item { Text("Powered by MyMemory • Internet connection required", color = muted, fontSize = 11.sp, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguagePicker(label: String, selected: Language, onSelect: (Language) -> Unit, darkMode: Boolean, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier) {
        Text(label, fontSize = 11.sp, color = if (darkMode) Color(0xFFAAB3C2) else Color(0xFF737B89))
        Spacer(Modifier.height(4.dp))
        Box {
            Surface(
                modifier = Modifier.fillMaxWidth().clickable { expanded = true },
                shape = RoundedCornerShape(12.dp),
                color = if (darkMode) Color(0xFF272E39) else Color(0xFFF2F4F8)
            ) {
                Text(selected.name, modifier = Modifier.padding(horizontal = 10.dp, vertical = 13.dp), color = if (darkMode) Color.White else Color(0xFF202632), fontSize = 13.sp, maxLines = 1)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                languages.forEach { language ->
                    DropdownMenuItem(text = { Text(language.name) }, onClick = { onSelect(language); expanded = false })
                }
            }
        }
    }
}

private fun translateText(text: String, source: String, target: String): String {
    val query = URLEncoder.encode(text, "UTF-8")
    val pair = URLEncoder.encode("$source|$target", "UTF-8")
    val connection = (URL("https://api.mymemory.translated.net/get?q=$query&langpair=$pair").openConnection() as HttpURLConnection)
    connection.requestMethod = "GET"
    connection.connectTimeout = 15000
    connection.readTimeout = 20000
    return try {
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val body = stream.bufferedReader().use { it.readText() }
        if (status !in 200..299) throw IllegalStateException("Translation service error ($status). Try again later.")
        val json = JSONObject(body)
        if (json.optInt("responseStatus") != 200) {
            throw IllegalStateException(json.optString("responseDetails", "No translation was returned."))
        }
        val translated = json.getJSONObject("responseData").optString("translatedText")
        if (translated.isBlank()) throw IllegalStateException("The service returned an empty translation.")
        translated
    } finally {
        connection.disconnect()
    }
}
