package com.crawlerstation

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class StationItem(
    val name: String,
    val desc: String,
    val category: String,
    val url: String,
    val size: String,
    val version: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    StationScreen()
                }
            }
        }
    }
}

private const val REMOTE_URL =
    "https://raw.githubusercontent.com/realikekjh/crawler-station/main/data/station.json"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StationScreen() {
    val context = LocalContext.current
    var items by remember { mutableStateOf(loadBundled(context)) }
    var source by remember { mutableStateOf("内置数据") }
    var updated by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val text = withContext(Dispatchers.IO) {
            try {
                fetchRemote()
            } catch (_: Exception) {
                null
            }
        }
        if (!text.isNullOrEmpty()) {
            val parsed = parse(text)
            if (parsed.first.isNotEmpty()) {
                items = parsed.first
                source = "云端爬虫"
                updated = parsed.second
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("下载站", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF0B1220))
            )
        },
        containerColor = Color(0xFF0B1220)
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            Text(
                text = if (updated.isNotEmpty()) "来源：$source · 更新于 $updated" else "来源：$source",
                color = Color(0xFF64748B),
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                items(items) { item ->
                    ItemCard(item) {
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url)))
                        } catch (_: Exception) {
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ItemCard(item: StationItem, onDownload: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF111C2E))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    item.name,
                    color = Color(0xFFE2E8F0),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(2.dp))
                Text(item.desc, color = Color(0xFF94A3B8), fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AssistChip(
                        onClick = { },
                        label = { Text(item.category, fontSize = 11.sp) },
                        colors = AssistChipDefaults.assistChipColors(labelColor = Color(0xFF38BDF8))
                    )
                    Spacer(Modifier.width(8.dp))
                    val meta = listOf(item.size, item.version).filter { it.isNotEmpty() }.joinToString(" · ")
                    if (meta.isNotEmpty()) {
                        Text(meta, color = Color(0xFF64748B), fontSize = 11.sp)
                    }
                }
            }
            Button(
                onClick = onDownload,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))
            ) {
                Text("下载", fontSize = 14.sp)
            }
        }
    }
}

private fun loadBundled(context: android.content.Context): List<StationItem> {
    return try {
        val text = context.assets.open("station.json").bufferedReader().use { it.readText() }
        parse(text).first
    } catch (_: Exception) {
        emptyList()
    }
}

private fun fetchRemote(): String? {
    val conn = URL(REMOTE_URL).openConnection() as HttpURLConnection
    conn.connectTimeout = 8000
    conn.readTimeout = 8000
    conn.requestMethod = "GET"
    return try {
        if (conn.responseCode == 200) conn.inputStream.bufferedReader().use { it.readText() } else null
    } finally {
        conn.disconnect()
    }
}

private fun parse(text: String): Pair<List<StationItem>, String> {
    val root = JSONObject(text)
    val arr = root.optJSONArray("items") ?: return Pair(emptyList(), "")
    val out = ArrayList<StationItem>()
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        out.add(
            StationItem(
                o.optString("name"),
                o.optString("desc"),
                o.optString("category"),
                o.optString("url"),
                o.optString("size"),
                o.optString("version")
            )
        )
    }
    return Pair(out, root.optString("updated"))
}
