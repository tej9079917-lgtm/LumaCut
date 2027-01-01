package com.example.ui.components

import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.SystemClock
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import coil.compose.AsyncImage
import com.example.media.AutoDuckEvaluator
import com.example.media.ChromaKeyGlEffect
import com.example.media.FontResolver
import com.example.media.MaskGeometryEvaluator
import com.example.media.SelfieCutoutEngine
import com.example.media.StudioCreativeTools
import com.example.model.AspectRatio
import com.example.model.CanvasBackdropMode
import com.example.model.CaptionAnimationPreset
import com.example.model.CaptionClip
import com.example.model.ClipTransform
import com.example.model.ColorAdjustments
import com.example.model.ColorMatrixEngine
import com.example.model.CropRect
import com.example.model.CubeLutParser
import com.example.model.FilterPreset
import com.example.model.FxLayer
import com.example.model.FxShape
import com.example.model.FxType
import com.example.model.KeyframeEvaluator
import com.example.model.MainClip
import com.example.model.MainMediaType
import com.example.model.MaskSettings
import com.example.model.OverlayBlendMode
import com.example.model.OverlayGestureMath
import com.example.model.OverlayLayer
import com.example.model.OverlayType
import com.example.model.PlaybackSyncAction
import com.example.model.PlaybackSyncPlanner
import com.example.model.SafeZoneOverlay
import com.example.model.StudioFont
import com.example.model.TextMotionEvaluator
import com.example.model.TextMotionFrame
import com.example.model.TextMotionPreset
import com.example.model.TimelineDocument
import com.example.model.TitlePreviewSpec
import com.example.model.TransitionType
import com.example.model.TransitionVisualEvaluator
import com.example.model.TransitionVisualState
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnAmber
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.StudioSlate
import com.example.ui.theme.TrackFxViolet
import com.example.viewmodel.SelectedItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@Composable
fun PreviewStage(
    aspectRatio: AspectRatio,
    timeline: TimelineDocument,
    playheadMs: Long,
    isPlaying: Boolean,
    selection: SelectedItem,
    availableFonts: List<StudioFont>,
    snapGuideX: Boolean,
    snapGuideY: Boolean,
    seekNonce: Long = 0L,
    textMotionReplayNonce: Int = 0,
    showScopes: Boolean = false,
    scopeMode: VideoScopeMode = VideoScopeMode.WAVEFORM,
    onToggleScopeMode: (VideoScopeMode) -> Unit = {},
    isSamplingChromaColor: Boolean = false,
    showCropGuide: Boolean = false,
    isDoodleMode: Boolean = false,
    doodleBrush: DoodleBrushState = DoodleBrushState(),
    compareBeforeAfter: Boolean = false,
    useProxiesForPreview: Boolean = true,
    isGeneratingProxy: Boolean = false,
    onToggleProxyPreview: () -> Unit = {},
    onCommitDoodleStroke: (com.example.model.DoodleStroke) -> Unit = {},
    onSampledChromaColor: (Long) -> Unit = {},
    onSelectOverlay: (String) -> Unit,
    onSelectCaption: (String) -> Unit = {},
    onSelectFx: (String) -> Unit = {},
    onUpdateFxRegion: (String, Float, Float, Float?, Float?) -> Unit = { _, _, _, _, _ -> },
    onClearSelection: () -> Unit,
    onBeginOverlayGesture: () -> Unit,
    onTransformOverlay: (String, Float, Float, Float, Float) -> Unit,
    onEndOverlayGesture: () -> Unit,
    onDeleteOverlay: (String) -> Unit,
    onQuickImportVideo: () -> Unit,
    onQuickImportPhoto: () -> Unit,
    previewFilterPreset: FilterPreset? = null,
    previewFxType: FxType? = null,
    previewTransitionType: TransitionType? = null,
    previewTitleSpec: TitlePreviewSpec? = null,
    onVideoClockSample: (clipId: String?, sourcePosMs: Long, isBuffering: Boolean) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Primary ExoPlayer with generous time-prioritized buffer + hardware decoder fallback to eliminate micro-stalls & frame drops
    val videoTrackSelector = remember(context) { DefaultTrackSelector(context) }
    val videoPlayer = remember(context, videoTrackSelector) {
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
            .setAllowedVideoJoiningTimeMs(5_000L)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 6_000,
                /* maxBufferMs = */ 30_000,
                /* bufferForPlaybackMs = */ 500,
                /* bufferForPlaybackAfterRebufferMs = */ 1_200
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(videoTrackSelector)
            .setLoadControl(loadControl)
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_OFF
                videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
            }
    }

    // Auxiliary audio players mapped by AudioClip ID for live multi-track mixing
    val audioPlayers = remember { mutableStateMapOf<String, ExoPlayer>() }
    val audioLastSeekMs = remember { mutableStateMapOf<String, Long>() }
    val videoOverlayTextures = remember { mutableStateMapOf<String, TextureView>() }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { videoPlayer.release() }
            audioPlayers.values.forEach { runCatching { it.release() } }
            audioPlayers.clear()
            audioLastSeekMs.clear()
            videoOverlayTextures.clear()
        }
    }

    val activeRange = remember(timeline, playheadMs) { timeline.mainClipAt(playheadMs) }
    val activeClip = activeRange?.clip
    val activeTransition = remember(timeline, playheadMs) { timeline.activeTransitionAt(playheadMs) }
    val activeOverlays = remember(timeline, playheadMs) { timeline.activeOverlaysAt(playheadMs) }
    val activeCaptions = remember(timeline, playheadMs) { timeline.activeCaptionsAt(playheadMs) }
    val activeFxLayers = remember(timeline, playheadMs) { timeline.activeFxLayersAt(playheadMs) }
    val anyAudioSoloed = remember(
        timeline.mainClips,
        timeline.audioClips,
        timeline.muteAllImportedVideos,
        timeline.videoTrackSolo,
        timeline.audioTrackSolo
    ) {
        timeline.videoTrackSolo ||
            timeline.audioTrackSolo ||
            (!timeline.muteAllImportedVideos && timeline.mainClips.any { it.mediaType == MainMediaType.VIDEO && it.audio.isSolo && !it.audio.isMuted }) ||
            timeline.audioClips.any { it.audio.isSolo && !it.audio.isMuted }
    }
    val voiceDuckWindowsMs = remember(timeline.mainClips, timeline.audioClips, timeline.muteAllImportedVideos) {
        buildList {
            timeline.audioClips
                .filter { !it.audio.isMuted && !it.audio.autoDuckMusic }
                .forEach { add(it.startTimeMs..it.endTimeMs) }
            if (!timeline.muteAllImportedVideos) {
                timeline.mainClipRanges()
                    .filter { it.clip.mediaType == MainMediaType.VIDEO && !it.clip.audio.isMuted && !it.clip.audio.autoDuckMusic }
                    .forEach { add(it.startMs..it.endMs) }
            }
        }
    }

    val latestPlayheadMs by rememberUpdatedState(playheadMs)
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestActiveRange by rememberUpdatedState(activeRange)
    val latestOnVideoClockSample by rememberUpdatedState(onVideoClockSample)

    var loadedVideoUri by remember { mutableStateOf<String?>(null) }
    var loadedClipId by remember { mutableStateOf<String?>(null) }
    var isVideoBuffering by remember { mutableStateOf(false) }
    var lastMainDriftSeekWallMs by remember { mutableLongStateOf(0L) }
    var lastMainScrubSeekWallMs by remember { mutableLongStateOf(0L) }

    DisposableEffect(videoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                val buffering = playbackState == Player.STATE_BUFFERING
                isVideoBuffering = buffering
                latestOnVideoClockSample(loadedClipId, videoPlayer.currentPosition, buffering)
            }
        }
        videoPlayer.addListener(listener)
        onDispose {
            videoPlayer.removeListener(listener)
        }
    }

    // Smooth hardware clock feedback from ExoPlayer to EditorViewModel during active video playback
    LaunchedEffect(isPlaying, loadedClipId) {
        while (isPlaying) {
            delay(33L)
            val clipId = loadedClipId
            val buffering = videoPlayer.playbackState == Player.STATE_BUFFERING
            if (isVideoBuffering != buffering) {
                isVideoBuffering = buffering
            }
            if (clipId != null && (buffering || (videoPlayer.playbackState == Player.STATE_READY && videoPlayer.isPlaying))) {
                latestOnVideoClockSample(clipId, videoPlayer.currentPosition, buffering)
            }
        }
    }

    fun computeSourcePosMs(range: com.example.model.ClipTimeRange, timeMs: Long): Long {
        val clip = range.clip
        val localMs = (timeMs - range.startMs).coerceIn(0L, clip.durationMs)
        return (clip.trimStartMs + (localMs * clip.safeSpeed).toLong())
            .coerceIn(0L, clip.sourceDurationMs.coerceAtLeast(1L))
    }

    fun isVideoClipEffectivelyMuted(clip: com.example.model.MainClip): Boolean =
        clip.audio.isMuted ||
            timeline.muteAllImportedVideos ||
            (anyAudioSoloed && !clip.audio.isSolo && !timeline.videoTrackSolo)

    fun syncVideoTrackSelectorAndVolume(muted: Boolean, gain: Float) {
        val currentDisabled = videoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_AUDIO)
        if (currentDisabled != muted) {
            videoPlayer.trackSelectionParameters = videoPlayer.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, muted)
                .build()
        }
        val targetVol = if (muted) 0f else gain.coerceIn(0f, 1f)
        if (abs(videoPlayer.volume - targetVol) > 0.001f || (muted && videoPlayer.volume != 0f)) {
            videoPlayer.volume = targetVol
        }
    }

    // 0. Immediate TrackSelector & volume sync whenever Global Mute All Clips or active clip mute changes
    LaunchedEffect(
        timeline.muteAllImportedVideos,
        anyAudioSoloed,
        activeClip?.id,
        activeClip?.mediaType,
        activeClip?.audio
    ) {
        val range = activeRange
        if (range != null && range.clip.mediaType == MainMediaType.VIDEO) {
            val clip = range.clip
            val effectiveMuted = isVideoClipEffectivelyMuted(clip)
            val localMs = (latestPlayheadMs - range.startMs).coerceIn(0L, clip.durationMs)
            val gain = computeLiveEnvelopeGain(
                localMs = localMs,
                durationMs = clip.durationMs,
                volume = clip.audio.volume,
                isMuted = effectiveMuted,
                fadeInMs = clip.audio.fadeInMs,
                fadeOutMs = clip.audio.fadeOutMs
            )
            syncVideoTrackSelectorAndVolume(muted = effectiveMuted, gain = gain)
        } else {
            syncVideoTrackSelectorAndVolume(muted = timeline.muteAllImportedVideos, gain = 0f)
        }
    }

    // 1. Load media item & jump to clip entry when active video clip or proxy URI changes
    val activePreviewUri = activeClip?.previewUri(useProxiesForPreview)
    LaunchedEffect(activeClip?.id, activePreviewUri, activeClip?.mediaType) {
        val range = latestActiveRange
        if (range != null && range.clip.mediaType == MainMediaType.VIDEO) {
            val clip = range.clip
            val resolvedUri = clip.previewUri(useProxiesForPreview)
            val effectiveMuted = isVideoClipEffectivelyMuted(clip)
            val localMs = (latestPlayheadMs - range.startMs).coerceIn(0L, clip.durationMs)
            val initialGain = computeLiveEnvelopeGain(
                localMs = localMs,
                durationMs = clip.durationMs,
                volume = clip.audio.volume,
                isMuted = effectiveMuted,
                fadeInMs = clip.audio.fadeInMs,
                fadeOutMs = clip.audio.fadeOutMs
            )
            // Enforce TrackSelector mute BEFORE prepare() so zero audio leaks on clip load/switch
            syncVideoTrackSelectorAndVolume(muted = effectiveMuted, gain = initialGain)

            val targetPos = computeSourcePosMs(range, latestPlayheadMs)
            val decision = PlaybackSyncPlanner.decideClipTransition(
                loadedUri = loadedVideoUri,
                targetUri = resolvedUri,
                loadedClipId = loadedClipId,
                targetClipId = clip.id,
                isPlaying = latestIsPlaying,
                currentPlayerPosMs = videoPlayer.currentPosition,
                targetSourcePosMs = targetPos
            )
            when (decision) {
                PlaybackSyncAction.LOAD_MEDIA -> {
                    loadedVideoUri = resolvedUri
                    loadedClipId = clip.id
                    videoPlayer.setSeekParameters(if (targetPos > 0L) SeekParameters.EXACT else SeekParameters.DEFAULT)
                    // Pass startPositionMs directly so ExoPlayer starts at the exact cut offset instead of frame 0
                    videoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(resolvedUri)), targetPos)
                    videoPlayer.prepare()
                    lastMainDriftSeekWallMs = SystemClock.elapsedRealtime()
                }
                PlaybackSyncAction.SEEK_EXACT -> {
                    loadedClipId = clip.id
                    videoPlayer.setSeekParameters(if (targetPos > 0L) SeekParameters.EXACT else SeekParameters.DEFAULT)
                    videoPlayer.seekTo(targetPos)
                    lastMainDriftSeekWallMs = SystemClock.elapsedRealtime()
                }
                PlaybackSyncAction.KEEP_PLAYING -> {
                    // Seamless cut pass inside the same source file: zero seek, zero buffer flush
                    loadedClipId = clip.id
                }
            }
        } else {
            loadedClipId = null
            isVideoBuffering = false
            videoPlayer.playWhenReady = false
            videoPlayer.pause()
        }
    }

    // 2. Deterministic Play / Pause transport sync (NEVER gated on videoPlayer.isPlaying!)
    LaunchedEffect(isPlaying, activeClip?.id, activeClip?.mediaType) {
        val range = latestActiveRange
        if (range != null && range.clip.mediaType == MainMediaType.VIDEO) {
            val clip = range.clip
            val effectiveMuted = isVideoClipEffectivelyMuted(clip)
            val localMs = (latestPlayheadMs - range.startMs).coerceIn(0L, clip.durationMs)
            val gain = computeLiveEnvelopeGain(
                localMs = localMs,
                durationMs = clip.durationMs,
                volume = clip.audio.volume,
                isMuted = effectiveMuted,
                fadeInMs = clip.audio.fadeInMs,
                fadeOutMs = clip.audio.fadeOutMs
            )
            syncVideoTrackSelectorAndVolume(muted = effectiveMuted, gain = gain)

            if (isPlaying) {
                val targetPos = computeSourcePosMs(range, latestPlayheadMs)
                if (abs(videoPlayer.currentPosition - targetPos) > 280L) {
                    videoPlayer.setSeekParameters(if (targetPos > 0L) SeekParameters.EXACT else SeekParameters.DEFAULT)
                    videoPlayer.seekTo(targetPos)
                    lastMainDriftSeekWallMs = SystemClock.elapsedRealtime()
                }
                videoPlayer.playWhenReady = true
                videoPlayer.play()
            } else {
                videoPlayer.playWhenReady = false
                videoPlayer.pause()
            }
        } else {
            videoPlayer.playWhenReady = false
            videoPlayer.pause()
        }
    }

    // 3. Explicit user seek / timeline scrubbing (fast sync during rapid drag + exact settle frame)
    LaunchedEffect(seekNonce) {
        if (seekNonce <= 0L) return@LaunchedEffect
        val range = latestActiveRange
        if (range != null && range.clip.mediaType == MainMediaType.VIDEO) {
            val targetPos = computeSourcePosMs(range, latestPlayheadMs)
            if (latestIsPlaying) {
                videoPlayer.setSeekParameters(SeekParameters.DEFAULT)
                videoPlayer.seekTo(targetPos)
                lastMainDriftSeekWallMs = SystemClock.elapsedRealtime()
            } else {
                val now = SystemClock.elapsedRealtime()
                val rapidScrub = (now - lastMainScrubSeekWallMs) < 120L
                lastMainScrubSeekWallMs = now
                videoPlayer.setSeekParameters(
                    if (rapidScrub) SeekParameters.CLOSEST_SYNC else SeekParameters.EXACT
                )
                videoPlayer.seekTo(targetPos)
                if (rapidScrub) {
                    delay(95L)
                    if (!latestIsPlaying) {
                        val settledRange = latestActiveRange
                        if (settledRange != null && settledRange.clip.mediaType == MainMediaType.VIDEO) {
                            videoPlayer.setSeekParameters(SeekParameters.EXACT)
                            videoPlayer.seekTo(computeSourcePosMs(settledRange, latestPlayheadMs))
                        }
                    }
                }
            }
        }
    }

    // 4A. Immediate speed & pitch sync whenever clip audio/speed parameters change (NOT restarted every frame)
    val latestTimeline by rememberUpdatedState(timeline)
    val latestAnyAudioSoloed by rememberUpdatedState(anyAudioSoloed)
    val latestVoiceDuckWindows by rememberUpdatedState(voiceDuckWindowsMs)
    val latestVideoBuffering by rememberUpdatedState(isVideoBuffering)
    LaunchedEffect(
        isPlaying,
        anyAudioSoloed,
        timeline.muteAllImportedVideos,
        activeRange?.clip?.id,
        activeRange?.clip?.audio,
        activeRange?.clip?.playbackSpeed,
        activeRange?.clip?.pitchShiftSemitones,
        activeRange?.clip?.preservePitch
    ) {
        val range = latestActiveRange
        if (range != null && range.clip.mediaType == MainMediaType.VIDEO) {
            val clip = range.clip
            val localMs = (latestPlayheadMs - range.startMs).coerceIn(0L, clip.durationMs)
            val targetParams = PlaybackParameters(clip.safeSpeed, clip.effectiveAudioPitch)
            if (videoPlayer.playbackParameters != targetParams) {
                videoPlayer.playbackParameters = targetParams
            }
            val effectiveMuted = isVideoClipEffectivelyMuted(clip)
            val gain = computeLiveEnvelopeGain(
                localMs = localMs,
                durationMs = clip.durationMs,
                volume = clip.audio.volume,
                isMuted = effectiveMuted,
                fadeInMs = clip.audio.fadeInMs,
                fadeOutMs = clip.audio.fadeOutMs
            )
            syncVideoTrackSelectorAndVolume(muted = effectiveMuted, gain = gain)
        }
    }

    // 4B. Persistent low-overhead volume envelope & gentle playback drift monitor (prevents 60Hz coroutine churn)
    LaunchedEffect(isPlaying, activeRange?.clip?.id) {
        if (!isPlaying) return@LaunchedEffect
        while (isPlaying) {
            val range = latestActiveRange
            if (range != null && range.clip.mediaType == MainMediaType.VIDEO) {
                val clip = range.clip
                val ph = latestPlayheadMs
                val localMs = (ph - range.startMs).coerceIn(0L, clip.durationMs)
                val sourcePosMs = computeSourcePosMs(range, ph)
                if (clip.audio.fadeInMs > 0L || clip.audio.fadeOutMs > 0L) {
                    val effectiveMuted = isVideoClipEffectivelyMuted(clip)
                    val gain = computeLiveEnvelopeGain(
                        localMs = localMs,
                        durationMs = clip.durationMs,
                        volume = clip.audio.volume,
                        isMuted = effectiveMuted,
                        fadeInMs = clip.audio.fadeInMs,
                        fadeOutMs = clip.audio.fadeOutMs
                    )
                    val targetVol = if (effectiveMuted) 0f else gain.coerceIn(0f, 1f)
                    if (abs(videoPlayer.volume - targetVol) > 0.01f) {
                        videoPlayer.volume = targetVol
                    }
                }
                val now = SystemClock.elapsedRealtime()
                val shouldCorrect = PlaybackSyncPlanner.shouldDriftCorrect(
                    isPlaying = true,
                    isBuffering = latestVideoBuffering,
                    isPlayerReadyAndPlaying = videoPlayer.playbackState == Player.STATE_READY && videoPlayer.isPlaying,
                    currentPlayerPosMs = videoPlayer.currentPosition,
                    targetSourcePosMs = sourcePosMs,
                    clipSpeed = clip.safeSpeed,
                    elapsedSinceLastSeekMs = now - lastMainDriftSeekWallMs
                )
                if (shouldCorrect) {
                    lastMainDriftSeekWallMs = now
                    videoPlayer.setSeekParameters(if (sourcePosMs > 0L) SeekParameters.EXACT else SeekParameters.DEFAULT)
                    videoPlayer.seekTo(sourcePosMs)
                }
            }
            delay(120L)
        }
    }

    // 5A. Clean up released auxiliary audio players only when the audio clip list changes
    LaunchedEffect(timeline.audioClips) {
        val validIds = timeline.audioClips.mapTo(HashSet(timeline.audioClips.size)) { it.id }
        val stale = audioPlayers.keys.filter { it !in validIds }
        stale.forEach { id ->
            runCatching { audioPlayers.remove(id)?.release() }
            audioLastSeekMs.remove(id)
        }
    }

    // 5B. Persistent multi-track audio player transport & sync loop (avoids 60Hz coroutine restart & allocations)
    LaunchedEffect(isPlaying, timeline.audioClips, anyAudioSoloed, timeline.audioTrackSolo) {
        if (!isPlaying) {
            audioPlayers.values.forEach { p ->
                if (p.playWhenReady || p.isPlaying) {
                    p.volume = 0f
                    p.playWhenReady = false
                    p.pause()
                }
            }
            return@LaunchedEffect
        }
        while (isPlaying) {
            val ph = latestPlayheadMs
            val now = SystemClock.elapsedRealtime()
            val curTimeline = latestTimeline
            val soloed = latestAnyAudioSoloed
            val duckWindows = latestVoiceDuckWindows
            for (audioClip in curTimeline.audioClips) {
                val inWindow = ph in audioClip.startTimeMs until audioClip.endTimeMs
                val effectiveMuted = audioClip.audio.isMuted || (soloed && !audioClip.audio.isSolo && !curTimeline.audioTrackSolo)
                if (inWindow && !effectiveMuted) {
                    var newlyCreated = false
                    val player = audioPlayers.getOrPut(audioClip.id) {
                        newlyCreated = true
                        ExoPlayer.Builder(context).build().apply {
                            setMediaItem(MediaItem.fromUri(Uri.parse(audioClip.uri)))
                            prepare()
                        }
                    }
                    val localMs = (ph - audioClip.startTimeMs).coerceIn(0L, audioClip.durationMs)
                    val targetSourceMs = (audioClip.trimStartMs + localMs)
                        .coerceIn(0L, audioClip.sourceDurationMs.coerceAtLeast(1L))
                    val baseGain = computeLiveEnvelopeGain(
                        localMs = localMs,
                        durationMs = audioClip.durationMs,
                        volume = audioClip.audio.volume,
                        isMuted = false,
                        fadeInMs = audioClip.audio.fadeInMs,
                        fadeOutMs = audioClip.audio.fadeOutMs
                    )
                    val duckFactor = if (audioClip.audio.autoDuckMusic && duckWindows.isNotEmpty()) {
                        AutoDuckEvaluator.evaluateGainMultiplier(ph, duckWindows)
                    } else {
                        1f
                    }
                    val targetVol = (baseGain * duckFactor).coerceIn(0f, 1f)
                    if (abs(player.volume - targetVol) > 0.01f) {
                        player.volume = targetVol
                    }
                    val targetAudioParams = PlaybackParameters(1f, audioClip.audio.voiceEffect.pitchFactor)
                    if (player.playbackParameters != targetAudioParams) {
                        player.playbackParameters = targetAudioParams
                    }

                    val wasPaused = !player.playWhenReady
                    val lastSeek = audioLastSeekMs[audioClip.id] ?: 0L
                    val drift = abs(player.currentPosition - targetSourceMs)
                    if (newlyCreated || wasPaused) {
                        player.seekTo(targetSourceMs)
                        audioLastSeekMs[audioClip.id] = now
                    } else if (player.playbackState == Player.STATE_READY &&
                        player.isPlaying &&
                        drift > 850L &&
                        (now - lastSeek) > 1_500L
                    ) {
                        player.seekTo(targetSourceMs)
                        audioLastSeekMs[audioClip.id] = now
                    }
                    if (!player.playWhenReady) {
                        player.playWhenReady = true
                    }
                    if (!player.isPlaying && player.playbackState == Player.STATE_READY) {
                        player.play()
                    }
                } else {
                    audioPlayers[audioClip.id]?.let { p ->
                        if (p.playWhenReady || p.isPlaying) {
                            p.volume = 0f
                            p.playWhenReady = false
                            p.pause()
                        }
                    }
                }
            }
            delay(80L)
        }
    }

    // Immediate audio resync when user explicitly seeks while playing
    LaunchedEffect(seekNonce) {
        if (seekNonce <= 0L || !latestIsPlaying) return@LaunchedEffect
        val now = SystemClock.elapsedRealtime()
        for (audioClip in timeline.audioClips) {
            val p = audioPlayers[audioClip.id] ?: continue
            val ph = latestPlayheadMs
            if (ph in audioClip.startTimeMs until audioClip.endTimeMs) {
                val localMs = (ph - audioClip.startTimeMs).coerceIn(0L, audioClip.durationMs)
                val targetSourceMs = (audioClip.trimStartMs + localMs)
                    .coerceIn(0L, audioClip.sourceDurationMs.coerceAtLeast(1L))
                p.seekTo(targetSourceMs)
                audioLastSeekMs[audioClip.id] = now
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onClearSelection() })
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        val availW = maxWidth
        val availH = maxHeight
        val containerRatio = if (availH.value > 0f) availW.value / availH.value else 1f
        val stageW = if (containerRatio > aspectRatio.ratio) availH * aspectRatio.ratio else availW
        val stageH = if (containerRatio > aspectRatio.ratio) availH else availW / aspectRatio.ratio

        val density = LocalDensity.current
        val stageWPx = with(density) { stageW.toPx() }.coerceAtLeast(1f)
        val stageHPx = with(density) { stageH.toPx() }.coerceAtLeast(1f)

        val transitionVisual = remember(activeTransition) {
            if (activeTransition != null) {
                TransitionVisualEvaluator.evaluate(
                    type = activeTransition.transition.type,
                    rawProgress = activeTransition.progress,
                    easing = activeTransition.transition.easing,
                    isOpening = activeTransition.isOpening
                )
            } else {
                TransitionVisualState()
            }
        }
        val partnerClip: MainClip? = remember(activeTransition) {
            activeTransition?.let { win ->
                if (win.isOpening) null
                else if (win.progress < 0.5f) win.toClip else win.fromClip
            }
        }

        val hasNonNormalBlend = activeOverlays.any {
            it.type == OverlayType.IMAGE && it.blendMode != OverlayBlendMode.NORMAL
        }

        Box(
            modifier = Modifier
                .width(stageW)
                .height(stageH)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black)
                .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
                .then(
                    if (hasNonNormalBlend) {
                        Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    } else {
                        Modifier
                    }
                )
                .testTag("preview_stage_canvas"),
            contentAlignment = Alignment.Center
        ) {
            if (timeline.mainClips.isEmpty() && timeline.overlays.isEmpty()) {
                EmptyStagePrompt(
                    onImportVideo = onQuickImportVideo,
                    onImportPhoto = onQuickImportPhoto
                )
            } else {
                // 0. Canvas Backdrop Layer (Obsidian, Blurred Video Fill, or Studio Gradient)
                when (timeline.canvasBackdrop.mode) {
                    CanvasBackdropMode.SOLID_OBSIDIAN -> {
                        Box(modifier = Modifier.fillMaxSize().background(ObsidianBg))
                    }
                    CanvasBackdropMode.GRADIENT -> {
                        val preset = timeline.canvasBackdrop.gradientPreset
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(preset.startArgb), Color(preset.endArgb))
                                    )
                                )
                        )
                    }
                    CanvasBackdropMode.BLURRED_VIDEO -> {
                        val bgModel = activeClip?.thumbnailPath
                            ?: if (activeClip?.mediaType == MainMediaType.IMAGE) activeClip.uri else null
                        if (bgModel != null) {
                            AsyncImage(
                                model = bgModel,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .blur(20.dp)
                                    .graphicsLayer { scaleX = 1.15f; scaleY = 1.15f }
                            )
                            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))
                        } else {
                            Box(modifier = Modifier.fillMaxSize().background(ObsidianBg))
                        }
                    }
                }

                // 1. Partner Transition Frame Layer (enables genuine two-layer dissolve, wipe, push-slide & zoom cuts)
                if (partnerClip != null && transitionVisual.showPartnerBehind && transitionVisual.partnerAlpha > 0.005f) {
                    val partnerModel = partnerClip.thumbnailPath
                        ?: if (partnerClip.mediaType == MainMediaType.IMAGE) partnerClip.uri else null
                    val partnerFilter = remember(
                        partnerClip.filterPreset,
                        partnerClip.filterIntensity,
                        partnerClip.colorAdjustments
                    ) {
                        ColorMatrixEngine.toComposeColorFilter(
                            partnerClip.filterPreset,
                            partnerClip.filterIntensity,
                            partnerClip.colorAdjustments
                        )
                    }
                    if (partnerModel != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    alpha = transitionVisual.partnerAlpha.coerceIn(0f, 1f)
                                    translationX = transitionVisual.partnerTranslationXFrac * stageWPx
                                    translationY = transitionVisual.partnerTranslationYFrac * stageHPx
                                    scaleX = transitionVisual.partnerScale
                                    scaleY = transitionVisual.partnerScale
                                    rotationZ = transitionVisual.partnerRotationDegrees
                                }
                        ) {
                            AsyncImage(
                                model = partnerModel,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                colorFilter = partnerFilter,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                // 2. Main Track Media Layer (Hardware-composited TextureView for Video, AsyncImage for Photo)
                if (activeClip != null) {
                    val effectiveFilterPreset = previewFilterPreset ?: activeClip.filterPreset
                    val effectiveFilterIntensity = if (previewFilterPreset != null) 1f else activeClip.filterIntensity
                    val colorFilter = remember(
                        effectiveFilterPreset,
                        effectiveFilterIntensity,
                        activeClip.colorAdjustments
                    ) {
                        ColorMatrixEngine.toComposeColorFilter(
                            effectiveFilterPreset,
                            effectiveFilterIntensity,
                            activeClip.colorAdjustments
                        )
                    }

                    val clipMotion = remember(activeClip, activeRange, playheadMs) {
                        val localMs = (playheadMs - activeRange.startMs).coerceIn(0L, activeClip.durationMs)
                        KeyframeEvaluator.evaluate(activeClip, localMs)
                    }

                    val needsWipeClip = transitionVisual.wipeClipStartFrac > 0.001f ||
                        transitionVisual.wipeClipEndFrac < 0.999f ||
                        transitionVisual.wipeClipTopFrac > 0.001f ||
                        transitionVisual.wipeClipBottomFrac < 0.999f

                    val clipLocalMs = (playheadMs - activeRange.startMs).coerceIn(0L, activeClip.durationMs)
                    val flipX = if (clipMotion.flipHorizontal) -1f else 1f
                    val flipY = if (clipMotion.flipVertical) -1f else 1f
                    val fullFillBoost = if (clipMotion.fullFrameFill) 1.18f else 1f

                    // Full-frame FX modifiers (Blur & Magnifier zoom applied directly to main stage layer)
                    val fullBlurFx = activeFxLayers.lastOrNull { it.fullFrame && it.type == FxType.BLUR }
                    val fullMagFx = activeFxLayers.lastOrNull { it.fullFrame && it.type == FxType.MAGNIFIER }
                    val fullMagScale = if (fullMagFx != null) {
                        1f + (fullMagFx.magnification - 1f) * fullMagFx.opacity
                    } else 1f

                    // Async AI Cutout preview bitmap when Cutout is enabled on main clip
                    var mainCutoutBitmap by remember(activeClip.id) { mutableStateOf<ImageBitmap?>(null) }
                    LaunchedEffect(activeClip.id, activeClip.uri, activeClip.aiCutout, activeClip.mediaType) {
                        if (!activeClip.aiCutout.enabled) {
                            mainCutoutBitmap = null
                        } else {
                            val rawBmp = if (activeClip.mediaType == MainMediaType.VIDEO) {
                                StudioCreativeTools.extractFrameBitmap(context, activeClip.uri, activeClip.trimStartMs)
                            } else {
                                withContext(Dispatchers.IO) {
                                    runCatching {
                                        val uri = Uri.parse(activeClip.uri)
                                        val input = if (uri.scheme == "file" && uri.path != null) {
                                            File(uri.path!!).inputStream()
                                        } else {
                                            context.contentResolver.openInputStream(uri)
                                        }
                                        input?.use { BitmapFactory.decodeStream(it) }
                                    }.getOrNull()
                                }
                            }
                            if (rawBmp != null) {
                                val processed = SelfieCutoutEngine.applyCutoutToBitmap(context, rawBmp, activeClip.aiCutout)
                                mainCutoutBitmap = processed.asImageBitmap()
                                if (rawBmp !== processed) rawBmp.recycle()
                            } else {
                                mainCutoutBitmap = null
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (needsWipeClip) {
                                    Modifier.clip(
                                        RectFractionClipShape(
                                            startFrac = transitionVisual.wipeClipStartFrac,
                                            endFrac = transitionVisual.wipeClipEndFrac,
                                            topFrac = transitionVisual.wipeClipTopFrac,
                                            bottomFrac = transitionVisual.wipeClipBottomFrac
                                        )
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .then(
                                if (clipMotion.crop.isActive) {
                                    Modifier.clip(CropRectClipShape(clipMotion.crop))
                                } else {
                                    Modifier
                                }
                            )
                            .applyMaskPreview(activeClip.mask, clipLocalMs)
                            .then(
                                if (fullBlurFx != null) {
                                    Modifier.blur((fullBlurFx.intensity * 18f * fullBlurFx.opacity).coerceAtLeast(1f).dp)
                                } else {
                                    Modifier
                                }
                            )
                            .graphicsLayer {
                                alpha = (transitionVisual.activeAlpha * clipMotion.opacity).coerceIn(0f, 1f)
                                translationX = (transitionVisual.activeTranslationXFrac * stageWPx) +
                                    (clipMotion.offsetX * stageWPx)
                                translationY = (transitionVisual.activeTranslationYFrac * stageHPx) +
                                    (clipMotion.offsetY * stageHPx)
                                scaleX = transitionVisual.activeScaleX * clipMotion.scale * fullFillBoost * fullMagScale * flipX
                                scaleY = transitionVisual.activeScaleY * clipMotion.scale * fullFillBoost * fullMagScale * flipY
                                rotationZ = clipMotion.rotationDegrees + transitionVisual.activeRotationDegrees
                            }
                    ) {
                        val cutoutImg = mainCutoutBitmap
                        if (activeClip.aiCutout.enabled && cutoutImg != null) {
                            Image(
                                bitmap = cutoutImg,
                                contentDescription = "${activeClip.displayName} cutout",
                                contentScale = ContentScale.Crop,
                                colorFilter = colorFilter,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (activeClip.mediaType == MainMediaType.VIDEO) {
                            MainVideoTextureView(
                                player = videoPlayer,
                                modifier = Modifier.fillMaxSize()
                            )
                            VideoGradePreviewOverlay(
                                preset = effectiveFilterPreset,
                                intensity = effectiveFilterIntensity,
                                adjustments = activeClip.colorAdjustments
                            )
                        } else {
                            AsyncImage(
                                model = activeClip.uri,
                                contentDescription = activeClip.displayName,
                                contentScale = ContentScale.Crop,
                                colorFilter = colorFilter,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (activeClip.colorAdjustments.filmGrain > 0.01f || activeClip.colorAdjustments.halation > 0.01f) {
                                FilmFxPreviewOverlay(
                                    filmGrain = activeClip.colorAdjustments.filmGrain,
                                    halation = activeClip.colorAdjustments.halation
                                )
                            }
                        }
                    }
                }

                // 3. Live Transition FX & Curtain Overlays (Wipe Edge, Dip Black/White, Blur, Whip Pan, Glitch, Film Burn, Light Leak)
                if (activeTransition != null) {
                    TransitionFxOverlayLayer(
                        type = activeTransition.transition.type,
                        progress = activeTransition.easedProgress.coerceIn(0f, 1f),
                        visual = transitionVisual
                    )
                }

                // 4. Alignment Snap Guides (visible only while dragging overlays near center)
                if (snapGuideX || snapGuideY) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        if (snapGuideX) {
                            drawLine(
                                color = CinemaAmber.copy(alpha = 0.85f),
                                start = Offset(size.width / 2f, 0f),
                                end = Offset(size.width / 2f, size.height),
                                strokeWidth = 2f
                            )
                        }
                        if (snapGuideY) {
                            drawLine(
                                color = CinemaAmber.copy(alpha = 0.85f),
                                start = Offset(0f, size.height / 2f),
                                end = Offset(size.width, size.height / 2f),
                                strokeWidth = 2f
                            )
                        }
                    }
                }

                // 5. Stacked Interactive Overlay Layers (Z-ordered)
                for (overlay in activeOverlays) {
                    val isSelected = (selection as? SelectedItem.OverlayItem)?.overlayId == overlay.id
                    InteractiveOverlayNode(
                        overlay = overlay,
                        isSelected = isSelected,
                        playheadMs = playheadMs,
                        seekNonce = seekNonce,
                        isPlaying = isPlaying,
                        globalMuteAllVideos = timeline.muteAllImportedVideos,
                        useProxiesForPreview = useProxiesForPreview,
                        textMotionReplayNonce = if (isSelected) textMotionReplayNonce else 0,
                        stageWidthPx = stageWPx,
                        stageHeightPx = stageHPx,
                        availableFonts = availableFonts,
                        onSelect = { onSelectOverlay(overlay.id) },
                        onBeginGesture = onBeginOverlayGesture,
                        onTransform = { dx, dy, sf, rot ->
                            onTransformOverlay(overlay.id, dx, dy, sf, rot)
                        },
                        onEndGesture = onEndOverlayGesture,
                        onDelete = { onDeleteOverlay(overlay.id) },
                        onRegisterVideoTexture = { tv ->
                            if (tv != null) videoOverlayTextures[overlay.id] = tv
                            else videoOverlayTextures.remove(overlay.id)
                        }
                    )
                }

                // 5B. Live Visual FX Layers (Magnifier, Mosaic, Blur — Full-Frame & Interactive Movable Regions)
                val activeThumbModel = activeClip?.thumbnailPath
                    ?: if (activeClip?.mediaType == MainMediaType.IMAGE) activeClip.uri else null
                for (fx in activeFxLayers) {
                    val isFxSelected = (selection as? SelectedItem.FxItem)?.fxId == fx.id
                    if (fx.fullFrame) {
                        FullFrameFxOverlay(fx = fx)
                    } else {
                        InteractiveFxStageNode(
                            fx = fx,
                            isSelected = isFxSelected,
                            stageWidthPx = stageWPx,
                            stageHeightPx = stageHPx,
                            previewModel = activeThumbModel,
                            onSelect = { onSelectFx(fx.id) },
                            onUpdateRegion = { cx, cy, w, h -> onUpdateFxRegion(fx.id, cx, cy, w, h) }
                        )
                    }
                }

                // 5B2. Transient Live Preview Layers (FX, Transition, Title) + LIVE PREVIEW pill badge
                val anyLivePreview = previewFilterPreset != null ||
                    previewFxType != null ||
                    previewTransitionType != null ||
                    previewTitleSpec != null
                if (anyLivePreview) {
                    val liveInf = rememberInfiniteTransition(label = "stage_live_preview")
                    val loopProgress by liveInf.animateFloat(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 1_650, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "stage_live_preview_progress"
                    )

                    if (previewFxType != null) {
                        FullFrameFxOverlay(
                            fx = FxLayer(
                                type = previewFxType,
                                intensity = 0.78f,
                                opacity = 0.92f,
                                fullFrame = true
                            )
                        )
                    }

                    if (previewTransitionType != null && previewTransitionType != TransitionType.NONE) {
                        val previewVisual = remember(previewTransitionType, loopProgress) {
                            TransitionVisualEvaluator.evaluate(previewTransitionType, loopProgress)
                        }
                        TransitionFxOverlayLayer(
                            type = previewTransitionType,
                            progress = loopProgress,
                            visual = previewVisual
                        )
                    }

                    if (previewTitleSpec != null) {
                        val pFont = remember(previewTitleSpec.fontId, availableFonts) {
                            FontResolver.resolveComposeFont(previewTitleSpec.fontId, availableFonts)
                        }
                        val motionFrame = remember(previewTitleSpec, loopProgress) {
                            TextMotionEvaluator.evaluate(
                                preset = previewTitleSpec.motionPreset,
                                fullText = previewTitleSpec.text,
                                rawProgress = (loopProgress * 1.4f).coerceIn(0f, 1f)
                            )
                        }
                        val shownText = remember(previewTitleSpec, motionFrame) {
                            val raw = TextMotionEvaluator.sliceVisibleText(previewTitleSpec.text, motionFrame)
                            if (previewTitleSpec.isUppercase) raw.uppercase() else raw
                        }
                        val pAlign = when (previewTitleSpec.textAlignment) {
                            0 -> TextAlign.Start
                            2 -> TextAlign.End
                            else -> TextAlign.Center
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .offset {
                                    IntOffset(
                                        ((previewTitleSpec.offsetX + motionFrame.offsetXFraction) * stageWPx).roundToInt(),
                                        ((previewTitleSpec.offsetY + motionFrame.offsetYFraction) * stageHPx).roundToInt()
                                    )
                                }
                                .graphicsLayer {
                                    scaleX = motionFrame.scale
                                    scaleY = motionFrame.scale
                                    rotationZ = motionFrame.rotationDegrees
                                    alpha = motionFrame.alpha
                                }
                                .then(
                                    if (previewTitleSpec.hasBackground) {
                                        Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(previewTitleSpec.backgroundColorArgb))
                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                    } else {
                                        Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    }
                                )
                        ) {
                            Column(
                                horizontalAlignment = when (previewTitleSpec.textAlignment) {
                                    0 -> Alignment.Start
                                    2 -> Alignment.End
                                    else -> Alignment.CenterHorizontally
                                }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (previewTitleSpec.hasStroke) {
                                        Text(
                                            text = shownText,
                                            style = TextStyle(
                                                fontFamily = pFont,
                                                fontSize = previewTitleSpec.fontSizeSp.sp,
                                                fontWeight = if (previewTitleSpec.isBold) FontWeight.Bold else FontWeight.Normal,
                                                color = Color(previewTitleSpec.strokeColorArgb),
                                                drawStyle = Stroke(width = 6f, join = StrokeJoin.Round),
                                                textAlign = pAlign
                                            )
                                        )
                                    }
                                    Text(
                                        text = shownText,
                                        style = TextStyle(
                                            fontFamily = pFont,
                                            fontSize = previewTitleSpec.fontSizeSp.sp,
                                            fontWeight = if (previewTitleSpec.isBold) FontWeight.Bold else FontWeight.Normal,
                                            color = Color(previewTitleSpec.textColorArgb),
                                            shadow = if (previewTitleSpec.hasDropShadow) {
                                                Shadow(Color.Black.copy(alpha = 0.85f), Offset(0f, 4f), 10f)
                                            } else null,
                                            textAlign = pAlign
                                        )
                                    )
                                }
                                if (previewTitleSpec.subtitle.isNotBlank()) {
                                    Text(
                                        text = previewTitleSpec.subtitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ChalkWhite.copy(alpha = 0.9f),
                                        textAlign = pAlign,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    val previewLabel = when {
                        previewTitleSpec != null -> "LIVE PREVIEW: ${previewTitleSpec.name}"
                        previewTransitionType != null -> "LIVE PREVIEW: ${previewTransitionType.displayName}"
                        previewFxType != null -> "LIVE PREVIEW: ${previewFxType.displayName}"
                        previewFilterPreset != null -> "LIVE PREVIEW: ${previewFilterPreset.displayName}"
                        else -> "LIVE PREVIEW"
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(CinemaAmber.copy(alpha = 0.92f))
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .testTag("stage_live_preview_badge")
                    ) {
                        Text(
                            text = previewLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = OnAmber
                        )
                    }
                }

                // 5C. Karaoke Captions Live Overlay Layer
                for (caption in activeCaptions) {
                    val isCaptionSelected = (selection as? SelectedItem.CaptionItem)?.captionId == caption.id
                    KaraokeCaptionStageNode(
                        caption = caption,
                        playheadMs = playheadMs,
                        isSelected = isCaptionSelected,
                        stageWidthPx = stageWPx,
                        stageHeightPx = stageHPx,
                        availableFonts = availableFonts,
                        onSelect = { onSelectCaption(caption.id) }
                    )
                }

                // 5C2. Split-Screen & Reaction Layout Divider Borders
                if (timeline.splitScreenLayout != com.example.model.SplitScreenLayout.NONE) {
                    val borderPx = with(LocalDensity.current) { timeline.splitScreenBorderDp.dp.toPx() }
                    Canvas(modifier = Modifier.fillMaxSize().testTag("split_screen_divider_overlay")) {
                        val lineColor = Color(0xFF0A0C10)
                        val accentColor = CinemaAmber.copy(alpha = 0.55f)
                        when (timeline.splitScreenLayout) {
                            com.example.model.SplitScreenLayout.SPLIT_2_HORIZONTAL -> {
                                drawLine(lineColor, Offset(size.width * 0.5f, 0f), Offset(size.width * 0.5f, size.height), strokeWidth = borderPx.coerceAtLeast(3f))
                                drawLine(accentColor, Offset(size.width * 0.5f, 0f), Offset(size.width * 0.5f, size.height), strokeWidth = 1.5f)
                            }
                            com.example.model.SplitScreenLayout.SPLIT_2_VERTICAL -> {
                                drawLine(lineColor, Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), strokeWidth = borderPx.coerceAtLeast(3f))
                                drawLine(accentColor, Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), strokeWidth = 1.5f)
                            }
                            com.example.model.SplitScreenLayout.GRID_3_UP -> {
                                drawLine(lineColor, Offset(0f, size.height * 0.55f), Offset(size.width, size.height * 0.55f), strokeWidth = borderPx.coerceAtLeast(3f))
                                drawLine(lineColor, Offset(size.width * 0.5f, size.height * 0.55f), Offset(size.width * 0.5f, size.height), strokeWidth = borderPx.coerceAtLeast(3f))
                                drawLine(accentColor, Offset(0f, size.height * 0.55f), Offset(size.width, size.height * 0.55f), strokeWidth = 1.5f)
                            }
                            com.example.model.SplitScreenLayout.PIP_REACTION -> {
                                val boxW = size.width * 0.34f
                                val boxH = size.height * 0.30f
                                val pad = 12.dp.toPx()
                                drawRoundRect(
                                    color = CinemaAmber.copy(alpha = 0.85f),
                                    topLeft = Offset(size.width - boxW - pad, pad),
                                    size = Size(boxW, boxH),
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(12f, 12f),
                                    style = Stroke(width = borderPx.coerceAtLeast(2.5f))
                                )
                            }
                            com.example.model.SplitScreenLayout.NONE -> Unit
                        }
                    }
                }

                // 5C3. Doodle & Callout Drawing Layer (always renders active strokes; interactive when Doodle Mode is open)
                val activeDoodles = remember(timeline.doodleStrokes, playheadMs) {
                    timeline.activeDoodlesAt(playheadMs)
                }
                if (activeDoodles.isNotEmpty() || isDoodleMode) {
                    DoodleStageLayer(
                        activeStrokes = activeDoodles,
                        drawingEnabled = isDoodleMode,
                        brush = doodleBrush,
                        playheadMs = playheadMs,
                        onCommitStroke = onCommitDoodleStroke
                    )
                }

                // 5C4. Interactive Before / After Split Comparison Wipe (Original Left vs Graded Right)
                if (compareBeforeAfter && activeClip != null) {
                    val splitLocalMs = (playheadMs - activeRange.startMs).coerceAtLeast(0L)
                    val ungradedFrame = rememberLiveClipFrameBitmap(clip = activeClip, localTimelineMs = splitLocalMs, maxDim = 640)
                    var splitFrac by remember { mutableStateOf(0.5f) }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(compareBeforeAfter) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    val w = size.width.coerceAtLeast(1).toFloat()
                                    splitFrac = (change.position.x / w).coerceIn(0.05f, 0.95f)
                                }
                            }
                            .testTag("before_after_split_overlay")
                    ) {
                        if (ungradedFrame != null) {
                            Image(
                                bitmap = ungradedFrame,
                                contentDescription = "Original ungraded frame",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(object : Shape {
                                        override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
                                            return Outline.Rectangle(Rect(0f, 0f, size.width * splitFrac, size.height))
                                        }
                                    })
                            )
                        }
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val sx = size.width * splitFrac
                            drawLine(
                                color = CinemaAmber,
                                start = Offset(sx, 0f),
                                end = Offset(sx, size.height),
                                strokeWidth = 3.dp.toPx()
                            )
                            drawCircle(color = CinemaAmber, radius = 12.dp.toPx(), center = Offset(sx, size.height * 0.5f))
                            drawCircle(color = ObsidianBg, radius = 5.dp.toPx(), center = Offset(sx, size.height * 0.5f))
                        }
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "ORIGINAL",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChalkWhite,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ObsidianBg.copy(alpha = 0.78f))
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                            Text(
                                text = "GRADED",
                                style = MaterialTheme.typography.labelSmall,
                                color = CinemaAmber,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ObsidianBg.copy(alpha = 0.78f))
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // 5D. Live Crop Frame Rule-of-Thirds Guide (when Transform/Crop inspector is open)
                if (showCropGuide) {
                    val activeCrop = (selection as? SelectedItem.OverlayItem)?.let { sel ->
                        timeline.overlays.firstOrNull { it.id == sel.overlayId }?.crop
                    } ?: activeClip?.baseTransform?.crop ?: CropRect()
                    CropGuideHudOverlay(crop = activeCrop)
                }

                // 5E. Social Platform Safe Zone Guides HUD (TikTok / Reels / Shorts)
                if (timeline.safeZoneOverlay != SafeZoneOverlay.NONE) {
                    SafeZoneGuideOverlay(zone = timeline.safeZoneOverlay)
                }

                // 6. Live DaVinci Video Scopes HUD (Waveform / RGB Parade)
                if (showScopes) {
                    VideoScopesOverlay(
                        clip = activeClip,
                        mode = scopeMode,
                        onToggleMode = onToggleScopeMode,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    )
                }

                // 6B. Automatic 4K -> 720p Proxy status indicator pill (tap to toggle proxy vs original preview)
                val activeHasProxy = !activeClip?.proxyUri.isNullOrBlank() ||
                    activeOverlays.any { !it.proxyVideoUri.isNullOrBlank() }
                if (isGeneratingProxy || activeHasProxy) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(ObsidianBg.copy(alpha = 0.80f))
                            .border(
                                1.dp,
                                if (isGeneratingProxy || useProxiesForPreview) CinemaAmber.copy(alpha = 0.7f) else BorderHairline,
                                RoundedCornerShape(6.dp)
                            )
                            .clickable { onToggleProxyPreview() }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("android_proxy_status_pill")
                    ) {
                        Text(
                            text = when {
                                isGeneratingProxy -> "Building 720p Proxy…"
                                useProxiesForPreview -> "4K → 720p Proxy"
                                else -> "4K Original"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isGeneratingProxy || useProxiesForPreview) CinemaAmber else SilverMuted
                        )
                    }
                }

                // 7. Real-time Chroma Key Eyedropper tap-to-sample overlay
                if (isSamplingChromaColor) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .border(2.dp, CinemaAmber, RoundedCornerShape(10.dp))
                            .pointerInput(isSamplingChromaColor, selection, activeOverlays, playheadMs, stageWPx, stageHPx) {
                                detectTapGestures { tapOffset ->
                                    val selectedOverlayId = (selection as? SelectedItem.OverlayItem)?.overlayId
                                    val targetOverlay = activeOverlays.firstOrNull {
                                        it.id == selectedOverlayId && it.type == OverlayType.VIDEO
                                    } ?: activeOverlays.firstOrNull { it.type == OverlayType.VIDEO }

                                    val normX = (tapOffset.x / stageWPx).coerceIn(0f, 1f)
                                    val normY = (tapOffset.y / stageHPx).coerceIn(0f, 1f)
                                    val sampled = sampleVideoOverlayPixelArgb(
                                        context = context,
                                        overlay = targetOverlay,
                                        textureView = targetOverlay?.let { videoOverlayTextures[it.id] },
                                        playheadMs = playheadMs,
                                        normX = normX,
                                        normY = normY
                                    )
                                    onSampledChromaColor(sampled)
                                }
                            }
                            .testTag("chroma_eyedropper_stage")
                    ) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(ObsidianBg.copy(alpha = 0.88f))
                                .border(1.dp, CinemaAmber, RoundedCornerShape(999.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("chroma_eyedropper_banner"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Colorize,
                                contentDescription = null,
                                tint = CinemaAmber,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Tap video to pick key color",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChalkWhite
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Hardware-composited [TextureView] backing the main video preview so Compose `graphicsLayer`
 * (transitions, wipes, keyframe position/scale/rotation/opacity) works reliably on all devices.
 */
@OptIn(UnstableApi::class)
@Composable
private fun MainVideoTextureView(
    player: ExoPlayer,
    modifier: Modifier = Modifier
) {
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }
    var videoSize by remember { mutableStateOf(player.videoSize) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(size: VideoSize) {
                videoSize = size
                textureViewRef?.let { tv -> applyCenterCropTransform(tv, size) }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            textureViewRef?.let { tv ->
                runCatching { player.clearVideoTextureView(tv) }
            }
            textureViewRef = null
        }
    }

    var lastAppliedTransformKey by remember { mutableStateOf<String?>(null) }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                isClickable = false
                isFocusable = false
                isFocusableInTouchMode = false
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                addOnLayoutChangeListener { v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
                    if ((right - left) != (oldRight - oldLeft) || (bottom - top) != (oldBottom - oldTop)) {
                        (v as? TextureView)?.let { tv ->
                            lastAppliedTransformKey = applyCenterCropTransformIfNeeded(tv, player.videoSize, null)
                        }
                    }
                }
                player.setVideoTextureView(this)
                textureViewRef = this
                lastAppliedTransformKey = applyCenterCropTransformIfNeeded(this, player.videoSize, null)
            }
        },
        update = { tv ->
            lastAppliedTransformKey = applyCenterCropTransformIfNeeded(tv, videoSize, lastAppliedTransformKey)
        },
        modifier = modifier
    )
}

