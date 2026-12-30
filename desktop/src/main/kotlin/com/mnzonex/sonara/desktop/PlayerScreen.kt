package com.mnzonex.sonara.desktop

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.mnzonex.sonara.domain.model.Track
import com.mnzonex.sonara.feature.player.lyrics.Lrc
import com.mnzonex.sonara.feature.player.lyrics.Lyrics
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URI
import java.util.LinkedHashMap
import javax.imageio.ImageIO
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Violet = Color(0xFFB794FF)
private val Soft = Color(0xFFABA6C8)

private object ArtworkCache {
    private const val MAX_BYTES = 32L * 1024L * 1024L
    private val entries = LinkedHashMap<String, ImageBitmap>(32, 0.75f, true)
    private var bytes = 0L

    @Synchronized fun get(key: String): ImageBitmap? = entries[key]

    @Synchronized fun put(key: String, image: ImageBitmap) {
        entries.remove(key)?.let { bytes -= it.width.toLong() * it.height * 4L }
        entries[key] = image
        bytes += image.width.toLong() * image.height * 4L
        val iterator = entries.entries.iterator()
        while (bytes > MAX_BYTES && iterator.hasNext()) {
            val removed = iterator.next().value
            bytes -= removed.width.toLong() * removed.height * 4L
            iterator.remove()
        }
    }
}

private fun readArtworkBytes(input: java.io.InputStream, limit: Int = 8 * 1024 * 1024): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    var total = 0
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        total += count
        require(total <= limit) { "Artwork image is larger than the 8 MB safety limit." }
        output.write(buffer, 0, count)
    }
    return output.toByteArray()
}

internal fun decodeArtwork(bytes: ByteArray, maxSide: Int = 384): ImageBitmap? {
    // Let ImageIO decode large JPEG/PNG covers with source subsampling. This avoids allocating
    // the full-resolution bitmap before shrinking it to the 384px maximum cache size.
    var rejectedOversize = false
    val sampled = runCatching {
        val input = ImageIO.createImageInputStream(ByteArrayInputStream(bytes)) ?: return@runCatching null
        input.use { imageInput ->
            val readers = ImageIO.getImageReaders(imageInput)
            if (!readers.hasNext()) return@use null
            val reader = readers.next()
            try {
                reader.input = imageInput
                val sourceWidth = reader.getWidth(0)
                val sourceHeight = reader.getHeight(0)
                if (sourceWidth <= 0 || sourceHeight <= 0) return@use null
                if (sourceWidth > 8_192 || sourceHeight > 8_192) {
                    rejectedOversize = true
                    return@use null
                }
                val sample = maxOf(1, (maxOf(sourceWidth, sourceHeight) + maxSide - 1) / maxSide)
                val parameters = reader.defaultReadParam
                parameters.setSourceSubsampling(sample, sample, 0, 0)
                reader.read(0, parameters)
            } finally {
                reader.dispose()
            }
        }
    }.getOrNull()

    if (rejectedOversize) return null
    if (sampled != null) {
        if (sampled.width <= 0 || sampled.height <= 0 || sampled.width > 8_192 || sampled.height > 8_192) {
            sampled.flush()
            return null
        }
        // Direct conversion; re-encoding every cover to PNG was slow.
        return sampled.toComposeImageBitmap().also { sampled.flush() }
    }

    // Keep a decoder fallback for WebP/other formats not provided by the JDK ImageIO readers.
    return runCatching {
        org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap()
    }.getOrNull()
}

/** The same cover in the largest size its server offers, for the big player views. */
private fun highResUrl(url: String): String = url
    .replace(Regex("=w\\d+-h\\d+"), "=w1200-h1200")
    .replace(Regex("=s\\d+"), "=s1200")
    .replace(Regex("/(hq|mq|sd)default\\.jpg.*"), "/maxresdefault.jpg")

