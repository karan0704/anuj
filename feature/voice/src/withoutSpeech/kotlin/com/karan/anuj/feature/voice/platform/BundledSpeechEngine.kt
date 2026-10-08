package com.karan.anuj.feature.voice.platform

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.karan.anuj.core.domain.voice.NameListener
import com.karan.anuj.core.domain.voice.Speech
import com.karan.anuj.core.domain.voice.SpeechEngine
import com.karan.anuj.core.domain.voice.SpeechFailure
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext

/**
 * The on-phone speech engine in a build that leaves its model out. It
 * stands where the real engine stands and answers as the real one does
 * when it finds no model, so the rest of the feature needs no knowledge of
 * which build it is in, and the engine's library is not packed for nothing.
 *
 * The real engine is in `src/withSpeech`; which of the two is compiled is
 * decided by `anuj.speechModel` in gradle.properties.
 */
@Singleton
class BundledSpeechEngine @Inject constructor(
    @ApplicationContext private val context: Context,
) : SpeechEngine, NameListener {

    override fun listen(): Flow<Speech> = unavailable()

    override fun listen(names: List<String>): Flow<Speech> = unavailable()

    /**
     * A build that once had the model left a copy of it on the phone, as
     * large as the model itself. This build can never use it, so it is
     * removed instead of being left to take up room.
     */
    suspend fun removeCopyIfNotBundled() = withContext(Dispatchers.IO) {
        File(context.filesDir, MODEL_FOLDER).deleteRecursively()
        Unit
    }

    /** The microphone permission is still answered for first, as the real engine does, so the user is told the nearer reason. */
    private fun unavailable(): Flow<Speech> {
        val permitted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        return flowOf(Speech.Failed(if (permitted) SpeechFailure.NO_MODEL else SpeechFailure.NO_PERMISSION))
    }

    private companion object {
        /** The folder the real engine copies its model out to; the two must name it alike. */
        const val MODEL_FOLDER = "speech-model"
    }
}
