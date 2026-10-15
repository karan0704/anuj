package com.karan.anuj.feature.task.notes

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.karan.anuj.core.domain.note.NoteAttachment
import com.karan.anuj.core.domain.note.NoteFileKind
import com.karan.anuj.core.ui.components.ActionLine
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.CardShape
import com.karan.anuj.core.ui.components.PrimaryButton
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.fieldCard
import com.karan.anuj.feature.task.R
import java.io.File
import kotlinx.coroutines.delay

private val Thumb: Dp = 112.dp
private val SwatchSize: Dp = 36.dp
private const val TICK_MILLIS = 200L
private const val SECONDS_PER_MINUTE = 60
private const val RECORDING_BITRATE = 96_000
private const val RECORDING_SAMPLE_RATE = 44_100

/** The pen sizes of the drawing pad, thin to thick. */
private val PenWidths = listOf(3.dp, 8.dp, 18.dp)

/** The pen colours of the drawing pad; the first is the usual ink. */
private val PenColours = listOf(Color(0xFF1F1F1F), Color(0xFFD32F2F), Color(0xFF1976D2), Color(0xFF388E3C), Color(0xFFF57C00))

/** "1:05" for a minute and five seconds. */
private fun clock(millis: Long): String {
    val seconds = (millis / 1_000).toInt()
    return "%d:%02d".format(seconds / SECONDS_PER_MINUTE, seconds % SECONDS_PER_MINUTE)
}

/**
 * What can be added to a note besides words. Taking a photo and picking one
 * hand over to the phone's own camera and gallery; drawing and recording
 * happen in the app.
 */
@Composable
fun AddToNoteSheet(onTakePhoto: () -> Unit, onChoosePhoto: () -> Unit, onDraw: () -> Unit, onRecord: () -> Unit, onDismiss: () -> Unit) {
    AnujBottomSheet(onDismiss = onDismiss, title = stringResource(R.string.notes_add_to)) {
        val pick: (() -> Unit) -> () -> Unit = { action -> { onDismiss(); action() } }
        ActionLine(text = stringResource(R.string.notes_take_photo), icon = Icons.Filled.AddAPhoto, onClick = pick(onTakePhoto))
        ActionLine(text = stringResource(R.string.notes_choose_photo), icon = Icons.Filled.PhotoLibrary, onClick = pick(onChoosePhoto))
        ActionLine(text = stringResource(R.string.notes_drawing), icon = Icons.Filled.Draw, onClick = pick(onDraw))
        ActionLine(text = stringResource(R.string.notes_recording), icon = Icons.Filled.Mic, onClick = pick(onRecord))
    }
}

/**
 * The files of a note, under its title: photos and drawings as a row of
 * pictures, each opened large by a tap, then each recording as a line that
 * plays and pauses, one at a time.
 */
@Composable
fun NoteAttachmentStrip(
    attachments: List<NoteAttachment>,
    pathOf: (String) -> String,
    onOpenPicture: (NoteAttachment) -> Unit,
    onRemove: (NoteAttachment) -> Unit,
) {
    val pictures = attachments.filter { it.kind != NoteFileKind.RECORDING }
    val recordings = attachments.filter { it.kind == NoteFileKind.RECORDING }
    var playing by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(RowGap / 2), modifier = Modifier.padding(vertical = RowGap / 2)) {
        if (pictures.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(RowGap / 2),
                contentPadding = PaddingValues(horizontal = ScreenPadding),
            ) {
                items(pictures, key = { it.id }) { picture ->
                    AsyncImage(
                        model = File(pathOf(picture.fileName)),
                        contentDescription = stringResource(if (picture.kind == NoteFileKind.DRAWING) R.string.notes_drawing else R.string.notes_photo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(Thumb)
                            .clip(CardShape)
                            .background(Color.White)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CardShape)
                            .clickable(role = Role.Image) { onOpenPicture(picture) },
                    )
                }
            }
        }
        recordings.forEach { recording ->
            RecordingLine(
                recording = recording,
                path = pathOf(recording.fileName),
                playing = playing == recording.id,
                onPlay = { playing = if (playing == recording.id) null else recording.id },
                onEnded = { if (playing == recording.id) playing = null },
                onRemove = { onRemove(recording) },
            )
        }
    }
}

