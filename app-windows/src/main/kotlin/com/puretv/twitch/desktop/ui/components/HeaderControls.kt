package com.puretv.twitch.desktop.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.puretv.twitch.core.model.ChannelInfo
import com.puretv.twitch.desktop.ui.theme.PureTvMotion
import com.puretv.twitch.desktop.ui.theme.PureTvTheme

@Composable
internal fun AppearanceSwitch(dark: Boolean, onDarkChange: (Boolean) -> Unit) {
    val c = PureTvTheme.colors
    val thumb by animateDpAsState(if (dark) 29.dp else 3.dp, PureTvMotion.move(), label = "appearanceThumb")
    Box(
        modifier = Modifier.size(58.dp, 32.dp)
            .background(c.surface, CircleShape)
            .border(1.dp, c.outlineVariant, CircleShape)
            .semantics { contentDescription = "Dark mode" }
            .toggleable(value = dark, role = Role.Switch, onValueChange = onDarkChange)
            .handCursor(),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.offset(x = thumb).size(26.dp).background(Color(0xFF7331CA), CircleShape))
        Row(Modifier.matchParentSize(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.LightMode, null, tint = if (dark) c.onSurfaceVariant else Color.White, modifier = Modifier.size(14.dp))
            Icon(Icons.Outlined.DarkMode, null, tint = if (dark) Color.White else c.onSurfaceVariant, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
internal fun ProfileMenu(
    profile: ChannelInfo?,
    signedIn: Boolean,
    onSettings: () -> Unit,
    onAccount: () -> Unit,
    railExpanded: Boolean,
    onToggleRail: () -> Unit,
    onNewWindow: () -> Unit,
) {
    val c = PureTvTheme.colors
    var open by remember { mutableStateOf(false) }
    Box {
        Box(
            modifier = Modifier.size(34.dp)
                .semantics {
                    contentDescription = "Profile"
                }
                .clickable(role = Role.Button, onClick = { open = !open })
                .handCursor(),
            contentAlignment = Alignment.Center,
        ) {
            if (profile != null) {
                Avatar(profile.displayName, profile.profileImageUrl, size = 28)
            } else {
                Icon(ExpressiveIcons.AccountOutlined, null, tint = c.onSurfaceVariant, modifier = Modifier.size(28.dp))
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Settings") },
                leadingIcon = { Icon(ExpressiveIcons.SettingsOutlined, null) },
                onClick = {
                    open = false
                    onSettings()
                },
            )
            DropdownMenuItem(
                text = { Text(if (signedIn) "Account" else "Sign in") },
                leadingIcon = { Icon(ExpressiveIcons.AccountOutlined, null) },
                onClick = {
                    open = false
                    onAccount()
                },
            )
            DropdownMenuItem(
                text = { Text(if (railExpanded) "Collapse sidebar" else "Expand sidebar") },
                leadingIcon = { Icon(ExpressiveIcons.Menu, null) },
                onClick = {
                    open = false
                    onToggleRail()
                },
            )
            DropdownMenuItem(
                text = { Text("New window") },
                leadingIcon = { Icon(ExpressiveIcons.OpenInNew, null) },
                onClick = {
                    open = false
                    onNewWindow()
                },
            )
        }
    }
}
