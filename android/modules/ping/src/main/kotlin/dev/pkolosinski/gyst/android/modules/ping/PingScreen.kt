package dev.pkolosinski.gyst.android.modules.ping

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.powersync.PowerSyncDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Composable
fun PingScreen(database: PowerSyncDatabase, modifier: Modifier = Modifier) {
    val repository = remember(database) { PingRepository(database) }
    val pings by remember(repository) {
        repository.pings.map { Result.success(it) }.catch { emit(Result.failure(it)) }
    }.collectAsStateWithLifecycle(initialValue = null)
    val sync by remember(repository) {
        repository.sync.catch { emit(PingSync.Unavailable) }
    }.collectAsStateWithLifecycle(initialValue = PingSync.Connecting)
    val scope = rememberCoroutineScope()
    var label by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }

    fun write(action: suspend () -> Unit) {
        if (saving) return
        saving = true
        saveFailed = false
        scope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                saveFailed = true
            } finally {
                saving = false
            }
        }
    }

    PingContent(
        pings = pings,
        sync = sync,
        label = label,
        editing = !saving && pings?.isSuccess == true,
        saveFailed = saveFailed,
        onLabelChange = { label = it },
        onAdd = {
            val newLabel = label.trim()
            if (newLabel.isNotEmpty()) {
                write {
                    repository.add(newLabel)
                    label = ""
                }
            }
        },
        onToggle = { id, done -> write { repository.setDone(id, done) } },
        onDelete = { id -> write { repository.delete(id) } },
        modifier = modifier,
    )
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun PingContent(
    pings: Result<List<Ping>>?,
    sync: PingSync,
    label: String = "",
    editing: Boolean = true,
    saveFailed: Boolean = false,
    onLabelChange: (String) -> Unit = {},
    onAdd: () -> Unit = {},
    onToggle: (String, Boolean) -> Unit = { _, _ -> },
    onDelete: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val rows = pings?.getOrNull().orEmpty()
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp)
            .semantics { testTagsAsResourceId = true },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Pings", style = MaterialTheme.typography.headlineMedium)
        Surface(
            shape = CircleShape,
            color = if (sync ==
                PingSync.Synced
            ) {
                colors.secondaryContainer
            } else {
                colors.surfaceVariant
            },
            contentColor = if (sync ==
                PingSync.Synced
            ) {
                colors.onSecondaryContainer
            } else {
                colors.onSurfaceVariant
            },
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Text(sync.label, Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = label,
                onValueChange = onLabelChange,
                enabled = editing,
                label = { Text("New ping") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("new_ping"),
            )
            Button(onClick = onAdd, enabled = editing && label.isNotBlank()) { Text("Add") }
        }
        if (saveFailed) Text("Couldn't save the change. Try again.", color = colors.error)
        when {
            pings == null -> Text("Loading pings…")

            pings.isFailure -> Text(
                "Couldn't load pings. Reopen the app to try again.",
                color = colors.error,
            )

            rows.isEmpty() -> Text("No pings yet.")
        }
        LazyColumn {
            items(rows, key = { it.id }) { ping ->
                HorizontalDivider()
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = ping.done,
                        onCheckedChange = { checked -> onToggle(ping.id, checked) },
                        enabled = editing,
                        modifier = Modifier.semantics {
                            contentDescription = "Done: ${ping.label}"
                        },
                    )
                    Text(
                        ping.label,
                        Modifier.weight(1f),
                        textDecoration = if (ping.done) TextDecoration.LineThrough else null,
                    )
                    TextButton(
                        onClick = { onDelete(ping.id) },
                        enabled = editing,
                        modifier = Modifier.semantics {
                            contentDescription = "Delete: ${ping.label}"
                        },
                    ) { Text("Delete") }
                }
            }
        }
    }
}
