package com.example.reader

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.data.ReaderBlock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class TtsUiState(
    val isReady: Boolean = false,
    val isPlaying: Boolean = false,
    val currentSentenceIndex: Int = 0,
    val totalSentences: Int = 0,
    val speechRate: Float = 1.0f,
    val detectedLanguage: String = "vi",
    val currentSentencePreview: String = ""
)

class ReaderTtsController(
    context: Context,
    private val onPageFinished: () -> Unit = {}
) : TextToSpeech.OnInitListener {

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext, this)
    private var sentences: List<String> = emptyList()

    private val _state = MutableStateFlow(TtsUiState())
    val state: StateFlow<TtsUiState> = _state.asStateFlow()

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit

                override fun onDone(utteranceId: String?) {
                    val idx = utteranceId?.removePrefix("sent_")?.toIntOrNull() ?: return
                    if (!_state.value.isPlaying) return
                    val next = idx + 1
                    if (next < sentences.size) {
                        speakAt(next)
                    } else {
                        _state.value = _state.value.copy(isPlaying = false)
                        onPageFinished()
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _state.value = _state.value.copy(isPlaying = false)
                }
            })
            _state.value = _state.value.copy(isReady = true)
        }
    }

    fun loadPageBlocks(blocks: List<ReaderBlock>, autoStart: Boolean = false) {
        sentences = extractSentences(blocks)
        val joined = sentences.joinToString(" ")
        val lang = detectLanguage(joined)
        _state.value = _state.value.copy(
            currentSentenceIndex = 0,
            totalSentences = sentences.size,
            detectedLanguage = lang,
            currentSentencePreview = sentences.firstOrNull().orEmpty(),
            isPlaying = autoStart && sentences.isNotEmpty()
        )
        if (autoStart && sentences.isNotEmpty()) {
            speakAt(0)
        }
    }

    fun playPause() {
        if (sentences.isEmpty()) return
        if (_state.value.isPlaying) {
            pause()
        } else {
            _state.value = _state.value.copy(isPlaying = true)
            speakAt(_state.value.currentSentenceIndex.coerceIn(0, sentences.lastIndex))
        }
    }

    fun pause() {
        _state.value = _state.value.copy(isPlaying = false)
        runCatching { tts.stop() }
    }

    fun nextSentence() {
        if (sentences.isEmpty()) return
        val next = (_state.value.currentSentenceIndex + 1).coerceAtMost(sentences.lastIndex)
        if (_state.value.isPlaying) {
            speakAt(next)
        } else {
            _state.value = _state.value.copy(
                currentSentenceIndex = next,
                currentSentencePreview = sentences[next]
            )
        }
    }

    fun previousSentence() {
        if (sentences.isEmpty()) return
        val prev = (_state.value.currentSentenceIndex - 1).coerceAtLeast(0)
        if (_state.value.isPlaying) {
            speakAt(prev)
        } else {
            _state.value = _state.value.copy(
                currentSentenceIndex = prev,
                currentSentencePreview = sentences[prev]
            )
        }
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.6f, 2.0f)
        _state.value = _state.value.copy(speechRate = clamped)
        runCatching { tts.setSpeechRate(clamped) }
        if (_state.value.isPlaying && sentences.isNotEmpty()) {
            speakAt(_state.value.currentSentenceIndex)
        }
    }

    private fun speakAt(index: Int) {
        val text = sentences.getOrNull(index) ?: return
        val lang = detectLanguage(text)
        val locale = if (lang == "vi") Locale.forLanguageTag("vi-VN") else Locale.US
        runCatching {
            tts.language = locale
            tts.setSpeechRate(_state.value.speechRate)
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "sent_$index")
        }
        _state.value = _state.value.copy(
            isPlaying = true,
            currentSentenceIndex = index,
            detectedLanguage = lang,
            currentSentencePreview = text
        )
    }

    fun release() {
        runCatching {
            tts.stop()
            tts.shutdown()
        }
    }

    companion object {
        private val VIETNAMESE_DIACRITIC_REGEX = Regex(
            "[ăâđêôơưàáạảãằắặẳẵầấậẩẫèéẹẻẽềếệểễìíịỉĩòóọỏõồốộổỗờớợởỡùúụủũừứựửữỳýỵỷỹ]",
            RegexOption.IGNORE_CASE
        )

        fun detectLanguage(text: String): String =
            if (VIETNAMESE_DIACRITIC_REGEX.containsMatchIn(text)) "vi" else "en"

        fun extractSentences(blocks: List<ReaderBlock>): List<String> {
            val out = mutableListOf<String>()
            for (block in blocks) {
                when (block) {
                    is ReaderBlock.Heading -> {
                        val cleaned = block.text.trim()
                        if (cleaned.isNotEmpty()) out.add(cleaned)
                    }
                    is ReaderBlock.Paragraph -> splitSentences(block.text, out)
                    is ReaderBlock.Quote -> splitSentences(block.text, out)
                    ReaderBlock.Divider -> Unit
                }
            }
            return out
        }

        private fun splitSentences(text: String, out: MutableList<String>) {
            val parts = text.trim()
                .split(Regex("(?<=[.!?…])\\s+"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            out.addAll(parts)
        }
    }
}
