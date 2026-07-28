package com.sovereign.safari.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.sovereign.safari.BrowserViewModel
import com.sovereign.safari.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: BrowserViewModel,
    onBack: () -> Unit
) {
    val searchEngine by viewModel.searchEngine.collectAsState()
    val homepage by viewModel.homepage.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_back),
                            contentDescription = "Back",
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(modifier = Modifier.padding(paddingValues)) {
            item { SettingHeader("General") }
            item { SettingItem("Homepage", homepage) {} }

            item { SettingHeader("Search") }
            item { SearchEngineSelector(searchEngine) { viewModel.updateSearchEngine(it) } }

            item { SettingHeader("Privacy") }
            item { SettingItem("Clear History", "All time") {} }
            item { SettingItem("Block Third-Party Cookies", "Enabled") {} }
        }
    }
}

@Composable
fun SettingHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(16.dp)
    )
}

@Composable
fun SettingItem(title: String, subtitle: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        modifier = Modifier.clickable(onClick = onClick)
    )
}

@Composable
fun SearchEngineSelector(current: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val engines = listOf("Google", "DuckDuckGo", "Bing", "Yahoo")

    ListItem(
        headlineContent = { Text("Search Engine") },
        supportingContent = { Text(current) },
        modifier = Modifier.clickable { expanded = true }
    )

    if (expanded) {
        AlertDialog(
            onDismissRequest = { expanded = false },
            title = { Text("Select Search Engine") },
            text = {
                Column {
                    engines.forEach { engine ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { 
                                    onSelect(engine)
                                    expanded = false 
                                }
                                .padding(16.dp)
                        ) {
                            Text(engine)
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }
}