private fun applyCenterCropTransform(textureView: TextureView, videoSize: VideoSize) {
    applyCenterCropTransformIfNeeded(textureView, videoSize, null)
}

private fun applyCenterCropTransformIfNeeded(
    textureView: TextureView,
    videoSize: VideoSize,
    previousKey: String?
): String? {
    val viewW = textureView.width
    val viewH = textureView.height
    val rawW = (videoSize.width * videoSize.pixelWidthHeightRatio).roundToInt()
    val rawH = videoSize.height
    if (viewW <= 1 || viewH <= 1 || rawW <= 1 || rawH <= 1) return previousKey

    val key = "${viewW}x${viewH}_${rawW}x${rawH}"
    if (key == previousKey) return key

    val viewRatio = viewW.toFloat() / viewH.toFloat()
    val videoRatio = rawW.toFloat() / rawH.toFloat()
    var scaleX = 1f
    var scaleY = 1f
    if (videoRatio > viewRatio) {
        scaleX = videoRatio / viewRatio
    } else {
        scaleY = viewRatio / videoRatio
    }
    val matrix = Matrix()
    matrix.setScale(scaleX, scaleY, viewW / 2f, viewH / 2f)
    textureView.setTransform(matrix)
    return key
}

private class RectFractionClipShape(
    private val startFrac: Float,
    private val endFrac: Float,
    private val topFrac: Float = 0f,
    private val bottomFrac: Float = 1f
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val left = (startFrac.coerceIn(0f, 1f) * size.width)
        val right = (endFrac.coerceIn(startFrac.coerceIn(0f, 1f), 1f) * size.width)
        val top = (topFrac.coerceIn(0f, 1f) * size.height)
        val bottom = (bottomFrac.coerceIn(topFrac.coerceIn(0f, 1f), 1f) * size.height)
        return Outline.Rectangle(Rect(left = left, top = top, right = right, bottom = bottom))
    }
}

