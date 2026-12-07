package com.lumacut.shared

import com.lumacut.shared.media.AutomatedEditKind
import com.lumacut.shared.media.FfmpegExecutionBackend
import com.lumacut.shared.media.FfmpegKitCommandExecutor
import com.lumacut.shared.media.FfmpegKitMediaCommands
import com.lumacut.shared.media.FfmpegSessionResult
import com.lumacut.shared.media.LocalMediaAnalysisEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

class LocalMediaAnalysisEngineTest {

    @Test
    fun parseFfprobeJson_extracts4KVideoAndStereoAudioMetadata() {
        val sampleJson = """
            {
              "streams": [
                {
                  "index": 0,
                  "codec_type": "video",
                  "codec_name": "hevc",
                  "profile": "Main 10",
                  "width": 3840,
                  "height": 2160,
                  "avg_frame_rate": "30000/1001",
                  "pix_fmt": "yuv420p10le",
                  "color_space": "bt2020nc",
                  "bit_rate": "42000000",
                  "duration": "18.500"
                },
                {
                  "index": 1,
                  "codec_type": "audio",
                  "codec_name": "aac",
                  "sample_rate": "48000",
                  "channels": 2,
                  "channel_layout": "stereo",
                  "bit_rate": "256000",
                  "duration": "18.500"
                }
              ],
              "format": {
                "filename": "/media/scene_4k.mov",
                "format_name": "mov,mp4,m4a,3gp",
                "duration": "18.500",
                "size": "98200000",
                "bit_rate": "42400000"
              }
            }
        """.trimIndent()

        val meta = FfmpegKitMediaCommands.parseFfprobeJson(sampleJson, "/media/scene_4k.mov")

        assertEquals("mov", meta.containerFormat)
        assertEquals(18_500L, meta.durationMs)
        assertEquals("hevc", meta.videoCodec)
        assertEquals("Main 10", meta.videoProfile)
        assertEquals(3840, meta.width)
        assertEquals(2160, meta.height)
        assertTrue(meta.is4KOrHigher)
        assertEquals(29.97f, meta.frameRate, 0.02f)
        assertEquals("yuv420p10le", meta.pixelFormat)
        assertEquals("aac", meta.audioCodec)
        assertEquals(48000, meta.sampleRateHz)
        assertEquals(2, meta.audioChannels)
        assertTrue(meta.hasVideo && meta.hasAudio)
        assertEquals(2, meta.streams.size)
    }

    @Test
    fun parseSceneDetectionLogs_deduplicatesNearbyCutsAndSupportsBothFilters() {
        val logs = """
            [Parsed_showinfo_1 @ 0x1] n:   0 pts:  90000 pts_time:2.100 pos:123
            [Parsed_showinfo_1 @ 0x1] n:   1 pts:  96000 pts_time:2.350 pos:145
            [Parsed_showinfo_1 @ 0x1] n:   2 pts: 300000 pts_time:7.450 pos:678
            lavfi.scd.score: 84.2
            lavfi.scd.time: 12.800
        """.trimIndent()

        val cuts = FfmpegKitMediaCommands.parseSceneDetectionLogs(logs, minGapMs = 750L)

        assertEquals(3, cuts.size)
        assertEquals(2100L, cuts[0].timestampMs)
        assertEquals(7450L, cuts[1].timestampMs)
        assertEquals(12800L, cuts[2].timestampMs)
        assertEquals(0.842f, cuts[2].confidenceScore, 0.01f)
    }

    @Test
    fun computeWaveformFromPcm16Le_producesNormalizedPeaksAndRms() {
        val sampleRate = 8000
        val sampleCount = sampleRate // 1.0s mono
        val buffer = ByteBuffer.allocate(sampleCount * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until sampleCount) {
            val amplitude = if (i < sampleCount / 2) 0.5 else 0.02
            val value = (sin(2.0 * PI * 440.0 * i / sampleRate) * amplitude * 32767.0).toInt().toShort()
            buffer.putShort(value)
        }

        val wf = FfmpegKitMediaCommands.computeWaveformFromPcm16Le(
            pcmBytes = buffer.array(),
            sampleRateHz = sampleRate,
            targetBuckets = 40
        )

        assertEquals(40, wf.peaks.size)
        assertEquals(40, wf.rmsLevels.size)
        assertTrue("First half should be louder than second half", wf.peaks[5] > 0.4f && wf.peaks[30] < 0.05f)
        assertTrue("Peak dB should be around -6 dBFS", wf.peakDb in -7.5f..-4.5f)
    }

