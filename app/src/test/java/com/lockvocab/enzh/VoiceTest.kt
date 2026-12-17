package com.lockvocab.enzh

import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Looper
import android.speech.tts.TextToSpeech
import com.lockvocab.enzh.data.VocabRepository
import com.lockvocab.enzh.util.BilingualTtsHelper
import com.lockvocab.enzh.util.VoiceLibrary
import com.lockvocab.enzh.util.spokenText
import java.time.Duration
import java.util.Locale
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.ShadowTextToSpeech

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VoiceTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val main get() = shadowOf(Looper.getMainLooper())
    private val audio get() = app.getSystemService(AudioManager::class.java)

    @Before fun mediaVolume() { audio.setStreamVolume(AudioManager.STREAM_MUSIC, 5, 0) }

    @Test fun allBuiltInExamplesAndWordsMatchTheCorrectSpokenText() {
        val index = VoiceLibrary(app)
        val entries = VocabRepository(app).getAllVocab()
        assertEquals(30, entries.size)
        val seen = mutableSetOf<Pair<String,Long>>()
        entries.forEach { item ->
            for ((value, chinese) in listOf(item.en to false, item.zh to true,
                item.exampleEn to false, item.exampleZh to true)) {
                val language = if (chinese) "zh" else "en"
                val clip = requireNotNull(index.find(language, spokenText(value, chinese))) { value }
                assertTrue(seen.add(clip.file to clip.offset))
                assertTrue(clip.length > 1000)
                app.assets.openFd(clip.file).use { assertTrue(clip.offset + clip.length <= it.length) }
            }
        }
        assertEquals(120, seen.size)
        assertEquals("你好", spokenText("你好（nǐ hǎo）", true))
        assertNull(index.find("en", "a custom word"))
    }

    @Test fun firstTapWorksOfflineAndNextTapReleasesOldAudio() {
        val players = mutableListOf<MediaPlayer>()
        ShadowMediaPlayer.setCreateListener { player, _ -> players.add(player) }
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(2500, 1) }
        val errors = mutableListOf<String>()
        val speech = BilingualTtsHelper(app) { message, error -> if (error) errors.add(message) }
        speech.speakEnglish("Consistent")
        main.idleFor(Duration.ofMillis(100))
        assertTrue(errors.toString(), players.single().isPlaying)
        speech.speakChinese("每天都要保持一致。 (Měi tiān dōu yào bǎo chí yī zhì.)")
        main.idleFor(Duration.ofMillis(100))
        assertEquals(2, players.size)
        assertEquals(ShadowMediaPlayer.State.END, shadowOf(players.first()).state)
        assertTrue(players.last().isPlaying)
        speech.shutdown()
        assertEquals(ShadowMediaPlayer.State.END, shadowOf(players.last()).state)
        assertTrue(errors.isEmpty())
    }

    @Test fun onlyLatestTapIsSpokenAfterAsyncEngineConnection() {
        ShadowTextToSpeech.addLanguageAvailability(Locale.US)
        ShadowTextToSpeech.addLanguageAvailability(Locale.SIMPLIFIED_CHINESE)
        val speaker = BilingualTtsHelper(app)
        speaker.speakEnglish("morning meeting")
        speaker.speakChinese("你好（nǐ hǎo）", true)
        val engine = shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
        engine.onInitListener.onInit(TextToSpeech.SUCCESS)
        main.idle()
        assertEquals(listOf("你好"), engine.spokenTextList.toList())
        assertEquals(Locale.SIMPLIFIED_CHINESE, engine.currentLanguage)
        speaker.speakEnglish("morning meeting")
        assertEquals("morning meeting", engine.lastSpokenText)
        assertEquals(Locale.US, engine.currentLanguage)
        speaker.shutdown()
        assertTrue(engine.isShutdown)
    }

    @Test fun queuedSpeechDoesNotLeakOntoHomeScreen() {
        val speaker = BilingualTtsHelper(app)
        speaker.speakEnglish("sensitive example")
        val engine = shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
        speaker.shutdown()
        engine.onInitListener.onInit(TextToSpeech.SUCCESS)
        main.idle()
        assertTrue(engine.spokenTextList.isEmpty())
    }

    @Test fun muteAndMissingEngineAreActionable() {
        val errors = mutableListOf<String>()
        val speaker = BilingualTtsHelper(app) { note, error -> if (error) errors.add(note) }
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
        speaker.speakEnglish("Consistent")
        assertTrue(errors.single().contains("âm lượng", ignoreCase = true))
        mediaVolume()
        speaker.speakChinese("谢谢")
        shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance()).onInitListener.onInit(TextToSpeech.ERROR)
        main.idle()
        assertTrue(errors.last().contains("Phát âm"))
        speaker.shutdown()
    }
}