private class CropRectClipShape(
    private val crop: CropRect
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val safe = crop.sanitized()
        return Outline.Rectangle(
            Rect(
                left = safe.left * size.width,
                top = safe.top * size.height,
                right = (1f - safe.right) * size.width,
                bottom = (1f - safe.bottom) * size.height
            )
        )
    }
}

@Composable
private fun CropGuideHudOverlay(crop: CropRect) {
    val safe = crop.sanitized()
    Canvas(modifier = Modifier.fillMaxSize().testTag("crop_guide_hud")) {
        val l = safe.left * size.width
        val t = safe.top * size.height
        val r = (1f - safe.right) * size.width
        val b = (1f - safe.bottom) * size.height
        val scrim = Color.Black.copy(alpha = 0.45f)
        if (t > 0f) drawRect(scrim, Offset.Zero, Size(size.width, t))
        if (b < size.height) drawRect(scrim, Offset(0f, b), Size(size.width, size.height - b))
        if (l > 0f) drawRect(scrim, Offset(0f, t), Size(l, b - t))
        if (r < size.width) drawRect(scrim, Offset(r, t), Size(size.width - r, b - t))

        val w = (r - l).coerceAtLeast(4f)
        val h = (b - t).coerceAtLeast(4f)
        drawRect(
            color = CinemaAmber,
            topLeft = Offset(l, t),
            size = Size(w, h),
            style = Stroke(width = 2.dp.toPx())
        )
        // Rule-of-thirds interior guides
        for (i in 1..2) {
            val gx = l + w * (i / 3f)
            val gy = t + h * (i / 3f)
            drawLine(CinemaAmber.copy(alpha = 0.45f), Offset(gx, t), Offset(gx, b), strokeWidth = 1.dp.toPx())
            drawLine(CinemaAmber.copy(alpha = 0.45f), Offset(l, gy), Offset(r, gy), strokeWidth = 1.dp.toPx())
        }
    }
}

