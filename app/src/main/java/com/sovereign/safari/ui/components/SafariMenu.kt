package com.sovereign.safari.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.sovereign.safari.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafariMenu(
    onAction: (MenuAction) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 32.dp)
        ) {
            item { MenuHeader("File") }
            items(fileActions) { MenuItem(it, onAction) }
            
            item { MenuHeader("View") }
            items(viewActions) { MenuItem(it, onAction) }

            item { MenuHeader("Browser") }
            items(browserActions) { MenuItem(it, onAction) }
        }
    }
}

@Composable
fun MenuHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

@Composable
fun MenuItem(item: MenuActionItem, onAction: (MenuAction) -> Unit) {
    ListItem(
        headlineContent = { Text(item.label) },
        leadingContent = { 
            Icon(
                painter = painterResource(id = item.iconRes), 
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp)
            ) 
        },
        modifier = Modifier.clickable { onAction(item.action) }
    )
}

data class MenuActionItem(val label: String, val iconRes: Int, val action: MenuAction)

sealed class MenuAction {
    object NewTab : MenuAction()
    object DesktopSite : MenuAction()
    object Reload : MenuAction()
    object GoBack : MenuAction()
    object GoForward : MenuAction()
    object Settings : MenuAction()
}

val fileActions = listOf(
    MenuActionItem("New Tab", R.drawable.ic_add, MenuAction.NewTab)
)

val viewActions = listOf(
    MenuActionItem("Desktop Site", R.drawable.ic_tabs, MenuAction.DesktopSite),
    MenuActionItem("Reload", R.drawable.ic_refresh, MenuAction.Reload)
)

val browserActions = listOf(
    MenuActionItem("Back", R.drawable.ic_back, MenuAction.GoBack),
    MenuActionItem("Forward", R.drawable.ic_forward, MenuAction.GoForward),
    MenuActionItem("Settings", R.drawable.ic_settings, MenuAction.Settings)
)
