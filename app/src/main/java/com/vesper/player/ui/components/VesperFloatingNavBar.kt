package com.vesper.player.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vesper.player.ui.VesperTab
import com.vesper.player.ui.theme.LocalAppearanceSettings
import com.vesper.player.ui.theme.LocalVesperTokens
import com.vesper.player.ui.theme.VesperMotion

@Composable
fun VesperFloatingNavBar(
    selectedTab: VesperTab,
    onSelectTab: (VesperTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val appearance = LocalAppearanceSettings.current

    VesperGlassSurface(
        modifier = modifier.height(56.dp),
        shape = RoundedCornerShape(50),
        elevated = true
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            VesperTab.entries.forEach { tab ->
                NavTabItem(
                    tab = tab,
                    isSelected = tab == selectedTab,
                    reduceMotion = appearance.reduceMotion,
                    onClick = { onSelectTab(tab) }
                )
            }
        }
    }
}

@Composable
private fun NavTabItem(
    tab: VesperTab,
    isSelected: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit
) {
    val tokens = LocalVesperTokens.current
    val interactionSource = remember { MutableInteractionSource() }

    val iconAlpha by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0.56f,
        animationSpec = if (reduceMotion) snap() else VesperMotion.navSpring(),
        label = "navIconAlpha"
    )

    val dotSize by animateDpAsState(
        targetValue = if (isSelected) 4.dp else 0.dp,
        animationSpec = if (reduceMotion) snap() else VesperMotion.navSpring(),
        label = "navDotSize"
    )

    val icon = tabIcon(tab, isSelected)
    val contentTint = if (isSelected) tokens.textPrimary else tokens.textSecondary

    Box(
        modifier = Modifier
            .width(72.dp)
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(if (isSelected) tokens.surfaceSubtle else Color.Transparent)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .semantics { contentDescription = tab.label },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentTint,
                modifier = Modifier
                    .size(20.dp)
                    .alpha(iconAlpha)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = tab.label,
                style = MaterialTheme.typography.labelSmall,
                color = contentTint.copy(alpha = if (isSelected) 1f else 0.7f),
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .background(
                        color = if (isSelected) tokens.activeIndicator else Color.Transparent,
                        shape = CircleShape
                    )
            )
        }
    }
}

private fun tabIcon(tab: VesperTab, selected: Boolean): ImageVector = when (tab) {
    VesperTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
    VesperTab.SEARCH -> if (selected) Icons.Rounded.Search else Icons.Outlined.Search
    VesperTab.LIBRARY -> if (selected) Icons.Rounded.LibraryMusic else Icons.Outlined.LibraryMusic
    VesperTab.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
}