@Composable
private fun FullFrameFxOverlay(fx: FxLayer) {
    when (fx.type) {
        FxType.MOSAIC -> {
            val cols = (34 - (fx.intensity * 24f)).roundToInt().coerceIn(8, 34)
            Canvas(modifier = Modifier.fillMaxSize().testTag("full_fx_mosaic_${fx.id}")) {
                val cell = (size.width / cols).coerceAtLeast(8f)
                val rows = (size.height / cell).toInt() + 1
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val shade = if ((r + c) % 2 == 0) Color.White else Color.Black
                        drawRect(
                            color = shade.copy(alpha = (0.14f + fx.intensity * 0.20f) * fx.opacity),
                            topLeft = Offset(c * cell, r * cell),
                            size = Size(cell - 0.5f, cell - 0.5f)
                        )
                    }
                }
            }
        }
        FxType.BLUR -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = (0.06f * fx.intensity * fx.opacity).coerceIn(0f, 0.16f)))
                    .testTag("full_fx_blur_${fx.id}")
            )
        }
        FxType.MAGNIFIER -> {
            if (fx.showBorderRing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(2.dp, CinemaAmber.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .testTag("full_fx_magnifier_${fx.id}")
                )
            }
        }
        FxType.GLOW_BLOOM -> {
            val tint = Color(fx.accentColorArgb)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                tint.copy(alpha = (0.28f * fx.intensity * fx.opacity).coerceIn(0f, 0.55f)),
                                Color.White.copy(alpha = (0.12f * fx.intensity * fx.opacity).coerceIn(0f, 0.25f)),
                                Color.Transparent
                            )
                        )
                    )
                    .testTag("full_fx_glow_${fx.id}")
            )
        }
        FxType.CHROMATIC_ABERRATION -> {
            Canvas(modifier = Modifier.fillMaxSize().testTag("full_fx_chromatic_${fx.id}")) {
                val edgeW = (size.width * 0.045f * fx.intensity).coerceAtLeast(4f)
                val alpha = (0.34f * fx.intensity * fx.opacity).coerceIn(0.05f, 0.5f)
                drawRect(Color(0xFFFF1744).copy(alpha = alpha), Offset.Zero, Size(edgeW, size.height))
                drawRect(Color(0xFF00E5FF).copy(alpha = alpha), Offset(size.width - edgeW, 0f), Size(edgeW, size.height))
            }
        }
        FxType.GLITCH_VHS -> {
            Canvas(modifier = Modifier.fillMaxSize().testTag("full_fx_glitch_${fx.id}")) {
                val alpha = (0.18f + fx.intensity * 0.28f) * fx.opacity
                val step = (size.height / 18f).coerceAtLeast(6f)
                var y = 0f
                var row = 0
                while (y < size.height) {
                    if (row % 3 == 0) {
                        drawRect(Color(0xFF00E5FF).copy(alpha = alpha * 0.45f), Offset(0f, y), Size(size.width, 2f))
                    } else if (row % 5 == 0) {
                        drawRect(Color(0xFFFF006E).copy(alpha = alpha * 0.55f), Offset(size.width * 0.08f, y), Size(size.width * 0.72f, 4f))
                    }
                    y += step
                    row++
                }
            }
        }
        FxType.LIGHT_LEAK -> {
            val tint = Color(fx.accentColorArgb)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                tint.copy(alpha = (0.48f * fx.intensity * fx.opacity).coerceIn(0f, 0.65f)),
                                Color(0xFFFF5722).copy(alpha = (0.20f * fx.intensity * fx.opacity).coerceIn(0f, 0.35f)),
                                Color.Transparent
                            )
                        )
                    )
                    .testTag("full_fx_light_leak_${fx.id}")
            )
        }
        FxType.VIGNETTE_FOCUS -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = (0.68f * fx.intensity * fx.opacity).coerceIn(0.1f, 0.85f))
                            )
                        )
                    )
                    .testTag("full_fx_vignette_${fx.id}")
            )
        }
        FxType.LENS_DISTORTION -> {
            Canvas(modifier = Modifier.fillMaxSize().testTag("full_fx_lens_warp_${fx.id}")) {
                val stroke = (2.dp.toPx() * (1f + fx.intensity))
                drawCircle(
                    color = Color.White.copy(alpha = 0.24f * fx.opacity),
                    radius = size.minDimension * (0.48f - fx.intensity * 0.08f),
                    style = Stroke(width = stroke)
                )
            }
        }
        FxType.CAMERA_SHAKE -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(2.dp, CinemaAmber.copy(alpha = 0.38f * fx.opacity), RoundedCornerShape(6.dp))
                    .testTag("full_fx_shake_${fx.id}")
            )
        }
        FxType.KALEIDOSCOPE -> {
            Canvas(modifier = Modifier.fillMaxSize().testTag("full_fx_kaleidoscope_${fx.id}")) {
                val facets = (4 + (fx.intensity * 8).roundToInt()).coerceIn(4, 12)
                val cx = size.width / 2f
                val cy = size.height / 2f
                val r = size.maxDimension * 0.7f
                for (i in 0 until facets) {
                    val rad = (i * (360.0 / facets)) * kotlin.math.PI / 180.0
                    drawLine(
                        color = Color.White.copy(alpha = 0.25f * fx.opacity),
                        start = Offset(cx, cy),
                        end = Offset(cx + (kotlin.math.cos(rad) * r).toFloat(), cy + (kotlin.math.sin(rad) * r).toFloat()),
                        strokeWidth = 1.5f
                    )
                }
            }
        }
        FxType.DUOTONE_HALFTONE -> {
            val tint = Color(fx.accentColorArgb)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                tint.copy(alpha = (0.34f * fx.intensity * fx.opacity).coerceIn(0f, 0.55f)),
                                Color(0xFF1E1B4B).copy(alpha = (0.38f * fx.intensity * fx.opacity).coerceIn(0f, 0.6f))
                            )
                        )
                    )
                    .testTag("full_fx_duotone_${fx.id}")
            )
        }
        FxType.FILM_BURN -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFFFF4500).copy(alpha = (0.42f * fx.intensity * fx.opacity).coerceIn(0f, 0.6f)),
                                Color(0xFFFFB703).copy(alpha = (0.28f * fx.intensity * fx.opacity).coerceIn(0f, 0.45f)),
                                Color.Transparent
                            )
                        )
                    )
                    .testTag("full_fx_film_burn_${fx.id}")
            )
        }
        FxType.HALATION -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFF3B1F).copy(alpha = (0.22f * fx.intensity * fx.opacity).coerceIn(0f, 0.45f)),
                                Color.Transparent
                            )
                        )
                    )
                    .testTag("full_fx_halation_${fx.id}")
            )
        }
        FxType.CRT_SCANLINES -> {
            Canvas(modifier = Modifier.fillMaxSize().testTag("full_fx_crt_${fx.id}")) {
                val alpha = (0.18f + fx.intensity * 0.22f) * fx.opacity
                val step = 6f
                var y = 0f
                while (y < size.height) {
                    drawRect(Color.Black.copy(alpha = alpha), Offset(0f, y), Size(size.width, 2f))
                    y += step
                }
            }
        }
        FxType.NIGHT_VISION -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF22C55E).copy(alpha = (0.26f * fx.intensity * fx.opacity).coerceIn(0f, 0.5f)),
                                Color(0xFF052E16).copy(alpha = (0.48f * fx.intensity * fx.opacity).coerceIn(0f, 0.7f))
                            )
                        )
                    )
                    .testTag("full_fx_night_vision_${fx.id}")
            )
        }
        FxType.THERMAL -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF311B92).copy(alpha = 0.36f * fx.intensity * fx.opacity),
                                Color(0xFFD81B60).copy(alpha = 0.30f * fx.intensity * fx.opacity),
                                Color(0xFFFF9800).copy(alpha = 0.32f * fx.intensity * fx.opacity),
                                Color(0xFFFFEB3B).copy(alpha = 0.24f * fx.intensity * fx.opacity)
                            )
                        )
                    )
                    .testTag("full_fx_thermal_${fx.id}")
            )
        }
        FxType.RADIAL_BLUR -> {
            Canvas(modifier = Modifier.fillMaxSize().testTag("full_fx_radial_blur_${fx.id}")) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val maxR = size.maxDimension * 0.55f
                for (i in 1..4) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.10f * fx.intensity * fx.opacity),
                        radius = maxR * (i / 4f),
                        center = Offset(cx, cy),
                        style = Stroke(width = 3.dp.toPx())
                    )
                }
            }
        }
        FxType.PRISM_SPLIT -> {
            Canvas(modifier = Modifier.fillMaxSize().testTag("full_fx_prism_${fx.id}")) {
                val edge = (size.width * 0.06f * fx.intensity).coerceAtLeast(5f)
                val alpha = (0.28f * fx.intensity * fx.opacity).coerceIn(0.05f, 0.45f)
                drawRect(Color(0xFFEF4444).copy(alpha = alpha), Offset.Zero, Size(edge, size.height))
                drawRect(Color(0xFF22C55E).copy(alpha = alpha * 0.6f), Offset(edge * 0.5f, 0f), Size(edge * 0.5f, size.height))
                drawRect(Color(0xFF3B82F6).copy(alpha = alpha), Offset(size.width - edge, 0f), Size(edge, size.height))
            }
        }
        FxType.SHARPEN_CRISP -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(1.5.dp, Color.White.copy(alpha = 0.26f * fx.intensity * fx.opacity), RoundedCornerShape(4.dp))
                    .testTag("full_fx_sharpen_${fx.id}")
            )
        }
        FxType.SEPIA_NOIR_FX -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF704214).copy(alpha = (0.34f * fx.intensity * fx.opacity).coerceIn(0f, 0.55f)))
                    .testTag("full_fx_sepia_noir_${fx.id}")
            )
        }
        FxType.BLUEPRINT -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0A2A66).copy(alpha = (0.42f * fx.intensity * fx.opacity).coerceIn(0f, 0.6f)))
                    .border(1.5.dp, Color(0xFFBAE6FD).copy(alpha = 0.45f * fx.opacity))
                    .testTag("full_fx_blueprint_${fx.id}")
            )
        }
        FxType.NEGATIVE -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFECFEFF).copy(alpha = (0.28f * fx.intensity * fx.opacity).coerceIn(0f, 0.45f)))
                    .testTag("full_fx_negative_${fx.id}")
            )
        }
        FxType.STARLIGHT -> {
            Canvas(modifier = Modifier.fillMaxSize().testTag("full_fx_starlight_${fx.id}")) {
                val pts = listOf(0.18f to 0.22f, 0.78f to 0.16f, 0.32f to 0.68f, 0.84f to 0.74f, 0.52f to 0.38f)
                pts.forEach { (fxX, fxY) ->
                    val cx = size.width * fxX
                    val cy = size.height * fxY
                    val arm = (8.dp.toPx() * (0.6f + fx.intensity * 0.8f))
                    val c = Color(0xFFFFFBEB).copy(alpha = (0.78f * fx.opacity).coerceIn(0f, 0.9f))
                    drawLine(c, Offset(cx - arm, cy), Offset(cx + arm, cy), strokeWidth = 2f)
                    drawLine(c, Offset(cx, cy - arm), Offset(cx, cy + arm), strokeWidth = 2f)
                }
            }
        }
    }
}

