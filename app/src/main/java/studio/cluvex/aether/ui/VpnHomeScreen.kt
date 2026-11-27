package studio.cluvex.aether.ui

import android.content.Context
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.delay
import studio.cluvex.aether.core.AetherRuntime
import studio.cluvex.aether.core.AetherState
import java.time.Duration
import java.time.Instant
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class VpnState { Disconnected, Connecting, Connected }

@Composable
fun VpnHomeScreen(
    appName: String,
    state: VpnState,
    duration: String,
    download: String,
    upload: String,
    location: String, // کشور واقعی IP خروجی
    dark: Boolean,
    onToggle: () -> Unit,
    onDarkChange: (Boolean) -> Unit
) {
    val bg = if (dark) Color(0xFF111825) else Color(0xFFF5F5F3)
    val card = if (dark) Color(0xFF19212E) else Color.White
    val track = if (dark) Color(0xFF222B39) else Color(0xFFEBEBE9)
    val ink = if (dark) Color(0xFFF1F3F5) else Color(0xFF171A18)
    val muted = Color(0xFF858C91)
    val accent = when (state) {
        VpnState.Disconnected -> muted
        VpnState.Connecting -> Color(0xFFF5A20D)
        VpnState.Connected -> Color(0xFF16BC84)
    }
    var menu by remember { mutableStateOf(false) }
    val knobY by animateDpAsState(
        when (state) {
            VpnState.Disconnected -> 138.dp
            VpnState.Connecting -> 98.dp
            VpnState.Connected -> 8.dp
        }, label = "knob"
    )
    val fill by animateFloatAsState(
        when (state) {
            VpnState.Disconnected -> 0f
            VpnState.Connecting -> 0.42f
            VpnState.Connected -> 1f
        }, label = "fill"
    )

    Column(
        Modifier.fillMaxSize().background(bg).verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(appName, color = ink, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            Box {
                TextButton(onClick = { menu = true }) { Text("☰", color = ink, fontSize = 22.sp) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(if (dark) "Light mode" else "Dark mode") },
                        onClick = { onDarkChange(!dark); menu = false }
                    )
                }
            }
        }

        Spacer(Modifier.height(40.dp))
        Surface(color = card, shape = CircleShape, shadowElevation = 4.dp) {
            Text(
                when (state) {
                    VpnState.Disconnected -> "Press the button to connect"
                    VpnState.Connecting -> "Connecting..."
                    VpnState.Connected -> "✓  Connected  |  $duration"
                },
                color = ink, modifier = Modifier.padding(24.dp, 14.dp)
            )
        }

        Spacer(Modifier.height(48.dp))
        Box(
            Modifier.size(130.dp, 260.dp).shadow(10.dp, CircleShape)
                .background(card, CircleShape).padding(7.dp)
                .clip(CircleShape).background(track),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(Modifier.fillMaxWidth().fillMaxHeight(fill).background(accent))
            Box(
                Modifier.align(Alignment.TopCenter).offset(y = knobY).size(100.dp)
                    .shadow(8.dp, CircleShape).background(card, CircleShape)
                    .clickable(onClickLabel = "Toggle VPN", onClick = onToggle),
                contentAlignment = Alignment.Center
            ) { Text("⏻", color = accent, fontSize = 40.sp) }
        }

        if (state == VpnState.Connected) {
            Spacer(Modifier.height(32.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("↓ Download" to download, "↑ Upload" to upload).forEach { (label, value) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(label, color = muted)
                        Text(value, color = ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
            Surface(color = card, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                Text(location, color = ink, modifier = Modifier.padding(24.dp, 18.dp))
            }
        }
    }
}

private fun speed(b: Long) = when {
    b >= 1_048_576 -> "%.1f MB/s".format(b / 1_048_576.0)
    b >= 1024 -> "${b / 1024} KB/s"
    else -> "$b B/s"
}

/** Binds the screen to the real tunnel state and traffic counters. */
@Composable
fun VpnHomeRoute(
    modifier: Modifier,
    state: AetherState,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val traffic by AetherRuntime.throughput.collectAsState()
    val prefs = LocalContext.current.getSharedPreferences("vpn_home", Context.MODE_PRIVATE)
    var dark by rememberSaveable { mutableStateOf(prefs.getBoolean("dark", true)) }
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(state) {
        while (true) { now = Instant.now(); delay(1000) }
    }
    val connected = state as? AetherState.Connected
    val ui = when {
        connected?.socksAlive == true -> VpnState.Connected
        connected != null || state is AetherState.Starting || state is AetherState.Stopping -> VpnState.Connecting
        else -> VpnState.Disconnected
    }
    val secs = connected?.let { Duration.between(it.since, now).seconds.coerceAtLeast(0) } ?: 0L

    Column(modifier.fillMaxSize()) {
        if (state is AetherState.Failed) {
            Text(state.error, color = MaterialTheme.colorScheme.error, maxLines = 4,
                modifier = Modifier.padding(12.dp))
        }
        VpnHomeScreen(
            appName = "Soul Plas",
            state = ui,
            duration = "%02d:%02d:%02d".format(secs / 3600, secs / 60 % 60, secs % 60),
            download = speed(traffic.rateDown),
            upload = speed(traffic.rateUp),
            location = when {
                connected?.vpnActive == true -> "VPN mode"
                else -> "Proxy mode: 127.0.0.1:1819"
            },
            dark = dark,
            onToggle = {
                when (state) {
                    is AetherState.Idle, is AetherState.Failed -> onConnect()
                    is AetherState.Stopping -> Unit
                    else -> onDisconnect()
                }
            },
            onDarkChange = { dark = it; prefs.edit().putBoolean("dark", it).apply() },
        )
    }
}
