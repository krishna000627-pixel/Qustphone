package neth.iecal.questphone.app.screens.etc

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.jeziellago.compose.markdowntext.MarkdownText
import neth.iecal.questphone.backed.fetchUrlContent

@Composable
fun DocumentViewerScreen(url: String) {
    val cs = MaterialTheme.colorScheme
    val isLoading = remember { mutableStateOf(true) }
    val response = remember { mutableStateOf("") }
    val scrollState = rememberScrollState()

    LaunchedEffect(url) {
        response.value = fetchUrlContent(url) ?: "Failed to load [Document]($url)"
        isLoading.value = false
    }

    Scaffold(containerColor = cs.background) { innerPadding ->
        if (isLoading.value) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = cs.primary)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(scrollState)
                    .padding(16.dp)
            ) {
                SettingsSectionCard {
                    MarkdownText(
                        markdown = response.value,
                        style = MaterialTheme.typography.bodyLarge.copy(color = cs.onSurface)
                    )
                }
            }
        }
    }
}