@Composable
private fun InteractiveFxStageNode(
    fx: FxLayer,
    isSelected: Boolean,
    stageWidthPx: Float,
    stageHeightPx: Float,
    previewModel: Any?,
    onSelect: () -> Unit,
    onUpdateRegion: (Float, Float, Float?, Float?) -> Unit
) {
    val density = LocalDensity.current
    val latestFx by rememberUpdatedState(fx)
    val latestStageW by rememberUpdatedState(stageWidthPx)
    val latestStageH by rememberUpdatedState(stageHeightPx)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestOnUpdate by rememberUpdatedState(onUpdateRegion)

    val boxWPx = (fx.width * stageWidthPx).coerceIn(56f, stageWidthPx)
    val boxHPx = (fx.height * stageHeightPx).coerceIn(56f, stageHeightPx)
    val boxWDp = with(density) { boxWPx.toDp() }
    val boxHDp = with(density) { boxHPx.toDp() }
    val offsetX = ((fx.centerX - 0.5f) * stageWidthPx).roundToInt()
    val offsetY = ((fx.centerY - 0.5f) * stageHeightPx).roundToInt()
    val shape = if (fx.shape == FxShape.CIRCLE) CircleShape else RoundedCornerShape(14.dp)

    Box(
        modifier = Modifier
            .offset { IntOffset(offsetX, offsetY) }
            .width(boxWDp)
            .height(boxHDp)
            .testTag("stage_fx_node_${fx.id}"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .then(
                    when (fx.type) {
                        FxType.MAGNIFIER -> Modifier.background(Color.Black.copy(alpha = 0.35f))
                        FxType.MOSAIC -> Modifier.background(Color(0xFF1E1B4B).copy(alpha = 0.25f * fx.opacity))
                        FxType.BLUR -> Modifier.background(Color(0xFF0F172A).copy(alpha = (0.30f + fx.intensity * 0.28f) * fx.opacity))
                        else -> Modifier.background(Color(fx.accentColorArgb).copy(alpha = 0.18f * fx.opacity))
                    }
                )
                .border(
                    width = if (isSelected) 2.2.dp else if (fx.type == FxType.MAGNIFIER && fx.showBorderRing) 2.dp else 1.2.dp,
                    color = when {
                        isSelected -> CinemaAmber
                        fx.type == FxType.MAGNIFIER && fx.showBorderRing -> ChalkWhite.copy(alpha = 0.9f)
                        else -> TrackFxViolet.copy(alpha = 0.85f)
                    },
                    shape = shape
                )
                .pointerInput(fx.id) {
                    detectTapGestures(onTap = { latestOnSelect() })
                }
                .pointerInput(fx.id) {
                    detectDragGestures(
                        onDragStart = { latestOnSelect() },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val cur = latestFx
                            val nextCx = (cur.centerX + dragAmount.x / latestStageW.coerceAtLeast(1f)).coerceIn(0.06f, 0.94f)
                            val nextCy = (cur.centerY + dragAmount.y / latestStageH.coerceAtLeast(1f)).coerceIn(0.06f, 0.94f)
                            latestOnUpdate(nextCx, nextCy, null, null)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            when (fx.type) {
                FxType.MAGNIFIER -> {
                    if (previewModel != null) {
                        AsyncImage(
                            model = previewModel,
                            contentDescription = "Magnifier preview lens",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = fx.magnification
                                    scaleY = fx.magnification
                                    translationX = (0.5f - fx.centerX) * stageWidthPx * 0.45f
                                    translationY = (0.5f - fx.centerY) * stageHeightPx * 0.45f
                                    alpha = fx.opacity
                                }
                        )
                    }
                    // Subtle optical glass sheen + magnification badge
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    listOf(Color.White.copy(alpha = 0.14f), Color.Transparent)
                                )
                            )
                    )
                    Text(
                        text = String.format("%.1fx", fx.magnification),
                        style = MaterialTheme.typography.labelSmall,
                        color = CinemaAmber,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(ObsidianBg.copy(alpha = 0.72f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                FxType.MOSAIC -> {
                    val cells = (14 - (fx.intensity * 9f)).roundToInt().coerceIn(4, 14)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cw = size.width / cells
                        val ch = size.height / cells
                        for (r in 0 until cells) {
                            for (c in 0 until cells) {
                                val tone = ((r * 31 + c * 17) % 5) / 5f
                                drawRect(
                                    color = Color(
                                        red = 0.20f + tone * 0.45f,
                                        green = 0.22f + tone * 0.40f,
                                        blue = 0.30f + tone * 0.45f,
                                        alpha = (0.58f + fx.intensity * 0.30f) * fx.opacity
                                    ),
                                    topLeft = Offset(c * cw, r * ch),
                                    size = Size(cw - 1f, ch - 1f)
                                )
                            }
                        }
                    }
                    Text(
                        text = "MOSAIC",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChalkWhite,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(ObsidianBg.copy(alpha = 0.65f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                FxType.BLUR -> {
                    if (previewModel != null) {
                        AsyncImage(
                            model = previewModel,
                            contentDescription = "Gaussian blur region",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .blur((fx.intensity * 18f).coerceAtLeast(2f).dp)
                                .graphicsLayer { alpha = (0.72f * fx.opacity).coerceIn(0.2f, 0.92f) }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White.copy(alpha = (0.14f + fx.intensity * 0.16f) * fx.opacity))
                    )
                    Text(
                        text = "BLUR ${(fx.intensity * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChalkWhite,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(ObsidianBg.copy(alpha = 0.65f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                else -> {
                    FullFrameFxOverlay(fx = fx)
                    Text(
                        text = "${fx.type.badge} ${(fx.intensity * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChalkWhite,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(ObsidianBg.copy(alpha = 0.72f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        // Bottom-right Resize Handle when FX region is selected
        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 8.dp, y = 8.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(CinemaAmber)
                    .border(1.5.dp, ObsidianBg, CircleShape)
                    .pointerInput(fx.id) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val cur = latestFx
                            val dw = (dragAmount.x * 2f) / latestStageW.coerceAtLeast(1f)
                            val dh = (dragAmount.y * 2f) / latestStageH.coerceAtLeast(1f)
                            val nextW = (cur.width + dw).coerceIn(0.12f, 0.96f)
                            val nextH = if (cur.shape == FxShape.CIRCLE) nextW else (cur.height + dh).coerceIn(0.12f, 0.96f)
                            latestOnUpdate(cur.centerX, cur.centerY, nextW, nextH)
                        }
                    }
                    .testTag("stage_fx_resize_${fx.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.OpenWith,
                    contentDescription = "Resize FX region",
                    tint = OnAmber,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
private fun TransitionFxOverlayLayer(
    type: TransitionType,
    progress: Float,
    visual: TransitionVisualState
) {
    // 1. Wipe edge highlight line (Horizontal & Vertical)
    if (type == TransitionType.WIPE_RIGHT || type == TransitionType.WIPE_LEFT) {
        val p = progress.coerceIn(0f, 1f)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val edgeX = if (type == TransitionType.WIPE_RIGHT) p * size.width else (1f - p) * size.width
            drawLine(
                color = CinemaAmber.copy(alpha = 0.85f),
                start = Offset(edgeX, 0f),
                end = Offset(edgeX, size.height),
                strokeWidth = 2.dp.toPx()
            )
        }
    } else if (type == TransitionType.WIPE_UP || type == TransitionType.WIPE_DOWN) {
        val p = progress.coerceIn(0f, 1f)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val edgeY = if (type == TransitionType.WIPE_DOWN) p * size.height else (1f - p) * size.height
            drawLine(
                color = CinemaAmber.copy(alpha = 0.85f),
                start = Offset(0f, edgeY),
                end = Offset(size.width, edgeY),
                strokeWidth = 2.dp.toPx()
            )
        }
    }

    // 2. Dip-to-Black / Dip-to-White / Dip-to-Gold veil
    if (visual.dipBlackAlpha > 0.01f) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = visual.dipBlackAlpha)))
    }
    if (visual.dipWhiteAlpha > 0.01f) {
        Box(modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = visual.dipWhiteAlpha)))
    }
    if (visual.dipGoldAlpha > 0.01f) {
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFFF59E0B).copy(alpha = visual.dipGoldAlpha)))
    }
    if (visual.prismFlareStrength > 0.02f) {
        val pf = visual.prismFlareStrength
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF38BDF8).copy(alpha = 0.38f * pf),
                            Color(0xFFFDE047).copy(alpha = 0.45f * pf),
                            Color(0xFFF43F5E).copy(alpha = 0.38f * pf)
                        )
                    )
                )
        )
    }

    // 3. Directional Blur & Whip Pan motion streak sheen
    val streakStrength = maxOf(visual.blurStreakStrength, visual.whipStreakStrength)
    if (streakStrength > 0.02f) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val bandCount = if (visual.whipStreakStrength > 0.02f) 14 else 9
            for (i in 0 until bandCount) {
                val y = (i + 0.5f) / bandCount * size.height
                val bandH = size.height / (bandCount * 1.4f)
                val alpha = (0.14f + (i % 3) * 0.06f) * streakStrength
                drawRect(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = alpha),
                            Color.Transparent
                        )
                    ),
                    topLeft = Offset(0f, y - bandH / 2f),
                    size = Size(size.width, bandH)
                )
            }
        }
    }

    // 4. Glitch RGB chromatic slices & scanlines
    if (visual.glitchStrength > 0.02f) {
        val g = visual.glitchStrength
        val phase = visual.glitchPhase
        Canvas(modifier = Modifier.fillMaxSize()) {
            val slices = 7
            for (i in 0 until slices) {
                val seed = ((phase * 23f + i * 3.7f).toInt() % 10) / 10f
                val sliceTop = (i.toFloat() / slices) * size.height
                val sliceH = (size.height / slices) * (0.45f + seed * 0.45f)
                val shift = (seed - 0.5f) * size.width * 0.25f * g
                val color = when (i % 3) {
                    0 -> Color(0xFF00E5FF).copy(alpha = 0.34f * g)
                    1 -> Color(0xFFFF2D55).copy(alpha = 0.34f * g)
                    else -> Color(0xFFF59E0B).copy(alpha = 0.24f * g)
                }
                drawRect(
                    color = color,
                    topLeft = Offset(shift.coerceIn(-size.width * 0.2f, size.width * 0.2f), sliceTop),
                    size = Size(size.width, sliceH)
                )
            }
            // Crisp horizontal scanlines
            var y = 0f
            val step = 6.dp.toPx()
            while (y < size.height) {
                drawLine(
                    color = Color.Black.copy(alpha = 0.25f * g),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
                y += step
            }
        }
    }

    // 5. Film Burn organic warm overexposure flare
    if (visual.filmBurnStrength > 0.02f) {
        val fb = visual.filmBurnStrength
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFF7AE).copy(alpha = (0.85f * fb).coerceIn(0f, 0.9f)),
                            Color(0xFFF97316).copy(alpha = (0.68f * fb).coerceIn(0f, 0.78f)),
                            Color(0xFF9A3412).copy(alpha = (0.42f * fb).coerceIn(0f, 0.55f)),
                            Color.Transparent
                        )
                    )
                )
        )
    }

    // 6. Anamorphic Light Leak diagonal golden-coral-violet wash
    if (visual.lightLeakStrength > 0.02f) {
        val ll = visual.lightLeakStrength
        val sweep = visual.glitchPhase.coerceIn(0f, 1f)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val startX = size.width * (sweep * 0.8f - 0.3f)
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFFF59E0B).copy(alpha = (0.58f * ll).coerceIn(0f, 0.65f)),
                        Color(0xFFFF6B35).copy(alpha = (0.64f * ll).coerceIn(0f, 0.72f)),
                        Color(0xFFA855F7).copy(alpha = (0.36f * ll).coerceIn(0f, 0.45f)),
                        Color.Transparent
                    ),
                    start = Offset(startX, 0f),
                    end = Offset(startX + size.width * 0.9f, size.height)
                )
            )
        }
    }
}

