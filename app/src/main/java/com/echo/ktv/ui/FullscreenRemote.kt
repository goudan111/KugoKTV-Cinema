package com.echo.ktv.ui

import android.view.KeyEvent as AndroidKey
import android.view.KeyEvent.*
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.os.Handler
import android.os.Looper
import kotlin.math.roundToInt

internal enum class PanelRow { BUTTONS, SEEK, EXIT, VOLUME }
internal enum class Transport { TOGGLE, PLAY, PAUSE, FAVORITE, VOCAL, NEXT, REWIND, FORWARD }

private fun time(ms: Long): String {
    val seconds = ms.coerceAtLeast(0) / 1000
    return "%02d:%02d".format(seconds / 60, seconds % 60)
}

// The key target outlives the animated controls. A wake press never arms OK.
@Composable
internal fun FullscreenRemote(
    title: String, artist: String, playing: Boolean, favorite: Boolean, vocal: Boolean,
    volume: Float, position: Long, duration: Long,
    onCommand: (Transport) -> Unit, onSeek: (Long) -> Unit,
    onVolume: (Float) -> Unit, close: () -> Unit
) {
    val root = remember { FocusRequester() }
    var visible by remember { mutableStateOf(true) }
    var revision by remember { mutableStateOf(0) }
    var row by remember { mutableStateOf(PanelRow.BUTTONS) }
    var index by remember { mutableStateOf(0) }
    var tuning by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var armed by remember { mutableStateOf(KEYCODE_UNKNOWN) }
    val held = remember { mutableSetOf<Int>() }
    val wakeOnly = remember { mutableSetOf<Int>() }

    fun touch() { visible = true; revision++ }
    fun back() {
        if (row == PanelRow.VOLUME) { row = PanelRow.BUTTONS; touch() }
        else close()
    }
    BackHandler(enabled = !tuning) { back() }
    LaunchedEffect(tuning) {
        if (!tuning) root.requestFocus()
    }
    val timer = remember { Handler(Looper.getMainLooper()) }
    DisposableEffect(playing, tuning, revision, dragging) {
        visible = true
        val hide = Runnable {
            visible = false
            row = PanelRow.BUTTONS
            armed = KEYCODE_UNKNOWN
        }
        if (playing && !tuning && !dragging) timer.postDelayed(hide, 4000L)
        onDispose { timer.removeCallbacks(hide) }
    }
    fun activate() {
        touch()
        when (row) {
            PanelRow.EXIT -> close()
            PanelRow.SEEK, PanelRow.VOLUME -> row = PanelRow.BUTTONS
            PanelRow.BUTTONS -> when (index) {
                0 -> onCommand(Transport.TOGGLE)
                1 -> onCommand(Transport.FAVORITE)
                2 -> onCommand(Transport.VOCAL)
                3 -> tuning = true
                4 -> onCommand(Transport.NEXT)
                5 -> row = PanelRow.VOLUME
            }
        }
    }
    fun horizontal(delta: Int) {
        when (row) {
            PanelRow.BUTTONS -> index = (index + delta).coerceIn(0, 5)
            PanelRow.SEEK -> if (duration > 0) onSeek((position + delta * 10000L).coerceIn(0, duration))
            PanelRow.VOLUME -> onVolume(((volume * 100).roundToInt() + delta * 5).coerceIn(0,100) / 100f)
            PanelRow.EXIT -> Unit
        }
    }
    fun route(e: AndroidKey): Boolean {
        val code = e.keyCode
        val ok = code == KEYCODE_DPAD_CENTER || code == KEYCODE_ENTER ||
            code == KEYCODE_NUMPAD_ENTER || code == KEYCODE_SPACE || code == KEYCODE_BUTTON_A
        val direction = code in KEYCODE_DPAD_UP..KEYCODE_DPAD_RIGHT
        val exit = code == KEYCODE_BACK || code == KEYCODE_ESCAPE
        val media = when (code) {
            KEYCODE_MEDIA_PLAY_PAUSE, KEYCODE_HEADSETHOOK -> Transport.TOGGLE
            KEYCODE_MEDIA_PLAY -> Transport.PLAY
            KEYCODE_MEDIA_PAUSE -> Transport.PAUSE
            KEYCODE_MEDIA_NEXT -> Transport.NEXT
            KEYCODE_MEDIA_REWIND -> Transport.REWIND
            KEYCODE_MEDIA_FAST_FORWARD -> Transport.FORWARD
            else -> null
        }
        if (tuning || (!ok && !direction && !exit && media == null)) return false
        if (e.action == ACTION_UP) {
            val paired = held.remove(code)
            val wake = wakeOnly.remove(code)
            val confirm = armed == code
            if (confirm) armed = KEYCODE_UNKNOWN
            if (!paired || e.isCanceled) return true
            touch()
            if (!wake && confirm) {
                if (exit) back() else if (ok) activate()
            }
            return true
        }
        if (e.action != ACTION_DOWN) return true
        if (e.repeatCount == 0) {
            held.add(code)
            wakeOnly.remove(code)
            armed = KEYCODE_UNKNOWN
        } else if (code !in held) return true
        if (!visible && (direction || ok)) wakeOnly.add(code)
        touch()
        if (code in wakeOnly) return true
        if (ok || exit) {
            if (e.repeatCount == 0) armed = code
        } else if (media != null) {
            if (e.repeatCount == 0 || media == Transport.REWIND || media == Transport.FORWARD) onCommand(media)
        } else when (code) {
            KEYCODE_DPAD_LEFT -> horizontal(-1)
            KEYCODE_DPAD_RIGHT -> horizontal(1)
            KEYCODE_DPAD_UP -> row = when (row) {
                PanelRow.BUTTONS -> PanelRow.SEEK
                PanelRow.VOLUME -> PanelRow.BUTTONS
                else -> PanelRow.EXIT
            }
            KEYCODE_DPAD_DOWN -> row = if (row == PanelRow.EXIT) PanelRow.SEEK else PanelRow.BUTTONS
        }
        return true
    }

    Box(Modifier.fillMaxSize().focusRequester(root)
        .onPreviewKeyEvent { route(it.nativeKeyEvent) }.focusable()) {
        AnimatedVisibility(visible, Modifier.align(Alignment.TopCenter),
            enter = fadeIn(tween(140)), exit = fadeOut(tween(160))) {
            Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xD9000000),Color.Transparent)))
                .padding(horizontal = 30.dp, vertical = 22.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                RemoteButton("← 退出全屏", row == PanelRow.EXIT) { close() }
                Text(when(row) {
                    PanelRow.SEEK -> "左右快退 / 快进 10 秒   ·   下键返回按钮"
                    PanelRow.VOLUME -> "左右调节音量   ·   确认完成"
                    else -> "左右选择   ·   确认操作   ·   上键调进度"
                }, color = Color.White, fontSize = 15.sp)
            }
        }
        AnimatedVisibility(visible, Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(180)) { it } + fadeIn(tween(120)),
            exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(220))) {
            Column(Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent,Color(0xD908080B),Color(0xFA08080B))))
                .padding(start = 30.dp, end = 30.dp, top = 44.dp, bottom = 24.dp)) {
                val seeking = row == PanelRow.SEEK
                Row(Modifier.fillMaxWidth()
                    .border(2.dp, if (seeking) Color.White else Color.Transparent, RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Slider(value = if (duration > 0) (position.toFloat()/duration).coerceIn(0f,1f) else 0f,
                        enabled = duration > 0,
                        onValueChange = { fraction ->
                            touch(); dragging = true; row = PanelRow.SEEK
                            onSeek((fraction * duration).toLong().coerceIn(0, duration))
                        },
                        onValueChangeFinished = { dragging = false; touch() },
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KtvTheme.Accent,
                            inactiveTrackColor = Color.White.copy(alpha=.35f)),
                        modifier = Modifier.weight(1f).focusProperties { canFocus = false })
                    Text(time(position) + " / " + if (duration > 0) time(duration) else "--:--",
                        Modifier.padding(start=12.dp), color=Color.White, fontSize=15.sp)
                }
                Spacer(Modifier.height(9.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(title, color=Color.White, fontWeight=FontWeight.Bold, fontSize=19.sp, maxLines=1, overflow=TextOverflow.Ellipsis)
                        Text(artist, color=KtvTheme.TextMuted, fontSize=14.sp, maxLines=1, overflow=TextOverflow.Ellipsis)
                    }
                    val percent = (volume*100).roundToInt()
                    val labels = listOf(if (playing) "暂停" else "播放", if (favorite) "已收藏" else "收藏",
                        if (vocal) "伴奏" else "原唱","调音","切歌",if (row == PanelRow.VOLUME) "‹  $percent%  ›" else "音量 $percent%")
                    labels.forEachIndexed { i, label ->
                        RemoteButton(label, index == i && (row == PanelRow.BUTTONS || row == PanelRow.VOLUME),
                            (i == 1 && favorite) || (i == 2 && vocal)) {
                            if (visible) {
                                if (i != index) row = PanelRow.BUTTONS
                                index = i
                                if (row != PanelRow.VOLUME) row = PanelRow.BUTTONS
                                activate()
                            } else touch()
                        }
                    }
                }
            }
        }
    }
    if (tuning) KtvDspTuningDialog { tuning = false; touch() }
}

@Composable
private fun RemoteButton(label: String, active: Boolean, highlighted: Boolean = false, click: () -> Unit) {
    val shape = RoundedCornerShape(9.dp)
    Box(Modifier.height(45.dp).background(if (active) Color.White else Color(0xEA28282D), shape)
        .border(if (active) 3.dp else 1.dp, if (active) Color(0xFFFF4054) else Color(0x665F5F65), shape)
        .semantics { selected = active }.focusProperties { canFocus = false }.clickable(onClick = click)
        .padding(horizontal = 15.dp), contentAlignment = Alignment.Center) {
        Text(label, color = if (active) Color.Black else if (highlighted) KtvTheme.Accent else Color.White,
            fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
