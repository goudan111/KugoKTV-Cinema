package com.echo.ktv.ui

import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import com.echo.ktv.R
import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import coil.compose.AsyncImage
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import com.echo.ktv.api.KugouApi
import com.echo.ktv.api.MvItem
import com.echo.ktv.api.SingerItem
import com.echo.ktv.api.SongItem
import com.echo.ktv.playback.KtvPlayerManager
import com.echo.ktv.playback.PlayableItem
import com.echo.ktv.server.IpUtils
import com.echo.ktv.playback.asSong
import com.echo.ktv.playback.sameRecording
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.echo.ktv.server.QrCodeUtils
import kotlinx.coroutines.delay

// Premium Commercial KTV Design System & Tokens
object KtvTheme {
    val Background = Color(0xFF09090A)
    val SurfaceDark = Color(0xFF1A1A1D)
    val CardBg = Color(0xFF242427).copy(alpha = 0.85f)
    val CardBgHover = Color(0xFF414144)
    val CardBorder = Color(0xFF414144).copy(alpha = 0.6f)
    val Accent = Color(0xFFFF5260)
    val AccentPink = Color(0xFFFF3849)
    val AccentPurple = Color(0xFFB91D32)
    val AccentGradient = Brush.horizontalGradient(colors = listOf(Color(0xFFFF5260), Color(0xFFBD0F21)))
    val GoldGradient = Brush.horizontalGradient(colors = listOf(Color(0xFFFFD700), Color(0xFFFFA500)))
    val TextMain = Color(0xFFF8FAFC)
    val TextMuted = Color(0xFFC6C6CA)
}

@Composable
fun FavoriteHeartIcon(
    isFav: Boolean,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 15.dp
) {
    androidx.compose.foundation.Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.5f, h * 0.85f)
            cubicTo(w * 0.12f, h * 0.58f, 0f, h * 0.32f, w * 0.22f, h * 0.12f)
            cubicTo(w * 0.38f, -h * 0.02f, w * 0.48f, h * 0.14f, w * 0.5f, h * 0.22f)
            cubicTo(w * 0.52f, h * 0.14f, w * 0.62f, -h * 0.02f, w * 0.78f, h * 0.12f)
            cubicTo(w * 1.0f, h * 0.32f, w * 0.88f, h * 0.58f, w * 0.5f, h * 0.85f)
            close()
        }

        if (isFav) {
            drawPath(
                path = path,
                color = Color(0xFFFF3849)
            )
        } else {
            drawPath(
                path = path,
                color = Color.White.copy(alpha = 0.85f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 1.7.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round
                )
            )
        }
    }
}

