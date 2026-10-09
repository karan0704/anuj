package com.karan.anuj.feature.screentext.platform

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector
import com.karan.anuj.core.domain.screentext.ClipAction
import com.karan.anuj.core.domain.screentext.ClipActionKind
import com.karan.anuj.core.domain.screentext.SaveClipUseCase
import com.karan.anuj.core.domain.screentext.TakenText
import com.karan.anuj.core.domain.screentext.titleOf
import com.karan.anuj.core.domain.task.CreateTaskUseCase
import com.karan.anuj.core.domain.task.TaskDraft
import com.karan.anuj.feature.screentext.R
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * One thing that can be done with text taken from the screen: how its button
 * looks, and what pressing it does. A new kind of button is a new class here
 * and a new entry in [ClipActionKind]; nothing that draws or lists the
 * buttons changes.
 */
interface ClipActionRunner {
    val kind: ClipActionKind

    @get:StringRes
    val label: Int

    val icon: ImageVector

    /**
     * True when pressing the button opens something else on the phone. The frame
     * sits over every other app, so it has to close for that to be seen;
     * otherwise it stays, ready for the next piece of text.
     */
    val opensElsewhere: Boolean get() = false

    /**
     * @param action the stored row for this button, for what the user has set on it
     * @return the string resource of a message to show once it is done, or null when what happened is already plain to see
     */
    suspend fun run(taken: TakenText, action: ClipAction): Int?
}

/** The buttons by kind, for whoever needs to draw one or run one. */
@Singleton
class ClipButtons @Inject constructor(runners: Set<@JvmSuppressWildcards ClipActionRunner>) {
    private val byKind = runners.associateBy { it.kind }

    fun of(kind: ClipActionKind): ClipActionRunner? = byKind[kind]
}

/** The two-sheets "copy" sign, which the small icon set the app ships with does not have. */
private val CopyIcon: ImageVector = materialIcon(name = "Filled.ContentCopy") {
    materialPath {
        moveTo(16f, 1f)
        lineTo(4f, 1f)
        curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
        verticalLineToRelative(14f)
        horizontalLineToRelative(2f)
        lineTo(4f, 3f)
        horizontalLineToRelative(12f)
        close()
        moveTo(19f, 5f)
        lineTo(8f, 5f)
        curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
        verticalLineToRelative(14f)
        curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
        horizontalLineToRelative(11f)
        curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
        lineTo(21f, 7f)
        curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
        close()
        moveTo(19f, 21f)
        lineTo(8f, 21f)
        lineTo(8f, 7f)
        horizontalLineToRelative(11f)
        close()
    }
}

class CopyText @Inject constructor(@ApplicationContext private val context: Context) : ClipActionRunner {
    override val kind = ClipActionKind.COPY
    override val label = R.string.action_copy
    override val icon = CopyIcon

    override suspend fun run(taken: TakenText, action: ClipAction): Int {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText(taken.source.appName, taken.text))
        return R.string.action_copy_done
    }
}

/** Opens the text as a web search, at the address stored on the button's row. */
class SearchText @Inject constructor(@ApplicationContext private val context: Context) : ClipActionRunner {
    override val kind = ClipActionKind.SEARCH
    override val label = R.string.action_search
    override val icon = Icons.Filled.Search
    override val opensElsewhere = true

    override suspend fun run(taken: TakenText, action: ClipAction): Int? {
        val address = action.address.replace(ClipAction.TEXT_MARK, Uri.encode(taken.text))
        return try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            null
        } catch (_: ActivityNotFoundException) {
            R.string.action_search_failed
        }
    }
}

class SaveText @Inject constructor(private val saveClip: SaveClipUseCase) : ClipActionRunner {
    override val kind = ClipActionKind.SAVE
    override val label = R.string.action_save
    override val icon = Icons.Filled.Star

    override suspend fun run(taken: TakenText, action: ClipAction): Int? =
        saveClip(taken)?.let { R.string.action_save_done }
}

/** Puts the text in the Inbox as a thought to sort later: its first line is the name, the rest is the description. */
class TextToInbox @Inject constructor(
    @ApplicationContext private val context: Context,
    private val createTask: CreateTaskUseCase,
) : ClipActionRunner {
    override val kind = ClipActionKind.INBOX
    override val label = R.string.action_inbox
    override val icon = Icons.AutoMirrored.Filled.List

    override suspend fun run(taken: TakenText, action: ClipAction): Int? {
        val from = taken.source.appName.takeIf { it.isNotEmpty() }?.let { context.getString(R.string.action_inbox_from, it) }
        val description = listOfNotNull(taken.text, from).joinToString("\n\n")
        return createTask(TaskDraft(name = titleOf(taken.text), description = description), LocalDate.now())
            ?.let { R.string.action_inbox_done }
    }
}

class ShareText @Inject constructor(@ApplicationContext private val context: Context) : ClipActionRunner {
    override val kind = ClipActionKind.SHARE
    override val label = R.string.action_share
    override val icon = Icons.Filled.Share
    override val opensElsewhere = true

    override suspend fun run(taken: TakenText, action: ClipAction): Int? {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, taken.text)
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return null
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class ScreenTextModule {
    @Binds @IntoSet
    abstract fun copy(runner: CopyText): ClipActionRunner

    @Binds @IntoSet
    abstract fun search(runner: SearchText): ClipActionRunner

    @Binds @IntoSet
    abstract fun save(runner: SaveText): ClipActionRunner

    @Binds @IntoSet
    abstract fun inbox(runner: TextToInbox): ClipActionRunner

    @Binds @IntoSet
    abstract fun share(runner: ShareText): ClipActionRunner
}