/** One recording: play or pause, how far it has played, its length, and a way to take it off the note. */
@Composable
private fun RecordingLine(recording: NoteAttachment, path: String, playing: Boolean, onPlay: () -> Unit, onEnded: () -> Unit, onRemove: () -> Unit) {
    var at by remember { mutableLongStateOf(0L) }
    val length = recording.lengthMillis ?: 0L
    val player = remember(path) { MediaPlayer() }
    var ready by remember(path) { mutableStateOf(false) }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    LaunchedEffect(playing) {
        if (playing) {
            if (!ready) {
                runCatching {
                    player.setDataSource(path)
                    player.prepare()
                    ready = true
                }
                player.setOnCompletionListener {
                    at = 0
                    onEnded()
                }
            }
            if (ready) {
                player.start()
                while (player.isPlaying) {
                    at = player.currentPosition.toLong()
                    delay(TICK_MILLIS)
                }
            }
        } else if (ready && player.isPlaying) {
            player.pause()
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap / 2),
        modifier = Modifier
            .fillMaxWidth()
            .fieldCard()
            .padding(end = RowGap / 2),
    ) {
        IconButton(onClick = onPlay) {
            Icon(
                if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = stringResource(if (playing) R.string.notes_pause else R.string.notes_play),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        LinearProgressIndicator(
            progress = { if (length > 0) (at.toFloat() / length).coerceIn(0f, 1f) else 0f },
            modifier = Modifier.weight(1f),
        )
        Text(clock(if (playing || at > 0) at else length), style = MaterialTheme.typography.labelMedium)
        IconButton(onClick = onRemove) {
            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.notes_remove_file))
        }
    }
}

/** A photo or drawing shown large, with the way to take it off the note and, for a drawing, to draw on it again. */
@Composable
fun PictureView(picture: NoteAttachment, path: String, onRedraw: () -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (picture.kind == NoteFileKind.DRAWING) {
                    IconButton(onClick = onRedraw) { Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.notes_redraw), tint = Color.White) }
                }
                IconButton(onClick = onRemove) { Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.notes_remove_file), tint = Color.White) }
                IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.notes_close_picture), tint = Color.White) }
            }
            AsyncImage(
                model = File(path),
                contentDescription = stringResource(if (picture.kind == NoteFileKind.DRAWING) R.string.notes_drawing else R.string.notes_photo),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * Records the voice into [path] while it is open: the time so far, then
 * Stop to keep the recording or the cross to throw it away. The microphone
 * permission is asked for the first time.
 */
@Composable
fun RecorderSheet(path: String, onDone: (kept: Boolean, lengthMillis: Long) -> Unit) {
    val context = LocalContext.current
    var allowed by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = granted
        if (!granted) onDone(false, 0)
    }
    LaunchedEffect(Unit) { if (!allowed) ask.launch(Manifest.permission.RECORD_AUDIO) }

    var started by remember { mutableLongStateOf(0L) }
    var elapsed by remember { mutableLongStateOf(0L) }
    val recorder = remember { mutableStateOf<MediaRecorder?>(null) }

    /** Stopping too soon after starting makes the recorder throw; such a recording is too short to keep. */
    val finish: (Boolean) -> Unit = { keep ->
        val length = SystemClock.elapsedRealtime() - started
        val stopped = runCatching { recorder.value?.stop() }.isSuccess
        recorder.value?.release()
        recorder.value = null
        onDone(keep && stopped, length)
    }
    DisposableEffect(allowed) {
        if (allowed) {
            val made = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
            val running = runCatching {
                made.setAudioSource(MediaRecorder.AudioSource.MIC)
                made.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                made.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                made.setAudioEncodingBitRate(RECORDING_BITRATE)
                made.setAudioSamplingRate(RECORDING_SAMPLE_RATE)
                made.setOutputFile(path)
                made.prepare()
                made.start()
            }.isSuccess
            if (running) {
                recorder.value = made
                started = SystemClock.elapsedRealtime()
            } else {
                made.release()
                onDone(false, 0)
            }
        }
        onDispose { recorder.value?.let { runCatching { it.stop() }; it.release() } }
    }
    LaunchedEffect(recorder.value) {
        while (recorder.value != null) {
            elapsed = SystemClock.elapsedRealtime() - started
            delay(TICK_MILLIS)
        }
    }

    AnujBottomSheet(onDismiss = { finish(false) }, title = stringResource(R.string.notes_recording)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RowGap), modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error))
            Text(clock(elapsed), style = MaterialTheme.typography.displaySmall, modifier = Modifier.weight(1f))
            IconButton(onClick = { finish(false) }) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.notes_recording_cancel)) }
        }
        PrimaryButton(text = stringResource(R.string.notes_recording_stop), icon = Icons.Filled.Stop, onClick = { finish(true) })
    }
}

/** One line drawn with the pen: its points, colour and width. An eraser line is drawn in the paper's white. */
private class Line(val points: List<Offset>, val colour: Color, val width: Float)

private fun Line.path(): Path = Path().apply {
    points.firstOrNull()?.let { moveTo(it.x, it.y) }
    points.drop(1).forEach { lineTo(it.x, it.y) }
}

