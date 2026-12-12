package io.generalpawz.lingo

import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.Assume.assumeTrue
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class PronunciationTest {
    @Test fun rejectNetworkMissingAndWrongLanguage() {
        fun voice(tag: String, network: Boolean, features: Set<String> = emptySet()) =
            Voice(tag, java.util.Locale.forLanguageTag(tag), 300, 300, network, features)
        val invalid = setOf(voice("en",false), voice("tr",true),
            voice("tr",false,setOf(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)))
        assertNull(localTurkishVoice(invalid))
        val valid = voice("tr-TR",false)
        assertEquals(valid, localTurkishVoice(invalid + valid))
    }

    @Test fun synthesizeWordAndSentenceOnDevice() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val init = CountDownLatch(1)
        var ready = false
        val engine = TextToSpeech(ctx) { ready = it == TextToSpeech.SUCCESS; init.countDown() }
        try {
            assumeTrue("No TTS engine", init.await(10,TimeUnit.SECONDS) && ready)
            val voice = localTurkishVoice(engine.voices)
            assumeTrue("No installed local Turkish voice", voice != null)
            assertEquals(TextToSpeech.SUCCESS,engine.setVoice(voice!!))
            for (text in listOf("öğrenci", "Bugün okula gidiyorum.")) {
                val file = File.createTempFile("lingo-voice", ".wav", ctx.cacheDir)
                try {
                    var ok = false
                    val spoken = CountDownLatch(1)
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(id: String?) = Unit
                        override fun onDone(id: String?) { ok = true; spoken.countDown() }
                        @Deprecated("Required for older engines")
                        override fun onError(id: String?) { spoken.countDown() }
                    })
                    assertEquals(TextToSpeech.SUCCESS, engine.synthesizeToFile(text, android.os.Bundle(), file, "sample"))
                    assertTrue(spoken.await(15,TimeUnit.SECONDS))
                    assertTrue(ok && file.length() > 1024)
                } finally { file.delete() }
            }
        } finally { engine.shutdown() }
    }
}