/** Reads a cover from the disk cache, or downloads and saves it. */
private fun artworkBytes(full: String): Pair<java.nio.file.Path, ByteArray> {
    val cached = java.nio.file.Files.createDirectories(sonaraData().resolve("artcache"))
        .resolve(java.util.UUID.nameUUIDFromBytes(full.toByteArray()).toString())
    if (java.nio.file.Files.exists(cached)) return cached to java.nio.file.Files.readAllBytes(cached)
    val connection = URI(full).toURL().openConnection()
    connection.setRequestProperty("User-Agent", "Mozilla/5.0")
    connection.connectTimeout = 4_000
    connection.readTimeout = 6_000
    val bytes = connection.getInputStream().use { readArtworkBytes(it) }
    val part = java.nio.file.Files.createTempFile(cached.parent, "part", null)
    java.nio.file.Files.write(part, bytes)
    java.nio.file.Files.move(part, cached, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
    return cached to bytes
}

private fun loadArtwork(full: String, maxSide: Int): ImageBitmap? = runCatching {
    val (file, bytes) = artworkBytes(full)
    decodeArtwork(bytes, maxSide).also { if (it == null) java.nio.file.Files.deleteIfExists(file) }
}.getOrNull()

@Composable
internal fun rememberArtwork(url: String?, highRes: Boolean = false): ImageBitmap? {
    // Large covers are not kept in the memory cache; the disk cache makes reloading them quick.
    var image by remember(url, highRes) { mutableStateOf(if (highRes) null else url?.let { ArtworkCache.get(it) }) }
    LaunchedEffect(url, highRes) {
        if (url.isNullOrBlank() || image != null) return@LaunchedEffect
        image = withContext(Dispatchers.IO) {
            val full = if (url.startsWith("//")) "https:$url" else url
            if (highRes) loadArtwork(highResUrl(full), 1200) ?: loadArtwork(full, 1200)
            else loadArtwork(full, 384)?.also { ArtworkCache.put(url, it) }
        }
    }
    return image
}

@Composable
private fun Glyph(name: String, label: String, tint: Color = Color.White, size: Dp = 22.dp, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(painterResource("$name.xml"), label, Modifier.size(size), tint)
    }
}

@Composable
internal fun ShelfRow(content: @Composable RowScope.() -> Unit) {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Glyph("ph_caret_left", "Scroll left", Soft, 18.dp) { scope.launch { scroll.animateScrollBy(-640f) } }
            Glyph("ph_caret_right", "Scroll right", Soft, 18.dp) { scope.launch { scroll.animateScrollBy(640f) } }
        }
        Row(Modifier.horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(12.dp), content = content)
        HorizontalScrollbar(rememberScrollbarAdapter(scroll), Modifier.fillMaxWidth().padding(top = 6.dp))
    }
}

