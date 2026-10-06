package com.karan.anuj.feature.screentext.platform

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.os.RemoteException
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.SpeechRecognizer

/**
 * What the phone looks for when it lists the apps that can be its assistant.
 * It has nothing to do itself: holding the power button makes the phone start
 * a session, and the session is where the work is.
 */
class AnujAssistService : VoiceInteractionService()

/** Started by the phone each time the assistant is called for. */
class AnujAssistSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession = TakeTextSession(this)
}

/**
 * The phone makes its assistant its speech service as well, so other apps'
 * microphone buttons would start asking Anuj to turn speech into text. Anuj
 * does not do that for other apps, so every request is handed to the first
 * other speech service on the phone and its answers are handed back.
 */
class PassedOnSpeechService : RecognitionService() {

    private var recognizer: SpeechRecognizer? = null

    override fun onStartListening(intent: Intent, callback: Callback) {
        val other = otherSpeechService()
        if (other == null) {
            callback.tell { error(SpeechRecognizer.ERROR_CLIENT) }
            return
        }
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this, other).apply {
            setRecognitionListener(HandBack(callback))
            startListening(intent)
        }
    }

    override fun onStopListening(callback: Callback) {
        recognizer?.stopListening()
    }

    override fun onCancel(callback: Callback) {
        recognizer?.cancel()
    }

    override fun onDestroy() {
        recognizer?.destroy()
        recognizer = null
        super.onDestroy()
    }

    private fun otherSpeechService(): ComponentName? =
        packageManager.queryIntentServices(Intent(SERVICE_INTERFACE), 0)
            .map { it.serviceInfo }
            .firstOrNull { it.packageName != packageName }
            ?.let { ComponentName(it.packageName, it.name) }
}

/** The app that asked may have gone away by the time an answer comes; that answer is simply dropped. */
private inline fun RecognitionService.Callback.tell(what: RecognitionService.Callback.() -> Unit) {
    try {
        what()
    } catch (_: RemoteException) {
        return
    }
}

/** Passes everything the real speech service says back to the app that asked. */
private class HandBack(private val callback: RecognitionService.Callback) : RecognitionListener {
    override fun onReadyForSpeech(params: Bundle?) = callback.tell { readyForSpeech(params) }
    override fun onBeginningOfSpeech() = callback.tell { beginningOfSpeech() }
    override fun onRmsChanged(rmsdB: Float) = callback.tell { rmsChanged(rmsdB) }
    override fun onBufferReceived(buffer: ByteArray?) = callback.tell { bufferReceived(buffer) }
    override fun onEndOfSpeech() = callback.tell { endOfSpeech() }
    override fun onError(error: Int) = callback.tell { error(error) }
    override fun onResults(results: Bundle?) = callback.tell { results(results) }
    override fun onPartialResults(partialResults: Bundle?) = callback.tell { partialResults(partialResults) }
    override fun onEvent(eventType: Int, params: Bundle?) = Unit
}