/**
 * A page to draw on with a finger, full screen: five ink colours, three pen
 * sizes, an eraser, undo and clear, then Done to keep it. A drawing opened
 * again is shown under the page to draw on.
 *
 * @param under the drawing being drawn on again, or null for a new page
 * @param onDone gets the drawing to keep, or null when it was left with nothing drawn
 */
@Composable
fun DrawingPad(under: String?, onDone: (Bitmap?) -> Unit) {
    val density = LocalDensity.current
    val lines = remember { mutableStateListOf<Line>() }
    var drawing by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var colour by remember { mutableStateOf(PenColours.first()) }
    var width by remember { mutableFloatStateOf(with(density) { PenWidths[1].toPx() }) }
    var erasing by remember { mutableStateOf(false) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val old: ImageBitmap? = remember(under) { under?.let { BitmapFactory.decodeFile(it)?.asImageBitmap() } }
    val penColour = if (erasing) Color.White else colour

    val finish = {
        if (lines.isEmpty() && old == null || size == IntSize.Zero) {
            onDone(null)
        } else {
            onDone(render(size, old, lines))
        }
    }

    Dialog(onDismissRequest = finish, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = RowGap / 2)) {
                IconButton(onClick = { onDone(null) }) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.notes_drawing_cancel)) }
                Text(stringResource(R.string.notes_drawing), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { lines.removeLastOrNull() }, enabled = lines.isNotEmpty()) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = stringResource(R.string.notes_undo))
                }
                IconButton(onClick = { lines.clear() }, enabled = lines.isNotEmpty()) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.notes_drawing_clear))
                }
                IconButton(onClick = finish) { Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.notes_drawing_done)) }
            }
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = RowGap)
                    .clip(CardShape)
                    .background(Color.White)
                    .onSizeChanged { size = it }
                    .pointerInput(penColour, width) {
                        detectDragGestures(
                            onDragStart = { drawing = listOf(it) },
                            onDrag = { change, _ -> drawing = drawing + change.position },
                            onDragEnd = {
                                lines += Line(drawing, penColour, width)
                                drawing = emptyList()
                            },
                            onDragCancel = { drawing = emptyList() },
                        )
                    },
            ) {
                old?.let { drawImage(it, dstOffset = IntOffset.Zero, dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt())) }
                (lines + Line(drawing, penColour, width)).forEach { line ->
                    drawPath(line.path(), line.colour, style = Stroke(width = line.width, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RowGap / 2),
                modifier = Modifier.fillMaxWidth().padding(RowGap).heightIn(min = 48.dp),
            ) {
                PenColours.forEach { ink ->
                    Box(
                        modifier = Modifier
                            .size(SwatchSize)
                            .clip(CircleShape)
                            .background(ink)
                            .border(if (!erasing && ink == colour) 3.dp else 0.dp, MaterialTheme.colorScheme.primary, CircleShape)
                            .clickable(role = Role.RadioButton) {
                                colour = ink
                                erasing = false
                            },
                    )
                }
                Box(modifier = Modifier.weight(1f))
                PenWidths.forEach { pen ->
                    val px = with(density) { pen.toPx() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(SwatchSize)
                            .clip(CircleShape)
                            .border(if (width == px) 2.dp else 0.dp, MaterialTheme.colorScheme.primary, CircleShape)
                            .clickable(role = Role.RadioButton) { width = px },
                    ) {
                        Box(modifier = Modifier.size(pen.coerceAtMost(SwatchSize - 8.dp)).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface))
                    }
                }
                IconButton(onClick = { erasing = !erasing }) {
                    Icon(
                        Icons.Filled.Brush,
                        contentDescription = stringResource(if (erasing) R.string.notes_drawing_pen else R.string.notes_drawing_eraser),
                        tint = if (erasing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** The page as a picture: white paper, the drawing it was opened on, then every line, at the size it was drawn. */
private fun render(size: IntSize, old: ImageBitmap?, lines: List<Line>): Bitmap {
    val bitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    canvas.drawColor(android.graphics.Color.WHITE)
    old?.let { image ->
        val source = android.graphics.Rect(0, 0, image.width, image.height)
        canvas.drawBitmap(image.asAndroidBitmap(), source, android.graphics.Rect(0, 0, size.width, size.height), null)
    }
    lines.forEach { line ->
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = line.colour.toArgb()
            strokeWidth = line.width
            style = android.graphics.Paint.Style.STROKE
            strokeCap = android.graphics.Paint.Cap.ROUND
            strokeJoin = android.graphics.Paint.Join.ROUND
        }
        val path = android.graphics.Path()
        line.points.firstOrNull()?.let { path.moveTo(it.x, it.y) }
        line.points.drop(1).forEach { path.lineTo(it.x, it.y) }
        if (line.points.size == 1) line.points.first().let { path.lineTo(it.x + 0.1f, it.y) }
        canvas.drawPath(path, paint)
    }
    return bitmap
}