@Composable
internal fun PlayerScreen(state: DesktopUiState, model: DesktopAppModel, onAdvancedMixer: () -> Unit, onClose: () -> Unit) {
    val track = state.currentTrack ?: return
    var showList by remember { mutableStateOf(true) }
    var tab by remember { mutableStateOf("Up next") }
    val liked = state.favoriteTracks.any { it.id == track.id }
    val related by produceState(emptyList<Track>(), track.id) { value = emptyList(); value = model.radio(track).second }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(track.id, tab) {
        if (tab == "Lyrics") model.ensureLyricsLoaded()
    }
    Box(
        Modifier.fillMaxSize()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) false else when (event.key) {
                    Key.Escape -> { onClose(); true }
                    else -> false
                }
            }
            .focusRequester(focus).focusable()
            .background(Color(0xFF07060E))
            .background(Brush.linearGradient(listOf(Color(0x558B5CF6), Color(0x22EC4899), Color(0x2622D3EE))))
            .clickable(interactionSource = null, indication = null) {}
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val mixerPanelWidth = maxOf(440.dp, minOf(620.dp, maxWidth * 0.46f))
            Row(Modifier.fillMaxSize().padding(28.dp), horizontalArrangement = Arrangement.spacedBy(36.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Glyph("ph_caret_left", "Back", onClick = onClose)
                    Spacer(Modifier.weight(1f))
                    if (!showList) Glyph("ph_caret_left", "Show panel", Violet) { showList = true }
                    TextButton(onClick = model::cycleSleepTimer) { Text(if (state.sleepMinutes == 0) "Sleep timer" else "Sleep ${state.sleepMinutes} min", color = Violet) }
                    TextButton(onClick = onAdvancedMixer) { Text("Advanced mixer", color = Violet) }
                }
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val side = minOf(maxWidth, maxHeight)
                    Box(Modifier.clip(RoundedCornerShape(20.dp)).shine()) { Artwork(track.artworkUri, side * 0.94f, 20.dp, track.title, highRes = true) }
                }
                SpectrumBars(state, model, Modifier.widthIn(max = 560.dp).fillMaxWidth().height(84.dp).padding(top = 12.dp))
                Row(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(track.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(track.artist, color = Soft, fontSize = 14.sp, maxLines = 1)
                    }
                    Glyph(if (liked) "ph_heart_fill" else "ph_heart", "Like", if (liked) Violet else Soft) { model.toggleFavorite(track) }
                    DownloadButton(model, track)
                    Box {
                        var menu by remember { mutableStateOf(false) }
                        Glyph("ph_list_plus", "Add to playlist", Violet) { menu = true }
                        DropdownMenu(menu, { menu = false }) {
                            model.playlistNames().forEach { name ->
                                DropdownMenuItem({ Text(name) }, { model.addToPlaylist(track, name); menu = false })
                            }
                        }
                    }
                }
                SeekBar(state, model::seek, Modifier.widthIn(max = 560.dp).fillMaxWidth())
                Row(Modifier.widthIn(max = 560.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(clock(state.positionMs), color = Soft, fontSize = 11.sp)
                    Text(clock(state.durationMs), color = Soft, fontSize = 11.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    Glyph("ph_shuffle", "Shuffle", if (state.shuffleEnabled) Violet else Soft, onClick = model::toggleShuffle)
                    TransportButtons(state, model)
                    Glyph("ph_repeat", "Repeat", if (state.repeatMode != 0) Violet else Soft, onClick = model::cycleRepeatMode)
                }
            }
            if (showList) Column(
                Modifier.width(if (tab == "Mixer") mixerPanelWidth else 390.dp).fillMaxHeight()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0x12FFFFFF)).padding(if (tab == "Mixer") 16.dp else 18.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Glyph("ph_caret_right", "Hide panel", Soft, 16.dp) { showList = false }
                    listOf("Up next", "Related", "Lyrics", "Mixer").forEach { name ->
                        TextButton(onClick = { tab = name }) {
                            Text(name, color = if (tab == name) Violet else Soft, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                when (tab) {
                    "Up next" -> ReorderList(
                        state.queue, { it.id },
                        { from, to -> val step = if (to > from) 1 else -1
                            var i = from
                            while (i != to) { model.moveInQueue(i, step); i += step } },
                        Modifier.fillMaxSize()
                    ) { item ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .clickable { model.play(item, state.queue) }.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Artwork(item.artworkUri, 46.dp, 8.dp, item.title)
                            Column(Modifier.weight(1f)) {
                                Text(item.title, color = if (item.id == track.id) Violet else Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(item.artist, color = Soft, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }
                    "Lyrics" -> when (val lyrics = state.lyrics) {
                        is Lyrics.Synced -> {
                            val list = rememberLazyListState()
                            val active = Lrc.activeLine(lyrics.lines, state.positionMs)
                            LaunchedEffect(active) {
                                if (active >= 0) list.animateScrollToItem((active - 3).coerceAtLeast(0))
                            }
                            LazyColumn(state = list, modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                itemsIndexed(lyrics.lines) { index, line ->
                                    val activeLine = index == active
                                    val activeSize by animateFloatAsState(
                                        if (activeLine) 22f else 17f,
                                        animationSpec = tween(240),
                                        label = "lyrics-active-size"
                                    )
                                    val animatedWordProgress = ArrayList<Float>(line.words.size)
                                    line.words.forEach { word ->
                                        val target = if (word.end <= word.start) {
                                            if (state.positionMs >= word.start) 1f else 0f
                                        } else {
                                            ((state.positionMs - word.start).toFloat() / (word.end - word.start).toFloat()).coerceIn(0f, 1f)
                                        }
                                        val progress by animateFloatAsState(
                                            target,
                                            animationSpec = tween(90),
                                            label = "lyrics-word-progress"
                                        )
                                        animatedWordProgress += progress
                                    }
                                    val styledLine = buildAnnotatedString {
                                        if (line.words.isEmpty()) {
                                            append(line.text)
                                        } else {
                                            line.words.forEachIndexed { wordIndex, word ->
                                                val progress = animatedWordProgress.getOrElse(wordIndex) { 0f }
                                                val wordColor = when {
                                                    progress >= 0.98f -> Color.White
                                                    progress > 0f -> Color(0xFFB794FF).copy(alpha = 0.62f + progress * 0.38f)
                                                    else -> Soft.copy(alpha = 0.68f)
                                                }
                                                withStyle(SpanStyle(color = wordColor, fontWeight = if (progress > 0f || activeLine) FontWeight.SemiBold else FontWeight.Medium)) {
                                                    append(word.text)
                                                }
                                                if (wordIndex < line.words.lastIndex) append(" ")
                                            }
                                        }
                                    }
                                    Text(
                                        styledLine,
                                        color = if (activeLine) Color.White else Soft,
                                        fontSize = activeSize.sp,
                                        lineHeight = (activeSize * 1.42f).sp,
                                        fontWeight = if (activeLine) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.fillMaxWidth()
                                            .clip(RoundedCornerShape(13.dp))
                                            .background(if (activeLine) Color(0x338B5CF6) else Color.Transparent)
                                            .padding(horizontal = 12.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }
                        is Lyrics.Plain -> Text(lyrics.text, color = Color.White, lineHeight = 24.sp, modifier = Modifier.verticalScroll(rememberScrollState()))
                        is Lyrics.None -> {
                            Column(
                                Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                if (state.lyricsLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(30.dp),
                                        color = Violet,
                                        strokeWidth = 2.5.dp
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    Text("Finding lyrics…", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "Checking YouTube Music and synced lyric sources",
                                        color = Soft,
                                        fontSize = 10.sp,
                                        maxLines = 2
                                    )
                                } else {
                                    Text("No lyrics found for this track.", color = Soft, fontSize = 12.sp)
                                    TextButton(onClick = model::retryLyrics) {
                                        Text("Retry", color = Violet, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                    "Mixer" -> BasicMixerControls(state, model, onAdvancedMixer, Modifier.fillMaxSize())
                    "Related" -> if (related.isEmpty()) Text("No related songs yet.", color = Soft) else LazyColumn(Modifier.fillMaxSize()) {
                        itemsIndexed(related) { _, item ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                    .clickable { model.play(item, related) }.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Artwork(item.artworkUri, 46.dp, 8.dp, item.title)
                                Column {
                                    Text(item.title, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.artist, color = Soft, fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                    else -> Text("Choose a player panel.", color = Soft)
                }
            }
            }
        }
    }
}

@Composable
internal fun TransportButtons(state: DesktopUiState, model: DesktopAppModel) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Glyph("ph_skip_back", "Previous", size = 30.dp, onClick = model::previous)
        Box(Modifier.size(68.dp).clip(CircleShape).background(Violet).clickable(enabled = !state.isPlaybackLoading) { model.togglePlayback() }, contentAlignment = Alignment.Center) {
            if (state.isPlaybackLoading) CircularProgressIndicator(Modifier.size(28.dp), color = Color(0xFF1B0A36), strokeWidth = 2.6.dp)
            else Icon(painterResource(if (state.isPlaying) "ph_pause.xml" else "ph_play.xml"), "Play or pause", Modifier.size(30.dp), Color(0xFF1B0A36))
        }
        Glyph("ph_skip_forward", "Next", size = 30.dp, onClick = model::next)
    }
}

private fun clock(milliseconds: Long): String {
    val seconds = (milliseconds / 1000).coerceAtLeast(0)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}