private fun sampleVideoOverlayPixelArgb(
    context: android.content.Context,
    overlay: OverlayLayer?,
    textureView: TextureView?,
    playheadMs: Long,
    normX: Float,
    normY: Float
): Long {
    val texBmp = runCatching { textureView?.getBitmap(64, 64) }.getOrNull()
    if (texBmp != null) {
        val px = (normX * (texBmp.width - 1)).roundToInt().coerceIn(0, texBmp.width - 1)
        val py = (normY * (texBmp.height - 1)).roundToInt().coerceIn(0, texBmp.height - 1)
        val argb = texBmp.getPixel(px, py)
        texBmp.recycle()
        if ((argb ushr 24) > 10) {
            return (0xFF000000L or (argb.toLong() and 0x00FFFFFFL))
        }
    }
    val uriStr = overlay?.videoUri
    if (uriStr != null) {
        val retriever = MediaMetadataRetriever()
        val sampled = runCatching {
            retriever.setDataSource(context, Uri.parse(uriStr))
            val srcDur = overlay.sourceDurationMs.coerceAtLeast(300L)
            val localMs = (playheadMs - overlay.startTimeMs).coerceAtLeast(0L)
            val targetUs = ((overlay.trimStartMs + (localMs % srcDur)) * 1000L).coerceAtLeast(0L)
            val frame = retriever.getFrameAtTime(targetUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            if (frame != null) {
                val px = (normX * (frame.width - 1)).roundToInt().coerceIn(0, frame.width - 1)
                val py = (normY * (frame.height - 1)).roundToInt().coerceIn(0, frame.height - 1)
                val argb = frame.getPixel(px, py)
                frame.recycle()
                0xFF000000L or (argb.toLong() and 0x00FFFFFFL)
            } else null
        }.getOrNull()
        runCatching { retriever.release() }
        if (sampled != null) return sampled
    }
    return 0xFF00B140L
}

@Composable
private fun VideoGradePreviewOverlay(
    preset: FilterPreset,
    intensity: Float,
    adjustments: ColorAdjustments
) {
    if (preset == FilterPreset.ORIGINAL &&
        abs(adjustments.brightness) <= 0.01f &&
        adjustments.saturation >= 0.85f &&
        abs(adjustments.temperature) <= 0.02f &&
        abs(adjustments.tint) <= 0.02f &&
        abs(adjustments.contrast - 1f) <= 0.05f &&
        adjustments.filmGrain <= 0.01f &&
        adjustments.halation <= 0.01f &&
        adjustments.cubeLutPath.isNullOrBlank() &&
        adjustments.lift.luma == 0f &&
        adjustments.gamma.luma == 0f &&
        adjustments.gain.luma == 0f &&
        abs(adjustments.highlights) <= 0.01f &&
        abs(adjustments.shadows) <= 0.01f
    ) {
        return
    }
    val presetTint = when (preset) {
        FilterPreset.ORIGINAL -> Color.Transparent
        FilterPreset.NOIR -> Color(0xFF1A1D24).copy(alpha = 0.36f * intensity)
        FilterPreset.TEAL_ORANGE -> Color(0xFF0E7490).copy(alpha = 0.22f * intensity)
        FilterPreset.VINTAGE_WARM -> Color(0xFFD97706).copy(alpha = 0.22f * intensity)
        FilterPreset.KODAK_FADE -> Color(0xFFB45309).copy(alpha = 0.18f * intensity)
        FilterPreset.CRISP_VIVID -> Color(0xFF2563EB).copy(alpha = 0.12f * intensity)
        FilterPreset.MIDNIGHT_COOL -> Color(0xFF1E3A8A).copy(alpha = 0.28f * intensity)
        FilterPreset.GOLDEN_HOUR -> Color(0xFFF59E0B).copy(alpha = 0.25f * intensity)
        FilterPreset.MATTE_FILM -> Color(0xFF6B7280).copy(alpha = 0.22f * intensity)
        else -> Color(preset.swatchHex).copy(alpha = 0.24f * intensity)
    }
    if (presetTint.alpha > 0.005f) {
        Box(modifier = Modifier.fillMaxSize().background(presetTint))
    }

    val effectiveExposure = adjustments.brightness +
        (adjustments.lift.luma * 0.25f) +
        (adjustments.gamma.luma * 0.35f) +
        (adjustments.gain.luma * 0.35f) +
        (adjustments.highlights * 0.18f) +
        (adjustments.shadows * 0.18f)
    if (effectiveExposure > 0.01f) {
        Box(modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = (effectiveExposure * 0.55f).coerceIn(0f, 0.55f))))
    } else if (effectiveExposure < -0.01f) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = (-effectiveExposure * 0.65f).coerceIn(0f, 0.65f))))
    }

    if (adjustments.saturation < 0.85f) {
        val desat = ((1f - adjustments.saturation) * 0.35f).coerceIn(0f, 0.4f)
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF1F2937).copy(alpha = desat)))
    }
    if (adjustments.temperature > 0.02f) {
        val warmAlpha = (adjustments.temperature * 0.28f).coerceIn(0f, 0.28f)
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFFF59E0B).copy(alpha = warmAlpha)))
    } else if (adjustments.temperature < -0.02f) {
        val coolAlpha = (-adjustments.temperature * 0.28f).coerceIn(0f, 0.28f)
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF38BDF8).copy(alpha = coolAlpha)))
    }
    if (adjustments.tint > 0.02f) {
        val magAlpha = (adjustments.tint * 0.24f).coerceIn(0f, 0.24f)
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFFEC4899).copy(alpha = magAlpha)))
    } else if (adjustments.tint < -0.02f) {
        val grnAlpha = (-adjustments.tint * 0.24f).coerceIn(0f, 0.24f)
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF10B981).copy(alpha = grnAlpha)))
    }

    val (lr, lg, lb) = ColorMatrixEngine.wheelToRgbDelta(adjustments.lift, 0.28f)
    val (mr, mg, mb) = ColorMatrixEngine.wheelToRgbDelta(adjustments.gamma, 0.35f)
    val (gr, gg, gb) = ColorMatrixEngine.wheelToRgbDelta(adjustments.gain, 0.32f)
    val wheelR = lr + mr + gr
    val wheelG = lg + mg + gg
    val wheelB = lb + mb + gb
    val wheelStrength = (abs(wheelR) + abs(wheelG) + abs(wheelB))
    if (wheelStrength > 0.02f) {
        val castColor = Color(
            red = (0.5f + wheelR).coerceIn(0f, 1f),
            green = (0.5f + wheelG).coerceIn(0f, 1f),
            blue = (0.5f + wheelB).coerceIn(0f, 1f),
            alpha = (wheelStrength * 0.38f).coerceIn(0f, 0.35f)
        )
        Box(modifier = Modifier.fillMaxSize().background(castColor))
    }

    val lutPath = adjustments.cubeLutPath
    if (!lutPath.isNullOrBlank() && adjustments.cubeLutIntensity > 0.01f) {
        val lutMidColor = remember(lutPath, adjustments.cubeLutIntensity) {
            CubeLutParser.loadCached(lutPath)?.let { lut ->
                val (sr, sg, sb) = lut.sample(0.5f, 0.5f, 0.5f)
                Color(
                    red = sr.coerceIn(0f, 1f),
                    green = sg.coerceIn(0f, 1f),
                    blue = sb.coerceIn(0f, 1f),
                    alpha = (0.24f * adjustments.cubeLutIntensity).coerceIn(0f, 0.30f)
                )
            }
        }
        if (lutMidColor != null) {
            Box(modifier = Modifier.fillMaxSize().background(lutMidColor))
        }
    }

    if (abs(adjustments.contrast - 1f) > 0.05f) {
        val alpha = ((adjustments.contrast - 1f) * 0.15f).coerceIn(-0.12f, 0.18f)
        if (alpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = alpha))
                        )
                    )
            )
        }
    }

    if (adjustments.filmGrain > 0.01f || adjustments.halation > 0.01f) {
        FilmFxPreviewOverlay(
            filmGrain = adjustments.filmGrain,
            halation = adjustments.halation
        )
    }
}

@Composable
private fun FilmFxPreviewOverlay(
    filmGrain: Float,
    halation: Float
) {
    if (halation > 0.01f) {
        val h = halation.coerceIn(0f, 1f)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFF7A3D).copy(alpha = 0.20f * h),
                            Color(0xFFE11D48).copy(alpha = 0.10f * h),
                            Color.Transparent
                        )
                    )
                )
        )
    }
    if (filmGrain > 0.01f) {
        val g = filmGrain.coerceIn(0f, 1f)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cols = 22
            val rows = 28
            val cellW = size.width / cols
            val cellH = size.height / rows
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val hash = ((r * 73856093) xor (c * 19349663)) and 0xFF
                    if (hash % 3 == 0) {
                        val bright = (hash and 1) == 0
                        drawCircle(
                            color = (if (bright) Color.White else Color.Black).copy(alpha = 0.14f * g),
                            radius = 1.1f,
                            center = Offset((c + 0.5f) * cellW, (r + 0.5f) * cellH)
                        )
                    }
                }
            }
        }
    }
}

private fun Modifier.applyMaskPreview(mask: MaskSettings, localMs: Long): Modifier {
    if (!mask.isActive) return this
    return this
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val androidPath = MaskGeometryEvaluator.buildAndroidPath(mask, size.width, size.height, localMs)
            drawPath(
                path = androidPath.asComposePath(),
                color = Color.White,
                blendMode = if (mask.invert) BlendMode.DstOut else BlendMode.DstIn
            )
        }
}