    @Test
    fun analyzeMedia_orchestratesMetadataScenesWaveformAndCachesReport() = runBlocking {
        var ffprobeCalls = 0
        var ffmpegCalls = 0

        val fakeExecutor = object : FfmpegKitCommandExecutor {
            override val backend = FfmpegExecutionBackend.FFMPEG_KIT
            override val isAvailable = true

            override suspend fun executeFfprobe(arguments: List<String>): FfmpegSessionResult {
                ffprobeCalls++
                return FfmpegSessionResult(
                    isSuccess = true,
                    returnCode = 0,
                    stdout = """
                        {
                          "streams": [
                            {"index": 0, "codec_type": "video", "codec_name": "h264", "width": 3840, "height": 2160, "avg_frame_rate": "60/1", "duration": "15.0"},
                            {"index": 1, "codec_type": "audio", "codec_name": "aac", "sample_rate": "48000", "channels": 2, "duration": "15.0"}
                          ],
                          "format": {"format_name": "mp4", "duration": "15.0", "size": "55000000"}
                        }
                    """.trimIndent(),
                    backend = backend
                )
            }

            override suspend fun executeFfmpeg(arguments: List<String>): FfmpegSessionResult {
                ffmpegCalls++
                val joined = arguments.joinToString(" ")
                if ("-f s16le" in joined) {
                    val outPath = arguments.last()
                    val pcm = ByteBuffer.allocate(8000 * 2).order(ByteOrder.LITTLE_ENDIAN)
                    repeat(8000) { idx ->
                        val s = (sin(2.0 * PI * 300.0 * idx / 8000.0) * 0.1 * 32767.0).toInt().toShort()
                        pcm.putShort(s)
                    }
                    File(outPath).writeBytes(pcm.array())
                    return FfmpegSessionResult(isSuccess = true, returnCode = 0, backend = backend)
                }
                if ("silencedetect" in joined) {
                    return FfmpegSessionResult(
                        isSuccess = true,
                        returnCode = 0,
                        stderr = "[silencedetect] silence_start: 4.000\n[silencedetect] silence_end: 5.500 | silence_duration: 1.500\n",
                        backend = backend
                    )
                }
                return FfmpegSessionResult(
                    isSuccess = true,
                    returnCode = 0,
                    stderr = "[showinfo] n: 0 pts: 1 pts_time:3.250\n[showinfo] n: 1 pts: 2 pts_time:9.800\n",
                    backend = backend
                )
            }
        }

        val engine = LocalMediaAnalysisEngine(fakeExecutor)
        val report1 = engine.analyzeMedia("/tmp/sample_4k.mp4", waveformBuckets = 32)
        val report2 = engine.analyzeMedia("/tmp/sample_4k.mp4", waveformBuckets = 32)

        assertEquals(FfmpegExecutionBackend.FFMPEG_KIT, report1.backend)
        assertEquals(2, report1.scenes.size)
        assertEquals(1, report1.waveform.silenceRanges.size)
        assertEquals(32, report1.waveform.peaks.size)
        assertTrue(report1.suggestedAutoEdits.any { it.kind == AutomatedEditKind.GENERATE_PROXY })
        assertTrue(report1.suggestedAutoEdits.any { it.kind == AutomatedEditKind.AUTO_SPLIT_SCENE })
        assertTrue(report1.suggestedAutoEdits.any { it.kind == AutomatedEditKind.TRIM_SILENCE })
        assertTrue(report1.suggestedAutoEdits.any { it.kind == AutomatedEditKind.NORMALIZE_LOUDNESS })

        // Verify LRU cache hit prevented duplicate FFmpeg/FFprobe passes
        assertEquals(report1, report2)
        assertEquals(1, ffprobeCalls)
        assertEquals(3, ffmpegCalls)
    }
}