@Composable
fun TvFocusableItem(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enlarge: Boolean = true,
    content: @Composable BoxScope.(isFocused: Boolean) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    Box(
        modifier = modifier
            .scale(if (isFocused && enlarge) 1.04f else 1.0f)
            .border(
                width = if (isFocused) 3.dp else 1.dp,
                color = if (isFocused) Color.White else KtvTheme.CardBorder,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .clip(RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
    ) {
        content(isFocused)
    }
}

@Composable
fun MainTvScreen(previewSongs: List<SongItem>? = null, previewIp: String? = null) {
    CinemaViewport { MainTvContent(previewSongs, previewIp) }
}

@Composable
private fun CinemaViewport(content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val base = LocalDensity.current
        val scale = minOf(1f, maxWidth.value / 960f, maxHeight.value / 540f).coerceAtLeast(0.1f)
        CompositionLocalProvider(LocalDensity provides Density(base.density * scale, base.fontScale), content = content)
    }
}

@Composable
private fun MainTvContent(previewSongs: List<SongItem>?, previewIp: String?) {
    val context = LocalContext.current

    var currentTab by remember { mutableStateOf("home") } // home, search, queue, songs_list, category, favorites, history
    var isPlayerFullscreen by remember { mutableStateOf(false) }
    var searchKeyword by remember { mutableStateOf("") }
    var searchMode by remember { mutableStateOf("song") } // song or singer
    var searchSongs by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var searchSingers by remember { mutableStateOf<List<SingerItem>>(emptyList()) }
    var hotPending by remember { mutableStateOf(previewSongs == null) }
    var hotSongs by remember { mutableStateOf(previewSongs ?: emptyList()) }
    var displaySongsList by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var listTitle by remember { mutableStateOf("") }
    var currentCategoryName by remember { mutableStateOf("") }
    var showQrDialog by remember { mutableStateOf(false) }

    var currentSingerId by remember { mutableStateOf(0) }
    var currentSingerName by remember { mutableStateOf("") }
    var currentSingerPage by remember { mutableStateOf(1) }
    var totalSongsCount by remember { mutableStateOf(0) }
    var hasMoreSongs by remember { mutableStateOf(false) }
    var isLoadingMoreSongs by remember { mutableStateOf(false) }

    var listRequest by remember { mutableStateOf(0) }
    var searchRequest by remember { mutableStateOf(0) }
    var pendingList by remember { mutableStateOf(false) }
    fun resetList(): Int {
        listRequest++
        displaySongsList = emptyList()
        totalSongsCount = 0
        hasMoreSongs = false
        isLoadingMoreSongs = false
        pendingList = true
        currentSingerPage = 1
        return listRequest
    }
    fun resetSearch() {
        searchRequest++
        searchSongs = emptyList()
        searchSingers = emptyList()
    }
    val loading by KtvPlayerManager.loading.collectAsState()
    val playlist by KtvPlayerManager.playlist.collectAsState()
    val currentPlaying by KtvPlayerManager.currentPlaying.collectAsState()
    val isPlaying by KtvPlayerManager.isPlaying.collectAsState()
    val isVocalEliminated by KtvPlayerManager.isVocalEliminated.collectAsState()
    val history by KtvPlayerManager.history.collectAsState()
    val favorites by KtvPlayerManager.favorites.collectAsState()
    val localSongs by KtvPlayerManager.localSongs.collectAsState()

    // Total ordered count = queued + currently playing
    val totalSelectedCount = playlist.size + (if (currentPlaying != null) 1 else 0)

    // Explicit search execution function called on Search button click
    val performSearch: () -> Unit = {
        if (searchKeyword.isNotBlank()) {
            Toast.makeText(context, "正在检索: $searchKeyword", Toast.LENGTH_SHORT).show()
            resetSearch()
            val request = searchRequest
            if (searchMode == "song") {
                KugouApi.searchSong(searchKeyword) { result ->
                    if (searchRequest != request || currentTab != "search") return@searchSong
                    result.onFailure { Toast.makeText(context, "搜索失败，请重试", Toast.LENGTH_SHORT).show() }
                    result.onSuccess { searchSongs = it }
                }
            } else {
                KugouApi.searchSinger(searchKeyword) { result ->
                    if (searchRequest != request || currentTab != "search") return@searchSinger
                    result.onFailure { Toast.makeText(context, "搜索失败，请重试", Toast.LENGTH_SHORT).show() }
                    result.onSuccess { searchSingers = it }
                }
            }
        }
    }

    LaunchedEffect(currentTab) {
        if (currentTab != "search") searchRequest++
    }
    // Load initial Hot songs
    LaunchedEffect(Unit) {
        if (previewSongs == null) KugouApi.getHotSongs { result ->
            hotPending = false
            if (currentTab == "songs_list" && listTitle == "热歌榜") {
                pendingList = false
                displaySongsList = result.getOrDefault(emptyList())
                totalSongsCount = displaySongsList.size
            }
            result.onSuccess { hotSongs = it }
        }
    }

    LaunchedEffect(currentPlaying) {
        if (currentPlaying == null) isPlayerFullscreen = false
    }
    // Handle Back Press for TV navigation
    if (isPlayerFullscreen) {
        BackHandler {
            isPlayerFullscreen = false
        }
    } else if (currentTab == "category" && currentCategoryName.isNotEmpty()) {
        BackHandler {
            currentCategoryName = ""
        }
    } else if (currentTab != "home") {
        BackHandler {
            currentTab = "home"
        }
    }

    if (isPlayerFullscreen && currentPlaying != null) {
        // Fullscreen Player
        VideoPlayerOverlay(
            item = currentPlaying!!,
            onCloseFullscreen = { isPlayerFullscreen = false }
        )
    } else {
        // Main Home Layout or Tab Sub-screen
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(KtvTheme.Background)
        ) {
            if (currentTab == "home") {
                Image(painterResource(R.drawable.stage), null, Modifier.fillMaxWidth().fillMaxHeight(.71f), contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxWidth().fillMaxHeight(.71f).background(Brush.verticalGradient(
                    0f to Color.Black.copy(alpha=.8f), .27f to Color.Transparent,
                    .60f to Color.Transparent, 1f to KtvTheme.Background)))
            }
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 16.dp)) {
                // Top Action Bar (Clean 6 Essential Buttons)
                TopBar(
                    selectedSize = totalSelectedCount,
                    onSearchClick = { currentTab = "search" },
                    onQueueClick = { currentTab = "queue" },
                    onQrClick = { showQrDialog = true },
                    onVocalClick = { KtvPlayerManager.setVocalElimination(!isVocalEliminated) },
                    onSkipClick = { KtvPlayerManager.skipCurrent() },
                    onPlayPauseClick = { KtvPlayerManager.togglePlayPause() },
                    isVocalEliminated = isVocalEliminated,
                    isPlaying = isPlaying
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (currentTab == "home") {
                    val initial = remember { FocusRequester() }
                    LaunchedEffect(Unit) { withFrameNanos { }; initial.requestFocus() }
                    fun library(name: String, songs: List<SongItem>) {
                        resetList()
                        pendingList = name == "热歌榜" && hotPending
                        totalSongsCount = songs.size
                        hasMoreSongs = false
                        displaySongsList = songs
                        listTitle = name
                        currentTab = "songs_list"
                    }
                    Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (currentPlaying == null) "K U G O    /    L I V E" else if (loading) "正在加载" else if (isPlaying) "正在播放" else "已暂停",
                                color = KtvTheme.Accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(currentPlaying?.title ?: "今晚，你是主唱", color = Color.White,
                                fontSize = if (currentPlaying == null) 42.sp else 34.sp,
                                fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(currentPlaying?.artist ?: "遥控器选歌，也可以用手机扫码点歌", color = KtvTheme.TextMuted,
                                fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(18.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                CinemaAction(if (currentPlaying == null) "开始点歌" else "全屏播放", Modifier.focusRequester(initial), true) {
                                    if (currentPlaying != null) isPlayerFullscreen = true
                                    else { searchMode = "song"; currentTab = "search" }
                                }
                                CinemaAction("歌手点歌") { searchMode = "singer"; currentTab = "search" }
                            }
                        }
                        if (currentPlaying != null) {
                            PlaybackPreviewCard(currentPlaying, isPlaying, playlist, { isPlayerFullscreen = true },
                                Modifier.fillMaxWidth(.44f).fillMaxHeight(.9f))
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CinemaAction("热歌榜", Modifier.weight(1f), expand = true) { library("热歌榜", hotSongs) }
                        CinemaAction("分类点歌", Modifier.weight(1f), expand = true) { currentCategoryName = ""; currentTab = "category" }
                        CinemaAction("我的常唱", Modifier.weight(1f), expand = true) { currentTab = "history" }
                        CinemaAction("我的收藏", Modifier.weight(1f), expand = true) { currentTab = "favorites" }
                        CinemaAction("本地歌曲", Modifier.weight(1f), expand = true) { library("本地歌曲", localSongs) }
                    }
                    Text("热门单曲", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 6.dp))
                    if (hotSongs.isEmpty()) {
                        Box(Modifier.fillMaxWidth().height(104.dp), contentAlignment = Alignment.CenterStart) {
                            Text(if (hotPending) "正在加载热歌…" else "暂无热歌，可通过搜索或本地歌曲点歌", color = KtvTheme.TextMuted, fontSize = 15.sp)
                        }
                    } else {
                        LazyRow(Modifier.fillMaxWidth(), contentPadding = PaddingValues(7.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(hotSongs.size) { i ->
                                val song = hotSongs[i]
                                TvFocusableItem({ KtvPlayerManager.addSongToQueue(song) }, Modifier.size(204.dp, 90.dp), enlarge = false) { focused ->
                                    Row(Modifier.fillMaxSize().background(if (focused) Color.White else KtvTheme.SurfaceDark)
                                        .padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text((i+1).toString().padStart(2,'0'), fontWeight = FontWeight.Black, fontSize = 28.sp,
                                            color = if (focused) Color(0xFFC31420) else KtvTheme.Accent)
                                        Column(Modifier.padding(start = 12.dp)) {
                                            Text(song.title, color = if (focused) Color.Black else Color.White, fontWeight = FontWeight.Bold,
                                                fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(song.artist, color = if (focused) Color.DarkGray else KtvTheme.TextMuted,
                                                fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Sub-screens
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        when (currentTab) {
                            "songs_list" -> SongsListGrid(
                                title = listTitle,
                                pending = pendingList,
                                songs = displaySongsList,
                                totalCount = if (totalSongsCount > 0) totalSongsCount else displaySongsList.size,
                                hasMore = hasMoreSongs,
                                isLoadingMore = isLoadingMoreSongs,
                                onLoadMore = {
                                    if (!isLoadingMoreSongs && hasMoreSongs) {
                                        isLoadingMoreSongs = true
                                        val request = listRequest
                                        val nextPage = currentSingerPage + 1
                                        KugouApi.getSingerSongs(currentSingerId, currentSingerName, page = nextPage, pageSize = 30) { result ->
                                            if (request != listRequest || currentTab != "songs_list" || currentSingerPage + 1 != nextPage) return@getSingerSongs
                                            isLoadingMoreSongs = false
                                            result.onSuccess { (list, total) ->
                                                if (list.isNotEmpty()) {
                                                    currentSingerPage = nextPage
                                                    displaySongsList = displaySongsList + list
                                                    totalSongsCount = total
                                                    hasMoreSongs = displaySongsList.size < total
                                                } else {
                                                    hasMoreSongs = false
                                                }
                                            }
                                            result.onFailure {
                                                isLoadingMoreSongs = false
                                                Toast.makeText(context, "加载更多失败，请重试", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                },
                                onSelect = { song -> KtvPlayerManager.addSongToQueue(song) },
                                onBack = { currentTab = "home" }
                            )
                            "favorites" -> SongsListGrid(
                                title = "我的收藏歌单 (${favorites.size} 首)",
                                songs = favorites,
                                onSelect = { song -> KtvPlayerManager.addSongToQueue(song) },
                                onBack = { currentTab = "home" }
                            )
                            "history" -> SongsListGrid(
                                title = "经典常唱记录 (${history.size} 首)",
                                songs = history,
                                onSelect = { song -> KtvPlayerManager.addSongToQueue(song) },
                                onBack = { currentTab = "home" }
                            )
                            "category" -> {
                                if (currentCategoryName.isNotEmpty()) {
                                    SongsListGrid(
                                        title = "分类 - $currentCategoryName",
                                        pending = pendingList,
                                        songs = displaySongsList,
                                        onSelect = { song -> KtvPlayerManager.addSongToQueue(song) },
                                        onBack = { currentCategoryName = "" }
                                    )
                                } else {
                                    CategorySelectionGrid(
                                        onSelect = { category ->
                                            val request = resetList()
                                            currentCategoryName = category
                                            Toast.makeText(context, "正在查询分类: $category", Toast.LENGTH_SHORT).show()
                                            KugouApi.searchSong(category) { result ->
                                                if (request != listRequest || currentTab != "category" || currentCategoryName != category) return@searchSong
                                                pendingList = false
                                                result.onSuccess {
                                                    displaySongsList = it
                                                    if (it.isEmpty()) {
                                                        Toast.makeText(context, "未找到该分类的歌曲", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                                result.onFailure { err ->
                                                    Toast.makeText(context, "获取分类失败: ${err.message}", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        },
                                        onBack = { currentTab = "home" }
                                    )
                                }
                            }
                            "search" -> SearchContent(
                                keyword = searchKeyword,
                                onKeywordChange = { resetSearch(); searchKeyword = it },
                                searchMode = searchMode,
                                onSearchModeChange = { resetSearch(); searchMode = it },
                                onExecuteSearch = performSearch,
                                songs = searchSongs,
                                singers = searchSingers,
                                onSelectSong = { song -> KtvPlayerManager.addSongToQueue(song) },
                                onSelectSinger = { singer ->
                                    val request = resetList()
                                    currentSingerId = singer.singerId
                                    currentSingerName = singer.singerName
                                    currentSingerPage = 1
                                    listTitle = "${singer.singerName} - 全部歌曲"
                                    currentTab = "songs_list"
                                    Toast.makeText(context, "正在加载 ${singer.singerName} 的全部曲目...", Toast.LENGTH_SHORT).show()
                                    KugouApi.getSingerSongs(singer.singerId, singer.singerName, page = 1, pageSize = 30) { result ->
                                        if (request != listRequest || currentTab != "songs_list" || currentSingerId != singer.singerId) return@getSingerSongs
                                        pendingList = false
                                        result.onSuccess { (list, total) ->
                                            displaySongsList = list
                                            totalSongsCount = total
                                            hasMoreSongs = list.size < total
                                        }
                                        result.onFailure {
                                            Toast.makeText(context, "获取曲库失败: ${it.message}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                onBack = { currentTab = "home" }
                            )
                            "queue" -> PlaylistQueueContent(
                                list = playlist,
                                currentPlaying = currentPlaying,
                                onBack = { currentTab = "home" },
                                onGoSearch = {
                                    searchMode = "song"
                                    currentTab = "search"
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showQrDialog) {
        val address by produceState(previewIp ?: IpUtils.getLocalIpAddress(context), previewIp) {
            if (previewIp != null) value = previewIp
            else while (true) {
                value = IpUtils.getLocalIpAddress(context)
                kotlinx.coroutines.delay(1500)
            }
        }
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showQrDialog = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            CinemaViewport { PhonePanel(address) { showQrDialog = false } }
        }
    }
}

@Composable
internal fun PhonePanel(address: String, dismiss: () -> Unit) {
    val close = remember { FocusRequester() }
    LaunchedEffect(Unit) { close.requestFocus() }
    val online = !address.startsWith("127.") && address.isNotBlank() && address != "0.0.0.0"
    val url = "http://$address:19986/"
    val code = remember(url) { if (online) QrCodeUtils.generateQrCode(url, 660, 660) else null }
    Box(Modifier.fillMaxSize().background(Color(0xC5070709)), contentAlignment = Alignment.Center) {
        Row(Modifier.widthIn(max = 668.dp).fillMaxWidth().padding(16.dp)
            .background(Brush.linearGradient(listOf(Color(0xFF351419), Color(0xFF151516), Color(0xFF19191C))), RoundedCornerShape(18.dp))
            .border(1.dp, Color(0xFF4D383B), RoundedCornerShape(18.dp)).padding(30.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    listOf(9,17,24,14,8).forEach { Box(Modifier.size(3.dp,it.dp).background(Color(0xFFFF3445), CircleShape)) }
                    Text("酷唱 KTV", Modifier.padding(start = 7.dp), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.height(14.dp))
                Text(if (online) "手机点歌" else "请先连接网络", fontSize = 32.sp, color = Color.White, fontWeight = FontWeight.Black)
                Spacer(Modifier.height(6.dp))
                Text(if (online) "手机和电视连入同一局域网，\n用手机相机扫描右侧二维码。" else "电视联网后，请重新打开此窗口。", color = KtvTheme.TextMuted, fontSize = 16.sp, lineHeight = 23.sp)
                if (online) {
                    Spacer(Modifier.height(18.dp))
                    Text("也可在手机浏览器输入", color = KtvTheme.TextMuted, fontSize = 13.sp)
                    Text(url, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(21.dp))
                CinemaAction("返回电视点歌", Modifier.focusRequester(close), true, action = dismiss)
            }
            if (online) {
                Spacer(Modifier.width(16.dp))
                Box(Modifier.size(248.dp).background(Color.White, RoundedCornerShape(12.dp)).padding(9.dp),
                    contentAlignment = Alignment.Center) {
                    if (code != null) Image(code.asImageBitmap(), "手机点歌二维码", Modifier.fillMaxSize(),
                        filterQuality = androidx.compose.ui.graphics.FilterQuality.None)
                    else Text("请使用左侧地址", color = Color.Black)
                }
            }
        }
    }
}

@Composable
private fun dspFocus(value: Float, change: (Float) -> Unit, commit: () -> Unit): Modifier {
    var focused by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf(false) }
    return Modifier.border(2.dp, if (focused) Color.White else Color.Transparent, RoundedCornerShape(8.dp))
        .onFocusChanged {
            focused = it.hasFocus
            if (!focused && pending) { pending = false; commit() }
        }
        .onPreviewKeyEvent {
            val delta = when (it.key) {
                Key.DirectionLeft -> -.05f
                Key.DirectionRight -> .05f
                else -> return@onPreviewKeyEvent false
            }
            if (it.type == KeyEventType.KeyDown) {
                change((value + delta).coerceIn(0f, 1f))
                pending = true
            } else if (pending) {
                pending = false
                commit()
            }
            true
        }
}

@Composable
fun KtvDspTuningDialog(
    onDismiss: () -> Unit
) {
    val dspSettings by KtvPlayerManager.dspSettings.collectAsState()
    var cutDepth by remember(dspSettings) { mutableStateOf(dspSettings.vocalCutDepth) }
    var bassBoost by remember(dspSettings) { mutableStateOf(dspSettings.bassBoost) }
    var gainBoost by remember(dspSettings) { mutableStateOf(dspSettings.gainBoost) }
    var channelMode by remember(dspSettings) { mutableStateOf(dspSettings.channelMode) }
    val initialChannel = remember { FocusRequester() }
    val startChannel = remember { channelMode.coerceIn(0, 2) }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CinemaViewport {
        LaunchedEffect(Unit) { initialChannel.requestFocus() }
        Box(
            modifier = Modifier
                .width(580.dp)
                .background(Color(0xFF19191C), RoundedCornerShape(16.dp))
                .border(1.5.dp, KtvTheme.Accent.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                .padding(24.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Title Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🎛", fontSize = 22.sp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "消音伴奏调音台",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    // One-Click Reset Button
                    TvFocusableItem(
                        onClick = {
                            KtvPlayerManager.resetDspSettingsToDefault()
                        }
                    ) { isFocused ->
                        Box(
                            modifier = Modifier
                                .background(
                                    if (isFocused) Color(0xFFEF4444) else Color(0xFF242427),
                                    RoundedCornerShape(8.dp)
                                )
                                .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("恢复最佳默认", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Channel Mode Row
                Text("声道伴奏模式", fontSize = 13.sp, color = KtvTheme.TextMuted, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val modes = listOf("智能立体声消音", "左声道伴奏", "右声道伴奏")
                    modes.forEachIndexed { index, modeName ->
                        TvFocusableItem(
                            onClick = {
                                channelMode = index
                                KtvPlayerManager.updateDspSettings(
                                    dspSettings.copy(channelMode = index)
                                )
                            },
                            modifier = Modifier.weight(1f).then(if (index == startChannel) Modifier.focusRequester(initialChannel) else Modifier)
                        ) { isFocused ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (channelMode == index) KtvTheme.Accent else Color(0xFF242427),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = modeName,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (channelMode == index) Color.Black else Color.White
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Slider 1: 消音深度
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("人声消减深度", fontSize = 14.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("${(cutDepth * 100).toInt()}%", fontSize = 14.sp, color = KtvTheme.Accent, fontWeight = FontWeight.Bold)
                }
                Slider(
                    modifier = dspFocus(cutDepth, { cutDepth = it }) {
                        KtvPlayerManager.updateDspSettings(dspSettings.copy(vocalCutDepth = cutDepth))
                    },
                    value = cutDepth,
                    onValueChange = {
                        cutDepth = it
                    },
                    onValueChangeFinished = {
                        KtvPlayerManager.updateDspSettings(
                            dspSettings.copy(vocalCutDepth = cutDepth)
                        )
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = KtvTheme.Accent,
                        activeTrackColor = KtvTheme.Accent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                    )
                )

                // Slider 2: 低音丰满度
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("伴奏低音丰满度", fontSize = 14.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("${(bassBoost * 100).toInt()}%", fontSize = 14.sp, color = KtvTheme.Accent, fontWeight = FontWeight.Bold)
                }
                Slider(
                    modifier = dspFocus(bassBoost, { bassBoost = it }) {
                        KtvPlayerManager.updateDspSettings(dspSettings.copy(bassBoost = bassBoost))
                    },
                    value = bassBoost,
                    onValueChange = {
                        bassBoost = it
                    },
                    onValueChangeFinished = {
                        KtvPlayerManager.updateDspSettings(
                            dspSettings.copy(bassBoost = bassBoost)
                        )
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = KtvTheme.Accent,
                        activeTrackColor = KtvTheme.Accent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                    )
                )

                // Slider 3: 伴奏音量补偿
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("伴奏音量增益补偿", fontSize = 14.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("${(gainBoost * 100).toInt()}%", fontSize = 14.sp, color = KtvTheme.Accent, fontWeight = FontWeight.Bold)
                }
                Slider(
                    modifier = dspFocus(gainBoost, { gainBoost = it }) {
                        KtvPlayerManager.updateDspSettings(dspSettings.copy(gainBoost = gainBoost))
                    },
                    value = gainBoost,
                    onValueChange = {
                        gainBoost = it
                    },
                    onValueChangeFinished = {
                        KtvPlayerManager.updateDspSettings(
                            dspSettings.copy(gainBoost = gainBoost)
                        )
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = KtvTheme.Accent,
                        activeTrackColor = KtvTheme.Accent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                    )
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Close Button
                TvFocusableItem(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End)
                ) { isFocused ->
                    Box(
                        modifier = Modifier
                            .background(if (isFocused) KtvTheme.Accent else Color(0xFF242427), RoundedCornerShape(8.dp))
                            .padding(horizontal = 24.dp, vertical = 8.dp)
                    ) {
                        Text("完成", color = if (isFocused) Color.Black else Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    }
}

@Composable
fun TopBar(
    selectedSize: Int,
    onSearchClick: () -> Unit,
    onQueueClick: () -> Unit,
    onQrClick: () -> Unit,
    onVocalClick: () -> Unit,
    onSkipClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    isVocalEliminated: Boolean,
    isPlaying: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf(12,24,32,19,10).forEach {
                Box(Modifier.size(4.dp,it.dp).background(Color(0xFFFF2436), CircleShape))
            }
            Text("酷唱 KTV", Modifier.padding(start = 8.dp), fontWeight = FontWeight.Black, fontSize = 23.sp, color = Color.White)
        }

        // Action Buttons Row (6 Essential Buttons, fits comfortably with ample margin)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TopBarButton(label = "搜索", onClick = onSearchClick)
            TopBarButton(
                label = "已点 ($selectedSize)",
                isHighlighted = selectedSize > 0,
                onClick = onQueueClick
            )
            TopBarButton(label = "扫码点歌", onClick = onQrClick)
            TopBarButton(
                label = if (isVocalEliminated) "伴奏" else "原唱",
                isHighlighted = isVocalEliminated,
                onClick = onVocalClick
            )
            TopBarButton(label = "切歌", onClick = onSkipClick)
            TopBarButton(
                label = if (isPlaying) "暂停" else "播放",
                onClick = onPlayPauseClick
            )
        }
    }
}

@Composable
fun TopBarButton(
    label: String,
    isHighlighted: Boolean = false,
    onClick: () -> Unit
) {
    TvFocusableItem(onClick) { focused ->
        Text(label, color = if (focused) Color.Black else if (isHighlighted) KtvTheme.Accent else Color.White,
            fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1,
            modifier = Modifier.background(if (focused) Color.White else Color.Black.copy(alpha=.32f))
                .padding(horizontal = 13.dp, vertical = 8.dp))
    }
}

@Composable
private fun CinemaAction(label: String, modifier: Modifier = Modifier, primary: Boolean = false, expand: Boolean = false, action: () -> Unit) {
    TvFocusableItem(action, modifier) { focused ->
        val bg = when {
            focused -> Color.White
            primary -> Color(0xFFD5091C)
            else -> Color(0xFF252527)
        }
        Box(Modifier.then(if (expand) Modifier.fillMaxWidth() else Modifier)
            .height(46.dp).background(bg).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
            Text(label, color = if (focused) Color.Black else Color.White, fontWeight = FontWeight.Bold,
                fontSize = 17.sp, maxLines = 1)
        }
    }
}

@Composable
fun PlaybackPreviewCard(
    currentPlaying: PlayableItem?,
    isPlaying: Boolean,
    playlist: List<PlayableItem>,
    onExpandClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val player = KtvPlayerManager.getPlayer()

    TvFocusableItem(
        onClick = onExpandClick,
        modifier = modifier
    ) { isFocused ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF151516), RoundedCornerShape(8.dp))
        ) {
            if (currentPlaying != null && player != null) {
                // Live ExoPlayer Surface View
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
                            isFocusableInTouchMode = false
                            isFocusable = false
                            useController = false
                            setPlayer(player)
                        }
                    },
                    update = { view ->
                        if (view.player != player) {
                            view.player = player
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Overlay gradient for text legibility
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                            )
                        )
                )

                // Current song info at bottom left
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (currentPlaying is PlayableItem.Mv) "MV 播放中" else "原唱音频",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = KtvTheme.Accent,
                            modifier = Modifier
                                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = currentPlaying.title,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = currentPlaying.artist,
                        fontSize = 14.sp,
                        color = KtvTheme.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                // Expand button indicator at top right
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("⛶ 全屏", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                // Empty state when no song is playing
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .background(Color(0xFF242427), CircleShape)
                            .border(2.dp, Color(0xFF414144), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("🎵", fontSize = 34.sp)
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "当前暂无歌曲正在播放",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "点击右侧板块或顶部【搜索】快速点歌",
                        fontSize = 13.sp,
                        color = KtvTheme.TextMuted,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SongsListGrid(
    title: String,
    songs: List<SongItem>,
    pending: Boolean = false,
    totalCount: Int = songs.size,
    hasMore: Boolean = false,
    isLoadingMore: Boolean = false,
    onLoadMore: (() -> Unit)? = null,
    onSelect: (SongItem) -> Unit,
    onBack: () -> Unit
) {
    val favorites by KtvPlayerManager.favorites.collectAsState()

    val backFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { withFrameNanos { }; backFocus.requestFocus() }
    Column(modifier = Modifier.fillMaxSize()) {
        // Header Row with Back Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TvFocusableItem(onClick = onBack, modifier = Modifier.focusRequester(backFocus)) { _ ->
                    Box(
                        modifier = Modifier
                            .background(Color(0xFF242427), RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("← 返回", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = title,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = KtvTheme.TextMain
                )
            }

            Text(
                text = if (pending) "加载中…" else if (totalCount > songs.size) "已加载 ${songs.size} / 共 $totalCount 首" else "共 ${songs.size} 首歌曲",
                fontSize = 13.sp,
                color = KtvTheme.TextMuted
            )
        }

        if (songs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF19191C).copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🎵", fontSize = 48.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(if (pending) "正在加载歌曲…" else "暂无歌曲数据", color = KtvTheme.TextMuted, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    if (!pending) Text("去搜索或分类中发现更多精彩歌曲吧", color = KtvTheme.TextMuted.copy(alpha = 0.7f), fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(songs) { index, song ->
                    val isFav = favorites.any { it.sameRecording(song) }

                    TvFocusableItem(
                        onClick = { onSelect(song) },
                        modifier = Modifier.fillMaxWidth()
                    ) { isFocused ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isFocused) Color(0xFF242427) else Color(0xFF19191C))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Rank / Index Badge
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .background(
                                        when (index) {
                                            0 -> Color(0xFFFFD700)
                                            1 -> Color(0xFFC0C0C0)
                                            2 -> Color(0xFFCD7F32)
                                            else -> Color(0xFF242427)
                                        },
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (index < 3) Color.Black else Color.White
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            // Song Title & Artist
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = song.artist,
                                    fontSize = 13.sp,
                                    color = KtvTheme.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            // Action Buttons: Favorite Heart + 点歌 (Strictly uniform 28dp height)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Favorite Heart Button (34x28dp)
                                TvFocusableItem(
                                    onClick = { KtvPlayerManager.toggleFavorite(song) },
                                    modifier = Modifier.size(width = 34.dp, height = 28.dp)
                                ) { _ ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                if (isFav) Color(0xFFFF3849).copy(alpha = 0.18f) else Color(0xFF242427),
                                                RoundedCornerShape(6.dp)
                                            )
                                            .border(
                                                1.dp,
                                                if (isFav) Color(0xFFFF3849).copy(alpha = 0.6f) else KtvTheme.CardBorder,
                                                RoundedCornerShape(6.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        FavoriteHeartIcon(isFav = isFav, size = 15.dp)
                                    }
                                }

                                // Add to Queue Badge
                                Box(
                                    modifier = Modifier
                                        .height(28.dp)
                                        .background(KtvTheme.Accent.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                        .border(1.dp, KtvTheme.Accent.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("+ 点歌", color = KtvTheme.Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Load More Button spanning across 2 columns
                if (hasMore && onLoadMore != null) {
                    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(2) }) {
                        TvFocusableItem(
                            onClick = onLoadMore,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp)
                        ) { isFocused ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .background(
                                        if (isFocused) KtvTheme.Accent else Color(0xFF242427),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .border(1.dp, KtvTheme.Accent.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isLoadingMore) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("⏳", fontSize = 14.sp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("正在加载更多歌曲...", color = if (isFocused) Color.Black else Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("⬇️", fontSize = 14.sp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("点击加载更多歌曲 (已加载 ${songs.size} / 共 $totalCount 首)", color = if (isFocused) Color.Black else Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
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
fun CategorySelectionGrid(
    onSelect: (String) -> Unit,
    onBack: () -> Unit
) {
    val categoryFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { withFrameNanos { }; categoryFocus.requestFocus() }
    val categories = listOf("国语流行", "经典粤语", "欧美金曲", "民谣摇滚", "抖音热歌", "影视原声")
    val colors = listOf(0xFF681D27, 0xFF482533, 0xFF343544, 0xFF533427, 0xFF75202E, 0xFF393046)

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TvFocusableItem(onClick = onBack) { _ ->
                Box(
                    modifier = Modifier
                        .background(Color(0xFF242427), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("← 返回首页", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Text("分类点歌", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = KtvTheme.TextMain)
        }

        repeat(2) { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(3) { column ->
                    val index = row * 3 + column
                    val name = categories[index]
                    TvFocusableItem(
                        onClick = { onSelect(name) },
                        modifier = Modifier.weight(1f).height(120.dp).then(if (index == 0) Modifier.focusRequester(categoryFocus) else Modifier)
                    ) { isFocused ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Brush.horizontalGradient(listOf(Color(colors[index]), KtvTheme.SurfaceDark)), RoundedCornerShape(8.dp))
                                .padding(18.dp)
                        ) {
                            Text(name, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, modifier = Modifier.align(Alignment.CenterStart))
                            Text("0${index + 1}", color = Color.White.copy(alpha = .35f), fontWeight = FontWeight.Black, fontSize = 40.sp, modifier = Modifier.align(Alignment.CenterEnd).scale(if (isFocused) 1.2f else 1.0f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SearchContent(
    keyword: String,
    onKeywordChange: (String) -> Unit,
    searchMode: String, // "song" or "singer"
    onSearchModeChange: (String) -> Unit,
    onExecuteSearch: () -> Unit,
    songs: List<SongItem>,
    singers: List<SingerItem>,
    onSelectSong: (SongItem) -> Unit,
    onSelectSinger: (SingerItem) -> Unit,
    onBack: () -> Unit
) {
    val keyboardFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { keyboardFocus.requestFocus() }
    val letters = ('A'..'Z').map { it.toString() }
    val favorites by KtvPlayerManager.favorites.collectAsState()

    Row(modifier = Modifier.fillMaxSize()) {
        // Left Column: A-Z Keyboard Panel (width 260dp)
        Column(
            modifier = Modifier
                .width(260.dp)
                .fillMaxHeight()
                .background(Color(0xFF19191C), RoundedCornerShape(8.dp))
                .border(1.dp, KtvTheme.CardBorder, RoundedCornerShape(8.dp))
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "拼音首字母键盘",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = KtvTheme.Accent
                )
                TvFocusableItem(onClick = onBack) { _ ->
                    Text("← 首页", color = KtvTheme.TextMuted, fontSize = 12.sp)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Letter Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f).focusRequester(keyboardFocus)
            ) {
                items(letters) { letter ->
                    TvFocusableItem(
                        onClick = {
                            onKeywordChange(keyword + letter)
                        },
                        modifier = Modifier.height(36.dp)
                    ) { isFocused ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(if (isFocused) KtvTheme.Accent else Color(0xFF242427), RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = letter,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isFocused) Color.Black else Color.White
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Action Buttons: 退格, 清空, 搜索
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TvFocusableItem(
                    onClick = {
                        if (keyword.isNotEmpty()) {
                            onKeywordChange(keyword.dropLast(1))
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                ) { _ ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFFEF4444), RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("⌫ 退格", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                TvFocusableItem(
                    onClick = {
                        onKeywordChange("")
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                ) { _ ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF475569), RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("清空", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                TvFocusableItem(
                    onClick = onExecuteSearch,
                    modifier = Modifier
                        .weight(1.2f)
                        .height(38.dp)
                ) { isFocused ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(if (isFocused) KtvTheme.Accent else Color(0xFFA91526), RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("搜索", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        // Right Column: Search Results
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            // Search Input Header & Mode Toggle with Interactive BasicTextField
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF19191C), RoundedCornerShape(8.dp))
                    .border(1.dp, KtvTheme.CardBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Text("🔍", fontSize = 16.sp, modifier = Modifier.padding(end = 8.dp))
                    BasicTextField(
                        value = keyword,
                        onValueChange = onKeywordChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        cursorBrush = SolidColor(KtvTheme.Accent),
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(
                            onSearch = { onExecuteSearch() }
                        ),
                        decorationBox = { innerTextField ->
                            if (keyword.isEmpty()) {
                                Text(
                                    text = "搜索歌曲 / 歌手...",
                                    fontSize = 15.sp,
                                    color = KtvTheme.TextMuted
                                )
                            }
                            innerTextField()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Mode Toggle: 搜歌曲 vs 搜歌手
                    TvFocusableItem(
                        onClick = { onSearchModeChange("song") }
                    ) { isFocused ->
                        Box(
                            modifier = Modifier
                                .background(
                                    if (searchMode == "song") KtvTheme.Accent else Color(0xFF242427),
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "搜歌曲",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (searchMode == "song") Color.Black else Color.White
                            )
                        }
                    }

                    TvFocusableItem(
                        onClick = { onSearchModeChange("singer") }
                    ) { isFocused ->
                        Box(
                            modifier = Modifier
                                .background(
                                    if (searchMode == "singer") KtvTheme.Accent else Color(0xFF242427),
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "搜歌手",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (searchMode == "singer") Color.Black else Color.White
                            )
                        }
                    }

                    TvFocusableItem(
                        onClick = onExecuteSearch
                    ) { isFocused ->
                        Box(
                            modifier = Modifier
                                .background(Color(0xFFA91526), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("开始搜索", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Results List
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (searchMode == "song") {
                    if (songs.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (keyword.isEmpty()) "输入歌名或拼音缩写开始点歌" else "未搜索到相关歌曲",
                                color = KtvTheme.TextMuted,
                                fontSize = 15.sp
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(songs) { song ->
                                val isFav = favorites.any { it.sameRecording(song) }

                                TvFocusableItem(
                                    onClick = { onSelectSong(song) },
                                    modifier = Modifier.fillMaxWidth()
                                ) { isFocused ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (isFocused) Color(0xFF242427) else Color(0xFF19191C))
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = song.title,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = song.artist,
                                                fontSize = 12.sp,
                                                color = KtvTheme.TextMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(top = 2.dp)
                                            )
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            TvFocusableItem(
                                                onClick = { KtvPlayerManager.toggleFavorite(song) },
                                                modifier = Modifier.size(width = 34.dp, height = 28.dp)
                                            ) { _ ->
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(
                                                            if (isFav) Color(0xFFFF3849).copy(alpha = 0.18f) else Color(0xFF242427),
                                                            RoundedCornerShape(6.dp)
                                                        )
                                                        .border(
                                                            1.dp,
                                                            if (isFav) Color(0xFFFF3849).copy(alpha = 0.6f) else KtvTheme.CardBorder,
                                                            RoundedCornerShape(6.dp)
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    FavoriteHeartIcon(isFav = isFav, size = 15.dp)
                                                }
                                            }

                                            Box(
                                                modifier = Modifier
                                                    .height(28.dp)
                                                    .background(KtvTheme.Accent.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                                    .border(1.dp, KtvTheme.Accent.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("+ 点歌", color = KtvTheme.Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Singer Search Results
                    if (singers.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (keyword.isEmpty()) "输入歌手姓名或拼音缩写开始点歌" else "未搜索到相关歌手",
                                color = KtvTheme.TextMuted,
                                fontSize = 15.sp
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(singers) { singer ->
                                TvFocusableItem(
                                    onClick = { onSelectSinger(singer) },
                                    modifier = Modifier.fillMaxWidth()
                                ) { _ ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Color(0xFF19191C), RoundedCornerShape(8.dp))
                                            .padding(14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        if (singer.imgUrl.isNotEmpty()) {
                                            AsyncImage(
                                                model = singer.imgUrl,
                                                contentDescription = singer.singerName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(64.dp)
                                                    .clip(CircleShape)
                                                    .border(1.5.dp, KtvTheme.Accent.copy(alpha = 0.6f), CircleShape)
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .size(64.dp)
                                                    .background(
                                                        Brush.linearGradient(
                                                            colors = listOf(Color(0xFFB91D32), Color(0xFF751424))
                                                        ),
                                                        CircleShape
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("👤", fontSize = 28.sp)
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = singer.singerName,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = KtvTheme.TextMain,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (singer.songCount > 0) "共 ${singer.songCount} 首曲目" else "点击查看曲库",
                                            fontSize = 12.sp,
                                            color = if (singer.songCount > 0) KtvTheme.Accent else KtvTheme.TextMuted,
                                            fontWeight = if (singer.songCount > 0) FontWeight.Bold else FontWeight.Normal,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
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
fun PlaylistQueueContent(
    list: List<PlayableItem>,
    currentPlaying: PlayableItem?,
    onBack: () -> Unit,
    onGoSearch: () -> Unit
) {
    val favorites by KtvPlayerManager.favorites.collectAsState()
    val isVocalEliminated by KtvPlayerManager.isVocalEliminated.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        // Header Row with Back Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TvFocusableItem(onClick = onBack) { _ ->
                    Box(
                        modifier = Modifier
                            .background(Color(0xFF242427), RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("← 返回首页", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = "已点点播队列 (${list.size} 首待播)",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = KtvTheme.TextMain
                )
            }

            TvFocusableItem(onClick = onGoSearch) { _ ->
                Box(
                    modifier = Modifier
                        .background(KtvTheme.AccentGradient, RoundedCornerShape(8.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text("+ 继续点歌", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        
        // Currently Playing Hero Card
        if (currentPlaying != null) {
            val isCurrentFav = favorites.any { it.sameRecording(currentPlaying.asSong()) }

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF242427)),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .border(1.5.dp, KtvTheme.Accent.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(KtvTheme.Accent, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("▶", color = Color.Black, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("正在播放", fontSize = 12.sp, color = KtvTheme.Accent, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isVocalEliminated) "【伴奏模式】" else "【原唱模式】",
                                    fontSize = 11.sp,
                                    color = if (isVocalEliminated) Color(0xFFC31627) else Color(0xFF10B981),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "${currentPlaying.title} - ${currentPlaying.artist}",
                                fontSize = 17.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Actions for currently playing song
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TopBarButton(
                            label = if (isCurrentFav) "已收藏" else "收藏",
                            isHighlighted = isCurrentFav,
                            onClick = { KtvPlayerManager.toggleCurrentFavorite() }
                        )
                        TopBarButton(
                            label = if (isVocalEliminated) "切回原唱" else "切至伴奏",
                            isHighlighted = isVocalEliminated,
                            onClick = { KtvPlayerManager.setVocalElimination(!isVocalEliminated) }
                        )
                        TopBarButton(
                            label = "切歌",
                            onClick = { KtvPlayerManager.skipCurrent() }
                        )
                    }
                }
            }
        }

        // Upcoming Queue List
        if (list.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF19191C).copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🎵", fontSize = 48.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("待播队列为空，快去点首歌吧！", color = KtvTheme.TextMuted, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(1),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(list) { index, item ->
                    val songItem = item.asSong()
                    val isFav = favorites.any { it.sameRecording(songItem) }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF19191C), RoundedCornerShape(10.dp))
                            .border(1.dp, KtvTheme.CardBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Order index badge
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .background(Color(0xFF242427), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("${index + 1}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = KtvTheme.Accent)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = item.title,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.artist,
                                        fontSize = 13.sp,
                                        color = KtvTheme.TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // 3 Powerful Actions: 置顶, 立即播, 删除
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // 收藏 toggle (34x28dp)
                                TvFocusableItem(
                                    onClick = { KtvPlayerManager.toggleFavorite(songItem) },
                                    modifier = Modifier.size(width = 34.dp, height = 28.dp)
                                ) { _ ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                if (isFav) Color(0xFFFF3849).copy(alpha = 0.18f) else Color(0xFF242427),
                                                RoundedCornerShape(6.dp)
                                            )
                                            .border(
                                                1.dp,
                                                if (isFav) Color(0xFFFF3849).copy(alpha = 0.6f) else KtvTheme.CardBorder,
                                                RoundedCornerShape(6.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        FavoriteHeartIcon(isFav = isFav, size = 15.dp)
                                    }
                                }

                                if (index > 0) {
                                    TvFocusableItem(onClick = { KtvPlayerManager.moveToTop(index) }) { isFocused ->
                                        Box(
                                            modifier = Modifier
                                                .background(if (isFocused) KtvTheme.Accent else Color(0xFF242427), RoundedCornerShape(8.dp))
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text("置顶", color = if (isFocused) Color.Black else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                TvFocusableItem(onClick = { KtvPlayerManager.playNow(index) }) { isFocused ->
                                    Box(
                                        modifier = Modifier
                                            .background(if (isFocused) KtvTheme.Accent else Color(0xFFA91526), RoundedCornerShape(8.dp))
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                        Text("▶ 立即播", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                TvFocusableItem(onClick = { KtvPlayerManager.removeAt(index) }) { isFocused ->
                                    Box(
                                        modifier = Modifier
                                            .background(if (isFocused) Color(0xFFDC2626) else Color(0xFFEF4444).copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text("删除", color = if (isFocused) Color.White else Color(0xFFF87171), fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
fun VideoPlayerOverlay(
    item: PlayableItem,
    onCloseFullscreen: () -> Unit
) {
    val player = KtvPlayerManager.getPlayer()
    val isPlaying by KtvPlayerManager.isPlaying.collectAsState()
    val isVocalEliminated by KtvPlayerManager.isVocalEliminated.collectAsState()
    val musicVolume by KtvPlayerManager.musicVolume.collectAsState()
    val favorites by KtvPlayerManager.favorites.collectAsState()

    val isCurrentFav = favorites.any { it.sameRecording(item.asSong()) }


    var currentPositionMs by remember { mutableStateOf(0L) }
    var totalDurationMs by remember { mutableStateOf(0L) }

    LaunchedEffect(player, item) {
        while (true) {
            player?.let { p ->
                currentPositionMs = p.currentPosition.coerceAtLeast(0L)
                totalDurationMs = p.duration.coerceAtLeast(0L)
            }
            delay(500)
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        // Player Surface View
        if (player != null) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
                        isFocusableInTouchMode = false
                        isFocusable = false
                        setPlayer(player)
                    }
                },
                update = { view ->
                    if (view.player != player) {
                        view.player = player
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Vinyl Disc animation for Audio songs
        if (item is PlayableItem.Song) {
            val infiniteTransition = rememberInfiniteTransition()
            val angle by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 12000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                )
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF42141A), Color(0xFF09090A))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 40.dp)
                ) {
                    // Rotating Vinyl Disc
                    Box(
                        modifier = Modifier
                            .size(200.dp)
                            .rotate(if (isPlaying) angle else 0f)
                            .background(Color(0xFF1E1E1E), CircleShape)
                            .border(6.dp, Color(0xFF333333), CircleShape)
                            .border(2.dp, KtvTheme.Accent, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(140.dp)
                                .border(1.dp, Color.White.copy(alpha = 0.1f), CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .size(100.dp)
                                .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .background(KtvTheme.AccentGradient, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("🎵", fontSize = 28.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = if (isVocalEliminated) "正在伴奏模式..." else "正在原唱播放...",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = KtvTheme.Accent
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = item.title,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.artist,
                        fontSize = 18.sp,
                        color = KtvTheme.TextMuted,
                        modifier = Modifier.padding(top = 4.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        fun seek(ms: Long) {
            val p = player ?: return
            if (!p.isCurrentMediaItemSeekable || p.duration <= 0L) return
            val target = ms.coerceIn(0L, p.duration)
            currentPositionMs = target
            p.seekTo(target)
        }
        key(item) {
            FullscreenRemote(
                title = item.title, artist = item.artist, playing = isPlaying,
                favorite = isCurrentFav, vocal = isVocalEliminated, volume = musicVolume,
                position = currentPositionMs, duration = totalDurationMs,
                onCommand = { action ->
                    when (action) {
                        Transport.TOGGLE -> KtvPlayerManager.togglePlayPause()
                        Transport.PLAY -> KtvPlayerManager.setPlaybackEnabled(true)
                        Transport.PAUSE -> KtvPlayerManager.setPlaybackEnabled(false)
                        Transport.NEXT -> KtvPlayerManager.skipCurrent()
                        Transport.FAVORITE -> KtvPlayerManager.toggleCurrentFavorite()
                        Transport.VOCAL -> KtvPlayerManager.setVocalElimination(!isVocalEliminated)
                        Transport.REWIND -> seek(currentPositionMs - 10000)
                        Transport.FORWARD -> seek(currentPositionMs + 10000)
                    }
                },
                onSeek = ::seek, onVolume = KtvPlayerManager::setVolume, close = onCloseFullscreen
            )
        }
    }
}