@Composable
private fun KaraokeCaptionStageNode(
    caption: CaptionClip,
    playheadMs: Long,
    isSelected: Boolean,
    stageWidthPx: Float,
    stageHeightPx: Float,
    availableFonts: List<StudioFont>,
    onSelect: () -> Unit
) {
    val fontFamily = remember(caption.fontId, availableFonts) {
        FontResolver.resolveComposeFont(caption.fontId, availableFonts)
    }
    val localMs = (playheadMs - caption.startTimeMs).coerceIn(0L, caption.durationMs)
    val progress = (localMs.toFloat() / caption.durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)

    val anim = remember(caption, playheadMs, stageWidthPx, stageHeightPx) {
        com.example.media.SubtitleAnimationEngine.evaluate(
            caption = caption,
            playheadMs = playheadMs,
            stageWidthPx = stageWidthPx,
            stageHeightPx = stageHeightPx
        )
    }

    val displayedText = remember(caption.text, anim.visibleCharFraction) {
        if (anim.visibleCharFraction >= 0.995f || caption.text.isEmpty()) {
            caption.text
        } else {
            val count = (caption.text.length * anim.visibleCharFraction).roundToInt().coerceIn(1, caption.text.length)
            caption.text.take(count)
        }
    }

    val words = remember(displayedText) {
        displayedText.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    }
    val activeWordIdx = if (words.isNotEmpty()) {
        (progress * words.size).toInt().coerceIn(0, words.lastIndex)
    } else -1

    val pxX = (caption.offsetX * stageWidthPx).roundToInt()
    val pxY = (caption.offsetY * stageHeightPx).roundToInt()

    val annotated = buildAnnotatedString {
        val wordHighlightPreset = caption.animationPreset == CaptionAnimationPreset.ACTIVE_WORD_HIGHLIGHT ||
            caption.animationPreset == CaptionAnimationPreset.WORD_GLOW ||
            caption.animationPreset == CaptionAnimationPreset.KARAOKE_FILL ||
            caption.animationPreset == CaptionAnimationPreset.BOX_POP
        if (wordHighlightPreset && words.isNotEmpty()) {
            words.forEachIndexed { idx, word ->
                val isCurrent = idx == activeWordIdx
                val isPassed = caption.animationPreset == CaptionAnimationPreset.KARAOKE_FILL && idx <= activeWordIdx
                val highlightBg = if (caption.animationPreset == CaptionAnimationPreset.BOX_POP && isCurrent) {
                    Color(caption.highlightColorArgb).copy(alpha = 0.28f)
                } else {
                    Color.Transparent
                }
                withStyle(
                    SpanStyle(
                        color = if (isCurrent || isPassed) Color(caption.highlightColorArgb) else Color(caption.textColorArgb),
                        fontWeight = if (isCurrent || isPassed) FontWeight.ExtraBold else FontWeight.SemiBold,
                        background = highlightBg
                    )
                ) {
                    append(word)
                }
                if (idx < words.lastIndex) append(" ")
            }
        } else {
            withStyle(SpanStyle(color = Color(caption.textColorArgb), fontWeight = FontWeight.Bold)) {
                append(displayedText)
            }
        }
    }

    val density = androidx.compose.ui.platform.LocalDensity.current
    val stageWidthDp = with(density) { stageWidthPx.toDp().value }.coerceAtLeast(120f)
    // Export renders relative to a 360dp reference stage width; mirror that ratio in preview
    // so 6sp looks genuinely micro, 14sp looks crisp cinema-small, and 120sp looks giant.
    val viewportScale = (stageWidthDp / 360f).coerceIn(0.45f, 2.2f)
    val clampedSp = caption.fontSizeSp.coerceIn(
        com.example.model.CAPTION_FONT_SIZE_MIN_SP,
        com.example.model.CAPTION_FONT_SIZE_MAX_SP
    )
    val renderedFontSp = (clampedSp * viewportScale).coerceIn(4f, 140f)
    val secondaryFontSp = (renderedFontSp * 0.72f).coerceIn(3.5f, 100f)
    val pillCornerDp = (renderedFontSp * 0.38f).coerceIn(4f, 14f).dp
    val pillPadH = (renderedFontSp * 0.45f).coerceIn(4f, 20f).dp
    val pillPadV = (renderedFontSp * 0.22f).coerceIn(2f, 10f).dp

    Box(
        modifier = Modifier
            .offset { IntOffset(pxX, pxY) }
            .graphicsLayer {
                translationX = anim.translateXPx
                translationY = anim.translateYPx
                scaleX = anim.scaleX
                scaleY = anim.scaleY
                rotationZ = anim.rotationDeg
                rotationX = anim.rotationXDeg
                alpha = anim.alpha
                cameraDistance = 12f * density.density
            }
            .clip(RoundedCornerShape(pillCornerDp))
            .then(
                if (caption.hasBackgroundPill) {
                    Modifier.background(Color(caption.backgroundPillArgb))
                } else Modifier
            )
            .then(
                if (isSelected) {
                    Modifier.border(1.5.dp, CinemaAmber, RoundedCornerShape(pillCornerDp))
                } else Modifier
            )
            .clickable { onSelect() }
            .padding(horizontal = pillPadH, vertical = pillPadV)
            .testTag("stage_caption_${caption.id}"),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                if (kotlin.math.abs(anim.glitchOffsetPx) > 0.6f) {
                    Text(
                        text = displayedText,
                        style = TextStyle(
                            fontFamily = fontFamily,
                            fontSize = renderedFontSp.sp,
                            lineHeight = (renderedFontSp * 1.18f).sp,
                            color = Color(0xAA00F0FF),
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        ),
                        modifier = Modifier.graphicsLayer { translationX = -anim.glitchOffsetPx }
                    )
                    Text(
                        text = displayedText,
                        style = TextStyle(
                            fontFamily = fontFamily,
                            fontSize = renderedFontSp.sp,
                            lineHeight = (renderedFontSp * 1.18f).sp,
                            color = Color(0xAAFF2E93),
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        ),
                        modifier = Modifier.graphicsLayer { translationX = anim.glitchOffsetPx }
                    )
                }
                Text(
                    text = annotated,
                    style = TextStyle(
                        fontFamily = fontFamily,
                        fontSize = renderedFontSp.sp,
                        lineHeight = (renderedFontSp * 1.18f).sp,
                        textAlign = TextAlign.Center,
                        shadow = Shadow(
                            color = Color(caption.strokeColorArgb).copy(alpha = 0.9f),
                            offset = Offset(0f, (renderedFontSp * 0.08f).coerceIn(0.8f, 3f)),
                            blurRadius = ((renderedFontSp * 0.22f) + anim.blurRadiusDp * 1.8f).coerceIn(2f, 28f)
                        )
                    )
                )
            }
            if (caption.showDualLanguage && caption.secondaryText.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = caption.secondaryText,
                    style = TextStyle(
                        fontFamily = fontFamily,
                        fontSize = secondaryFontSp.sp,
                        lineHeight = (secondaryFontSp * 1.18f).sp,
                        color = Color(caption.highlightColorArgb).copy(alpha = 0.95f),
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        shadow = Shadow(
                            color = Color(caption.strokeColorArgb).copy(alpha = 0.9f),
                            offset = Offset(0f, 1.2f),
                            blurRadius = 3f
                        )
                    )
                )
            }
        }
    }
}

