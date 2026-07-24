package com.example.sharedpreferencesdemo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
//import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.sharedpreferencesdemo.model.DemoSecret
import com.example.sharedpreferencesdemo.model.InspectionResult
import com.example.sharedpreferencesdemo.model.StorageMode
import com.example.sharedpreferencesdemo.storage.StorageLabRepository
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(
        savedInstanceState: Bundle?,
    ) {
        super.onCreate(savedInstanceState)

        val repository =
            StorageLabRepository.getInstance(
                applicationContext,
            )

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    StorageLabScreen(
                        repository = repository,
                    )
                }
            }
        }
    }
}

private data class ModeUiState(
    val status: String = "Not executed",
    val readValue: String = "—",
    val inspection: InspectionResult? = null,
)

@Composable
private fun StorageLabScreen(
    repository: StorageLabRepository,
) {
    val modes = remember {
        StorageMode.values().toList()
    }

    val coroutineScope =
        rememberCoroutineScope()

    val modeStates = remember {
        mutableStateMapOf<StorageMode, ModeUiState>().apply {
            modes.forEach { mode ->
                this[mode] = ModeUiState()
            }
        }
    }

    var isBusy by remember {
        mutableStateOf(false)
    }

    fun updateState(
        mode: StorageMode,
        transform: (ModeUiState) -> ModeUiState,
    ) {
        val current =
            modeStates[mode] ?: ModeUiState()

        modeStates[mode] =
            transform(current)
    }

    fun saveAll() {
        coroutineScope.launch {
            isBusy = true

            try {
                modes.forEach { mode ->
                    updateState(mode) {
                        it.copy(
                            status = "Saving...",
                            inspection = null,
                        )
                    }

                    repository
                        .save(
                            mode = mode,
                            secret = DemoSecret.SAMPLE,
                        )
                        .fold(
                            onSuccess = {
                                updateState(mode) {
                                    it.copy(
                                        status =
                                            "Saved successfully",
                                    )
                                }
                            },
                            onFailure = { error ->
                                updateState(mode) {
                                    it.copy(
                                        status =
                                            error.toUiMessage(),
                                    )
                                }
                            },
                        )
                }
            } finally {
                isBusy = false
            }
        }
    }

    fun readAll() {
        coroutineScope.launch {
            isBusy = true

            try {
                modes.forEach { mode ->
                    updateState(mode) {
                        it.copy(
                            status = "Reading...",
                        )
                    }

                    repository
                        .read(mode)
                        .fold(
                            onSuccess = { secret ->
                                updateState(mode) {
                                    it.copy(
                                        status =
                                            "Read successfully",
                                        readValue =
                                            secret.toDisplayText(),
                                    )
                                }
                            },
                            onFailure = { error ->
                                updateState(mode) {
                                    it.copy(
                                        status =
                                            error.toUiMessage(),
                                    )
                                }
                            },
                        )
                }
            } finally {
                isBusy = false
            }
        }
    }

    fun inspectAll() {
        coroutineScope.launch {
            isBusy = true

            try {
                modes.forEach { mode ->
                    updateState(mode) {
                        it.copy(
                            status =
                                "Inspecting raw file...",
                        )
                    }

                    repository
                        .inspect(
                            mode = mode,
                            expectedToken =
                                DemoSecret.SAMPLE
                                    .refreshToken,
                        )
                        .fold(
                            onSuccess = { result ->
                                updateState(mode) {
                                    it.copy(
                                        status =
                                            "Inspection completed",
                                        inspection = result,
                                    )
                                }
                            },
                            onFailure = { error ->
                                updateState(mode) {
                                    it.copy(
                                        status =
                                            error.toUiMessage(),
                                    )
                                }
                            },
                        )
                }
            } finally {
                isBusy = false
            }
        }
    }

    fun clearAll() {
        coroutineScope.launch {
            isBusy = true

            try {
                modes.forEach { mode ->
                    repository
                        .clear(mode)
                        .fold(
                            onSuccess = {
                                modeStates[mode] =
                                    ModeUiState(
                                        status =
                                            "Demo value cleared",
                                    )
                            },
                            onFailure = { error ->
                                updateState(mode) {
                                    it.copy(
                                        status =
                                            error.toUiMessage(),
                                    )
                                }
                            },
                        )
                }
            } finally {
                isBusy = false
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = 16.dp,
            vertical = 20.dp,
        ),
        verticalArrangement =
            Arrangement.spacedBy(14.dp),
    ) {
        item {
            HeaderSection()
        }

        item {
            ThreatModelCard()
        }

        item {
            DemoPayloadCard()
        }

        item {
            ActionPanel(
                isBusy = isBusy,
                onSaveAll = ::saveAll,
                onReadAll = ::readAll,
                onInspectAll = ::inspectAll,
                onClearAll = ::clearAll,
            )
        }

        items(
            items = modes,
            key = { mode -> mode.name },
        ) { mode ->
            StorageModeCard(
                mode = mode,
                state = modeStates[mode]
                    ?: ModeUiState(),
                filePath =
                    repository.relativePathFor(mode),
            )
        }

        item {
            DemoOrderCard()
        }
    }
}

@Composable
private fun HeaderSection() {
    Column {
        Text(
            text = "Android Secure Storage Lab",
            style =
                MaterialTheme.typography
                    .headlineMedium,
            fontWeight = FontWeight.Bold,
        )

        Spacer(
            modifier = Modifier.height(6.dp),
        )

        Text(
            text =
                "Educational demo — fake credentials only.",
            color =
                MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun ThreatModelCard() {
    Card(
        colors = CardDefaults.cardColors(
            containerColor =
                MaterialTheme.colorScheme
                    .secondaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
        ) {
            Text(
                text = "Threat model",
                style =
                    MaterialTheme.typography
                        .titleMedium,
                fontWeight = FontWeight.Bold,
            )

            Spacer(
                modifier = Modifier.height(8.dp),
            )

            Text(
                text =
                    "Assume the attacker has obtained " +
                            "access to app-private files through " +
                            "debugging, root access, forensic " +
                            "extraction, or an equivalent compromise.",
            )

            Spacer(
                modifier = Modifier.height(8.dp),
            )

            Text(
                text =
                    "This does not mean an ordinary Android " +
                            "app can read another app's sandbox.",
            )
        }
    }
}

@Composable
private fun DemoPayloadCard() {
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
        ) {
            Text(
                text = "Synthetic payload",
                style =
                    MaterialTheme.typography
                        .titleMedium,
                fontWeight = FontWeight.Bold,
            )

            Spacer(
                modifier = Modifier.height(10.dp),
            )

            Text(
                text =
                    DemoSecret.SAMPLE.toDisplayText(),
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

@Composable
private fun ActionPanel(
    isBusy: Boolean,
    onSaveAll: () -> Unit,
    onReadAll: () -> Unit,
    onInspectAll: () -> Unit,
    onClearAll: () -> Unit,
) {
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement =
                Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = if (isBusy) {
                    "Operation in progress..."
                } else {
                    "Lab controls"
                },
                style =
                    MaterialTheme.typography
                        .titleMedium,
                fontWeight = FontWeight.Bold,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement =
                    Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    modifier = Modifier.weight(1f),
                    enabled = !isBusy,
                    onClick = onSaveAll,
                ) {
                    Text("Save All")
                }

                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    enabled = !isBusy,
                    onClick = onReadAll,
                ) {
                    Text("Read All")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement =
                    Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    enabled = !isBusy,
                    onClick = onInspectAll,
                ) {
                    Text("Inspect Files")
                }

                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    enabled = !isBusy,
                    onClick = onClearAll,
                ) {
                    Text("Clear Values")
                }
            }
        }
    }
}

@Composable
private fun StorageModeCard(
    mode: StorageMode,
    state: ModeUiState,
    filePath: String,
) {
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
        ) {
            Text(
                text = mode.title,
                style =
                    MaterialTheme.typography
                        .titleLarge,
                fontWeight = FontWeight.Bold,
            )

            Spacer(
                modifier = Modifier.height(4.dp),
            )

            Text(
                text = mode.description,
            )

            Spacer(
                modifier = Modifier.height(10.dp),
            )

            Text(
                text = "File: $filePath",
                style =
                    MaterialTheme.typography
                        .bodySmall,
                fontFamily = FontFamily.Monospace,
            )

            Spacer(
                modifier = Modifier.height(10.dp),
            )

            Text(
                text = "Status: ${state.status}",
                color =
                    MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
            )

            Spacer(
                modifier = Modifier.height(10.dp),
            )

            Text(
                text = "Value returned to app:",
                fontWeight = FontWeight.Medium,
            )

            Text(
                text = state.readValue,
                fontFamily = FontFamily.Monospace,
            )

            state.inspection?.let { inspection ->
                Spacer(
                    modifier = Modifier.height(14.dp),
                )

                Text(
                    text = "Raw-file inspection",
                    style =
                        MaterialTheme.typography
                            .titleMedium,
                    fontWeight = FontWeight.Bold,
                )

                Spacer(
                    modifier = Modifier.height(6.dp),
                )

                Text(
                    text = if (
                        inspection.tokenVisible
                    ) {
                        "TOKEN VISIBLE IN RAW FILE: YES"
                    } else {
                        "TOKEN VISIBLE IN RAW FILE: NO"
                    },
                    color = if (
                        inspection.tokenVisible
                    ) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    fontWeight = FontWeight.Bold,
                )

                Text(
                    text =
                        "File size: " +
                                "${inspection.fileSizeBytes} bytes",
                )

                Spacer(
                    modifier = Modifier.height(8.dp),
                )

                Text(
                    text = "Raw preview:",
                    fontWeight = FontWeight.Medium,
                )

                Text(
                    text = inspection.rawPreview,
                    style =
                        MaterialTheme.typography
                            .bodySmall,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}

@Composable
private fun DemoOrderCard() {
    Card(
        colors = CardDefaults.cardColors(
            containerColor =
                MaterialTheme.colorScheme
                    .tertiaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
        ) {
            Text(
                text = "Live-demo order",
                style =
                    MaterialTheme.typography
                        .titleMedium,
                fontWeight = FontWeight.Bold,
            )

            Spacer(
                modifier = Modifier.height(8.dp),
            )

            Text("1. Save All")
            Text("2. Inspect Files")
            Text("3. Compare YES / YES / NO")
            Text("4. Read All")
            Text("5. Restart app and Read All again")
        }
    }
}

private fun Throwable.toUiMessage(): String {
    val detail =
        message?.takeIf { it.isNotBlank() }
            ?: "Unknown error"

    return "${javaClass.simpleName}: $detail"
}