@Composable
private fun SafeZoneGuideOverlay(zone: SafeZoneOverlay) {
    val topFrac = when (zone) {
        SafeZoneOverlay.TIKTOK -> 0.13f
        SafeZoneOverlay.REELS -> 0.12f
        SafeZoneOverlay.SHORTS -> 0.11f
        SafeZoneOverlay.YOUTUBE -> 0.10f
        SafeZoneOverlay.NONE -> 0f
    }
    val bottomFrac = when (zone) {
        SafeZoneOverlay.TIKTOK -> 0.24f
        SafeZoneOverlay.REELS -> 0.22f
        SafeZoneOverlay.SHORTS -> 0.21f
        SafeZoneOverlay.YOUTUBE -> 0.17f
        SafeZoneOverlay.NONE -> 0f
    }
    val leftRailFrac = when (zone) {
        SafeZoneOverlay.YOUTUBE -> 0.05f
        else -> 0f
    }
    val rightRailFrac = when (zone) {
        SafeZoneOverlay.TIKTOK -> 0.17f
        SafeZoneOverlay.REELS -> 0.15f
        SafeZoneOverlay.SHORTS -> 0.16f
        SafeZoneOverlay.YOUTUBE -> 0.06f
        SafeZoneOverlay.NONE -> 0f
    }
    Box(modifier = Modifier.fillMaxSize().testTag("safe_zone_hud_${zone.name.lowercase()}")) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val topY = size.height * topFrac
            val bottomY = size.height * (1f - bottomFrac)
            val leftX = size.width * leftRailFrac
            val rightX = size.width * (1f - rightRailFrac)
            val tint = Color(0xFFEF4444).copy(alpha = 0.16f)
            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)

            drawRect(tint, Offset.Zero, Size(size.width, topY))
            drawRect(tint, Offset(0f, bottomY), Size(size.width, size.height - bottomY))
            if (leftX > 0f) {
                drawRect(tint, Offset(0f, topY), Size(leftX, (bottomY - topY).coerceAtLeast(0f)))
            }
            drawRect(tint, Offset(rightX, topY), Size(size.width - rightX, (bottomY - topY).coerceAtLeast(0f)))

            // YouTube bottom-right channel watermark / end-card corner reserve
            if (zone == SafeZoneOverlay.YOUTUBE) {
                val wmW = size.width * 0.10f
                val wmH = size.height * 0.11f
                drawRect(
                    color = Color(0xFFEF4444).copy(alpha = 0.24f),
                    topLeft = Offset((rightX - wmW).coerceAtLeast(leftX), (bottomY - wmH).coerceAtLeast(topY)),
                    size = Size(wmW, wmH)
                )
            }

            val boxLeft = (leftX + if (leftX > 0f) 0f else 8f)
            val boxWidth = (rightX - boxLeft - if (leftX > 0f) 0f else 4f).coerceAtLeast(10f)
            drawRect(
                color = CinemaAmber.copy(alpha = 0.75f),
                topLeft = Offset(boxLeft, topY),
                size = Size(boxWidth, (bottomY - topY).coerceAtLeast(10f)),
                style = Stroke(width = 1.5.dp.toPx(), pathEffect = dash)
            )
        }
        Text(
            text = "${zone.label} Safe Zone",
            style = MaterialTheme.typography.labelSmall,
            color = CinemaAmber,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(ObsidianBg.copy(alpha = 0.78f))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun InteractiveOverlayNode(
    overlay: OverlayLayer,
    isSelected: Boolean,
    playheadMs: Long,
    seekNonce: Long,
    isPlaying: Boolean,
    globalMuteAllVideos: Boolean = false,
    useProxiesForPreview: Boolean = true,
    textMotionReplayNonce: Int,
    stageWidthPx: Float,
    stageHeightPx: Float,
    availableFonts: List<StudioFont>,
    onSelect: () -> Unit,
    onBeginGesture: () -> Unit,
    onTransform: (Float, Float, Float, Float) -> Unit,
    onEndGesture: () -> Unit,
    onDelete: () -> Unit,
    onRegisterVideoTexture: (TextureView?) -> Unit = {}
) {
    val latestOverlay by rememberUpdatedState(overlay)
    val latestStageW by rememberUpdatedState(stageWidthPx)
    val latestStageH by rememberUpdatedState(stageHeightPx)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestOnBeginGesture by rememberUpdatedState(onBeginGesture)
    val latestOnTransform by rememberUpdatedState(onTransform)
    val latestOnEndGesture by rememberUpdatedState(onEndGesture)

    val auditionProgress = remember(overlay.id) { Animatable(1f) }
    var isAuditioning by remember(overlay.id) { mutableStateOf(false) }

    LaunchedEffect(overlay.textMotionPreset, textMotionReplayNonce) {
        if (overlay.type == OverlayType.TEXT &&
            overlay.textMotionPreset != TextMotionPreset.NONE &&
            textMotionReplayNonce > 0 &&
            !isPlaying
        ) {
            isAuditioning = true
            auditionProgress.snapTo(0f)
            val durMs = overlay.textMotionDurationMs.toInt().coerceIn(300, 2500)
            if (overlay.textMotionPreset == TextMotionPreset.POP_SPRING) {
                auditionProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow
                    )
                )
            } else {
                auditionProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = durMs, easing = LinearEasing)
                )
            }
            isAuditioning = false
        }
    }

    val textMotionFrame: TextMotionFrame? = if (overlay.type == OverlayType.TEXT &&
        (overlay.textMotionPreset != TextMotionPreset.NONE || overlay.exitMotionPreset != TextMotionPreset.NONE)
    ) {
        if (isAuditioning && !isPlaying) {
            TextMotionEvaluator.evaluate(
                preset = overlay.textMotionPreset,
                fullText = overlay.text.ifBlank { "Title" },
                rawProgress = auditionProgress.value
            )
        } else {
            TextMotionEvaluator.evaluateAtTimelineMs(overlay, playheadMs)
        }
    } else null

    val animatedOverlayTransform = remember(overlay, playheadMs) {
        KeyframeEvaluator.evaluateOverlay(overlay, playheadMs)
    }
    val effectiveScale = animatedOverlayTransform.scale * (textMotionFrame?.scale ?: 1f)
    val effectiveRotation = animatedOverlayTransform.rotationDegrees + (textMotionFrame?.rotationDegrees ?: 0f)
    val latestScale by rememberUpdatedState(effectiveScale)
    val latestRotation by rememberUpdatedState(effectiveRotation)

    val pxOffsetX = ((animatedOverlayTransform.offsetX + (textMotionFrame?.offsetXFraction ?: 0f)) * stageWidthPx).roundToInt()
    val pxOffsetY = ((animatedOverlayTransform.offsetY + (textMotionFrame?.offsetYFraction ?: 0f)) * stageHeightPx).roundToInt()

    val overlayLocalMs = (playheadMs - overlay.startTimeMs).coerceIn(0L, overlay.durationMs)
    val flipX = if (overlay.flipHorizontal) -1f else 1f
    val flipY = if (overlay.flipVertical) -1f else 1f
    val fullFillBoost = if (overlay.fullFrameFill) 1.22f else 1f

    Box(
        modifier = Modifier
            .offset { IntOffset(pxOffsetX, pxOffsetY) }
            .then(
                if (overlay.crop.isActive) Modifier.clip(CropRectClipShape(overlay.crop)) else Modifier
            )
            .applyMaskPreview(overlay.mask, overlayLocalMs)
            .graphicsLayer {
                scaleX = effectiveScale * fullFillBoost * flipX
                scaleY = effectiveScale * fullFillBoost * flipY
                rotationZ = effectiveRotation
                alpha = (animatedOverlayTransform.opacity * (textMotionFrame?.alpha ?: 1f)).coerceIn(0f, 1f)
            }
            .then(
                if (isSelected) {
                    Modifier
                        .border(1.5.dp, CinemaAmber, RoundedCornerShape(8.dp))
                        .padding(6.dp)
                } else {
                    Modifier.padding(6.dp)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        when (overlay.type) {
            OverlayType.TEXT -> {
                val fontFamily = remember(overlay.fontId, availableFonts) {
                    FontResolver.resolveComposeFont(overlay.fontId, availableFonts)
                }
                val baseText = remember(overlay.text, overlay.isUppercase) {
                    val raw = overlay.text.ifBlank { "Title" }
                    if (overlay.isUppercase) raw.uppercase() else raw
                }
                val displayedText = remember(baseText, textMotionFrame) {
                    if (textMotionFrame != null) {
                        TextMotionEvaluator.sliceVisibleText(baseText, textMotionFrame)
                    } else {
                        baseText
                    }
                }
                val extraLetterSpacing = ((textMotionFrame?.letterSpacingSp ?: 0f) + overlay.letterSpacingSp).sp
                val textAlign = when (overlay.textAlignment) {
                    0 -> TextAlign.Start
                    2 -> TextAlign.End
                    else -> TextAlign.Center
                }
                val colAlign = when (overlay.textAlignment) {
                    0 -> Alignment.Start
                    2 -> Alignment.End
                    else -> Alignment.CenterHorizontally
                }
                val fontWeight = if (overlay.isBold) FontWeight.Bold else FontWeight.Normal
                val fontStyle = if (overlay.isItalic) FontStyle.Italic else FontStyle.Normal
                val textShadow = if (overlay.hasDropShadow) {
                    Shadow(
                        color = Color.Black.copy(alpha = 0.85f),
                        offset = Offset(0f, 4f),
                        blurRadius = 10f
                    )
                } else null

                val bgMod = if (overlay.hasBackground) {
                    Modifier
                        .clip(RoundedCornerShape(overlay.cornerRadiusDp.coerceIn(0f, 28f).dp))
                        .background(Color(overlay.backgroundColorArgb))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                } else {
                    Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                }

                Column(
                    modifier = bgMod,
                    horizontalAlignment = colAlign
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (overlay.hasStroke) {
                            Text(
                                text = displayedText,
                                style = TextStyle(
                                    fontFamily = fontFamily,
                                    fontSize = overlay.fontSizeSp.sp,
                                    fontWeight = fontWeight,
                                    fontStyle = fontStyle,
                                    letterSpacing = extraLetterSpacing,
                                    color = Color(overlay.strokeColorArgb),
                                    drawStyle = Stroke(
                                        width = overlay.strokeWidthPx.coerceIn(1f, 18f),
                                        join = StrokeJoin.Round
                                    ),
                                    textAlign = textAlign
                                )
                            )
                        }
                        Text(
                            text = displayedText,
                            style = TextStyle(
                                fontFamily = fontFamily,
                                fontSize = overlay.fontSizeSp.sp,
                                fontWeight = fontWeight,
                                fontStyle = fontStyle,
                                letterSpacing = extraLetterSpacing,
                                color = Color(overlay.textColorArgb),
                                shadow = textShadow,
                                textAlign = textAlign
                            )
                        )
                    }
                    if (overlay.subtitle.isNotBlank()) {
                        Text(
                            text = if (overlay.isUppercase) overlay.subtitle.uppercase() else overlay.subtitle,
                            style = TextStyle(
                                fontFamily = fontFamily,
                                fontSize = (overlay.fontSizeSp * 0.48f).coerceIn(11f, 26f).sp,
                                fontWeight = FontWeight.Medium,
                                fontStyle = fontStyle,
                                letterSpacing = extraLetterSpacing,
                                color = Color(overlay.textColorArgb).copy(alpha = 0.88f),
                                shadow = textShadow,
                                textAlign = textAlign
                            ),
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
            OverlayType.IMAGE -> {
                val ctx = LocalContext.current
                var cutoutImg by remember(overlay.id) { mutableStateOf<ImageBitmap?>(null) }
                LaunchedEffect(overlay.id, overlay.imageUri, overlay.aiCutout) {
                    if (!overlay.aiCutout.enabled || overlay.imageUri.isNullOrBlank()) {
                        cutoutImg = null
                    } else {
                        val raw = withContext(Dispatchers.IO) {
                            runCatching {
                                val uri = Uri.parse(overlay.imageUri)
                                val input = if (uri.scheme == "file" && uri.path != null) {
                                    File(uri.path!!).inputStream()
                                } else {
                                    ctx.contentResolver.openInputStream(uri)
                                }
                                input?.use { BitmapFactory.decodeStream(it) }
                            }.getOrNull()
                        }
                        if (raw != null) {
                            val processed = SelfieCutoutEngine.applyCutoutToBitmap(ctx, raw, overlay.aiCutout)
                            cutoutImg = processed.asImageBitmap()
                            if (raw !== processed) raw.recycle()
                        } else {
                            cutoutImg = null
                        }
                    }
                }

                val composeBlend = when (overlay.blendMode) {
                    OverlayBlendMode.NORMAL -> BlendMode.SrcOver
                    OverlayBlendMode.SCREEN -> BlendMode.Screen
                    OverlayBlendMode.MULTIPLY -> BlendMode.Multiply
                    OverlayBlendMode.OVERLAY -> BlendMode.Overlay
                    OverlayBlendMode.ADD -> BlendMode.Plus
                    OverlayBlendMode.SOFT_LIGHT -> BlendMode.Softlight
                    OverlayBlendMode.DIFFERENCE -> BlendMode.Difference
                }
                val imgModifier = Modifier
                    .size(132.dp)
                    .then(
                        if (overlay.cornerRadiusDp > 0.5f) {
                            Modifier.clip(RoundedCornerShape(overlay.cornerRadiusDp.dp))
                        } else {
                            Modifier
                        }
                    )
                    .then(
                        if (composeBlend != BlendMode.SrcOver) {
                            Modifier.drawWithContent {
                                val paint = Paint().apply { blendMode = composeBlend }
                                drawContext.canvas.saveLayer(Rect(Offset.Zero, size), paint)
                                drawContent()
                                drawContext.canvas.restore()
                            }
                        } else {
                            Modifier
                        }
                    )
                val readyCutout = cutoutImg
                if (overlay.aiCutout.enabled && readyCutout != null) {
                    Image(
                        bitmap = readyCutout,
                        contentDescription = "AI Cutout image overlay",
                        contentScale = if (overlay.cornerRadiusDp <= 0.5f) ContentScale.Fit else ContentScale.Crop,
                        modifier = imgModifier
                    )
                } else {
                    AsyncImage(
                        model = overlay.imageUri,
                        contentDescription = "PNG or image overlay layer",
                        contentScale = if (overlay.cornerRadiusDp <= 0.5f) ContentScale.Fit else ContentScale.Crop,
                        modifier = imgModifier
                    )
                }
            }
            OverlayType.VIDEO -> {
                ChromaKeyVideoOverlayView(
                    overlay = overlay,
                    playheadMs = playheadMs,
                    seekNonce = seekNonce,
                    isPlaying = isPlaying,
                    globalMuteAllVideos = globalMuteAllVideos,
                    useProxiesForPreview = useProxiesForPreview,
                    stageWidthPx = stageWidthPx,
                    stageHeightPx = stageHeightPx,
                    onRegisterTexture = onRegisterVideoTexture
                )
            }
        }

        // Dedicated transparent gesture capture layer ABOVE TextureView/Image/Text (and BELOW corner handles)
        // Guarantees instant 1-finger drag + 2-finger pinch/rotate + clean onEndGesture() on every overlay type!
        Box(
            modifier = Modifier
                .matchParentSize()
                .testTag("overlay_drag_surface_${overlay.id}")
                .pointerInput(overlay.id) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        var gestureStarted = false
                        var zoomAccum = 1f
                        var rotationAccum = 0f
                        var panAccum = Offset.Zero
                        val touchSlop = (viewConfiguration.touchSlop * 0.45f).coerceAtLeast(3f)

                        try {
                            do {
                                val event = awaitPointerEvent()
                                val canceled = event.changes.any { it.isConsumed }
                                if (!canceled) {
                                    val zoomChange = event.calculateZoom()
                                    val rotationChange = event.calculateRotation()
                                    val panChange = event.calculatePan()

                                    if (!gestureStarted) {
                                        zoomAccum *= zoomChange
                                        rotationAccum += rotationChange
                                        panAccum += panChange

                                        val centroidSize = event.calculateCentroidSize(useCurrent = false)
                                        val zoomMotion = abs(1f - zoomAccum) * centroidSize
                                        val rotationMotion = abs(rotationAccum * Math.PI.toFloat() * centroidSize / 180f)
                                        val panMotion = hypot(panAccum.x.toDouble(), panAccum.y.toDouble()).toFloat()

                                        if (zoomMotion > touchSlop ||
                                            rotationMotion > touchSlop ||
                                            panMotion > touchSlop
                                        ) {
                                            gestureStarted = true
                                            latestOnSelect()
                                            latestOnBeginGesture()
                                        }
                                    }

                                    if (gestureStarted) {
                                        val hasChange = rotationChange != 0f || zoomChange != 1f || panChange != Offset.Zero
                                        if (hasChange) {
                                            val (stageDx, stageDy) = OverlayGestureMath.localPanToStageDelta(
                                                localDx = panChange.x,
                                                localDy = panChange.y,
                                                scale = latestScale,
                                                rotationDegrees = latestRotation
                                            )
                                            latestOnTransform(
                                                stageDx / latestStageW.coerceAtLeast(1f),
                                                stageDy / latestStageH.coerceAtLeast(1f),
                                                zoomChange,
                                                rotationChange
                                            )
                                        }
                                        event.changes.forEach {
                                            if (it.positionChanged()) it.consume()
                                        }
                                    }
                                }
                            } while (!canceled && event.changes.any { it.pressed })

                            if (!gestureStarted) {
                                latestOnSelect()
                            }
                        } finally {
                            if (gestureStarted) {
                                latestOnEndGesture()
                            }
                        }
                    }
                }
        )

        // Single-finger accessible corner handles when selected (delete + scale/rotate)
        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (-12).dp, y = (-12).dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFDC2626))
                    .clickable { onDelete() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Remove overlay",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 12.dp, y = 12.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(CinemaAmber)
                    .pointerInput(overlay.id) {
                        detectDragGestures(
                            onDragStart = { latestOnBeginGesture() },
                            onDragEnd = { latestOnEndGesture() },
                            onDragCancel = { latestOnEndGesture() },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val scaleDelta = 1f + (dragAmount.x + dragAmount.y) * 0.004f
                                val rotDelta = dragAmount.x * 0.25f
                                latestOnTransform(0f, 0f, scaleDelta.coerceIn(0.85f, 1.15f), rotDelta)
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.OpenWith,
                    contentDescription = "Scale and rotate handle",
                    tint = OnAmber,
                    modifier = Modifier.size(14.dp)
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 12.dp, y = (-12).dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(StudioSlate)
                    .border(1.dp, CinemaAmber, CircleShape)
                    .pointerInput(overlay.id) {
                        detectDragGestures(
                            onDragStart = { latestOnBeginGesture() },
                            onDragEnd = { latestOnEndGesture() },
                            onDragCancel = { latestOnEndGesture() },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                latestOnTransform(0f, 0f, 1f, dragAmount.x * 0.6f)
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.RotateRight,
                    contentDescription = "Rotate overlay",
                    tint = CinemaAmber,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

/**
 * Live GPU-accelerated video overlay player backed by Media3's Effect pipeline
 * ([ChromaKeyGlEffect]) rendering onto a transparent, touch-passthrough [TextureView].
 */
@OptIn(UnstableApi::class)
@Composable
private fun ChromaKeyVideoOverlayView(
    overlay: OverlayLayer,
    playheadMs: Long,
    seekNonce: Long,
    isPlaying: Boolean,
    globalMuteAllVideos: Boolean = false,
    useProxiesForPreview: Boolean = true,
    stageWidthPx: Float,
    stageHeightPx: Float,
    onRegisterTexture: (TextureView?) -> Unit = {}
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val uriStr = overlay.previewVideoUri(useProxiesForPreview) ?: return

    val latestPlayheadMs by rememberUpdatedState(playheadMs)
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestOverlay by rememberUpdatedState(overlay)
    val effectiveOverlayMuted = overlay.isVideoMuted || globalMuteAllVideos

    val overlayTrackSelector = remember(overlay.id, uriStr) { DefaultTrackSelector(context) }
    val overlayPlayer = remember(overlay.id, uriStr, overlayTrackSelector) {
        ExoPlayer.Builder(context)
            .setTrackSelector(overlayTrackSelector)
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_ONE
                trackSelectionParameters = trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, effectiveOverlayMuted)
                    .build()
                volume = if (effectiveOverlayMuted) 0f else 1f
                setMediaItem(MediaItem.fromUri(Uri.parse(uriStr)))
                prepare()
            }
    }

    LaunchedEffect(effectiveOverlayMuted) {
        val currentDisabled = overlayPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_AUDIO)
        if (currentDisabled != effectiveOverlayMuted) {
            overlayPlayer.trackSelectionParameters = overlayPlayer.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, effectiveOverlayMuted)
                .build()
        }
        overlayPlayer.volume = if (effectiveOverlayMuted) 0f else 1f
    }

    var textureRef by remember(overlay.id, uriStr) { mutableStateOf<TextureView?>(null) }
    var overlayVideoSize by remember(overlay.id, uriStr) { mutableStateOf(overlayPlayer.videoSize) }
    var lastOverlayDriftSeekMs by remember(overlay.id) { mutableLongStateOf(0L) }

    fun targetOverlayPosMs(ov: OverlayLayer, phMs: Long): Long {
        val srcDur = ov.sourceDurationMs.coerceAtLeast(300L)
        val localMs = (phMs - ov.startTimeMs).coerceAtLeast(0L)
        return (ov.trimStartMs + (localMs % srcDur)).coerceIn(0L, srcDur)
    }

    DisposableEffect(overlay.id, uriStr) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(size: VideoSize) {
                overlayVideoSize = size
                textureRef?.let { tv -> applyCenterCropTransform(tv, size) }
            }
        }
        overlayPlayer.addListener(listener)
        onDispose {
            overlayPlayer.removeListener(listener)
            textureRef?.let { tv -> runCatching { overlayPlayer.clearVideoTextureView(tv) } }
            textureRef = null
            onRegisterTexture(null)
            runCatching { overlayPlayer.release() }
        }
    }

    // Attach / update Media3 ChromaKeyGlEffect whenever chroma-key parameters change
    LaunchedEffect(overlay.chromaKey) {
        val effects = if (overlay.chromaKey.enabled) {
            listOf(
                ChromaKeyGlEffect(
                    settings = overlay.chromaKey,
                    premultiplyAlpha = true
                )
            )
        } else {
            emptyList()
        }
        runCatching {
            overlayPlayer.setVideoEffects(effects)
            val pos = targetOverlayPosMs(latestOverlay, latestPlayheadMs)
            overlayPlayer.seekTo(pos)
        }
    }

    // Deterministic Play / Pause sync for video overlay (never seek-stormed)
    LaunchedEffect(isPlaying, overlay.id) {
        val targetPos = targetOverlayPosMs(latestOverlay, latestPlayheadMs)
        if (isPlaying) {
            if (abs(overlayPlayer.currentPosition - targetPos) > 160L) {
                overlayPlayer.setSeekParameters(SeekParameters.DEFAULT)
                overlayPlayer.seekTo(targetPos)
                lastOverlayDriftSeekMs = SystemClock.elapsedRealtime()
            }
            overlayPlayer.playWhenReady = true
            overlayPlayer.play()
        } else {
            overlayPlayer.playWhenReady = false
            overlayPlayer.pause()
        }
    }

    // Explicit seek / timeline scrub sync
    LaunchedEffect(seekNonce, overlay.startTimeMs, overlay.trimStartMs) {
        val targetPos = targetOverlayPosMs(latestOverlay, latestPlayheadMs)
        overlayPlayer.setSeekParameters(
            if (latestIsPlaying) SeekParameters.DEFAULT else SeekParameters.CLOSEST_SYNC
        )
        overlayPlayer.seekTo(targetPos)
        lastOverlayDriftSeekMs = SystemClock.elapsedRealtime()
    }

    // Gentle drift check during active playback only
    LaunchedEffect(playheadMs, isPlaying) {
        if (isPlaying &&
            overlayPlayer.playbackState == Player.STATE_READY &&
            overlayPlayer.isPlaying
        ) {
            val now = SystemClock.elapsedRealtime()
            val targetPos = targetOverlayPosMs(latestOverlay, playheadMs)
            if (abs(overlayPlayer.currentPosition - targetPos) > 700L &&
                (now - lastOverlayDriftSeekMs) > 950L
            ) {
                lastOverlayDriftSeekMs = now
                overlayPlayer.setSeekParameters(SeekParameters.DEFAULT)
                overlayPlayer.seekTo(targetPos)
            }
        }
    }

    val boxW = with(density) { (stageWidthPx * 0.54f).coerceAtLeast(110f).toDp() }
    val boxH = with(density) { (stageHeightPx * 0.42f).coerceAtLeast(110f).toDp() }

    Box(
        modifier = Modifier
            .width(boxW)
            .height(boxH)
            .clip(RoundedCornerShape(overlay.cornerRadiusDp.dp))
            .testTag("video_overlay_stage_${overlay.id}")
    ) {
        AndroidView(
            factory = { ctx ->
                TextureView(ctx).apply {
                    isOpaque = false
                    isClickable = false
                    isFocusable = false
                    isFocusableInTouchMode = false
                    setOnTouchListener { _, _ -> false }
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                        (v as? TextureView)?.let { tv ->
                            applyCenterCropTransform(tv, overlayPlayer.videoSize)
                        }
                    }
                    overlayPlayer.setVideoTextureView(this)
                    textureRef = this
                    onRegisterTexture(this)
                    applyCenterCropTransform(this, overlayPlayer.videoSize)
                }
            },
            update = { textureView ->
                textureView.isOpaque = false
                applyCenterCropTransform(textureView, overlayVideoSize)
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun EmptyStagePrompt(
    onImportVideo: () -> Unit,
    onImportPhoto: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(CinemaAmber.copy(alpha = 0.14f))
                .border(1.dp, CinemaAmber.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.MovieFilter,
                contentDescription = null,
                tint = CinemaAmber,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Import Media to Begin",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Add videos or photos to your main track",
            style = MaterialTheme.typography.bodySmall,
            color = SilverMuted,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onImportVideo,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CinemaAmber,
                    contentColor = OnAmber
                ),
                modifier = Modifier.testTag("empty_import_video_button")
            ) {
                Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Video", style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = onImportPhoto,
                modifier = Modifier.testTag("empty_import_photo_button")
            ) {
                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Photo", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private fun computeLiveEnvelopeGain(
    localMs: Long,
    durationMs: Long,
    volume: Float,
    isMuted: Boolean,
    fadeInMs: Long,
    fadeOutMs: Long
): Float {
    if (isMuted || volume <= 0.001f) return 0f
    var env = 1f
    if (fadeInMs > 0L && localMs < fadeInMs) {
        env = (localMs.toFloat() / fadeInMs.toFloat()).coerceIn(0f, 1f)
    }
    if (fadeOutMs > 0L && durationMs > 0L) {
        val remaining = (durationMs - localMs).coerceAtLeast(0L)
        if (remaining < fadeOutMs) {
            env = minOf(env, (remaining.toFloat() / fadeOutMs.toFloat()).coerceIn(0f, 1f))
        }
    }
    return (volume * env).coerceIn(0f, 1.5f)
}
