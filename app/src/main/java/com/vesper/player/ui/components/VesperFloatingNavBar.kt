package com.vesper.player.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vesper.player.ui.VesperTab
import com.vesper.player.ui.theme.LocalAppearanceSettings
import com.vesper.player.ui.theme.LocalVesperTokens
import com.vesper.player.ui.theme.VesperMotion
import com.vesper.player.ui.theme.VesperSpacing
import kotlinx.coroutines.delay

@Composable
fun VesperFloatingNavBar(
    selectedTab: VesperTab,
    isScrolling: Boolean,
    onSelectTab: (VesperTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalVesperTokens.current
    val appearance = LocalAppearanceSettings.current

    var isExpanded by remember { mutableStateOf(false) }
    var lastInteractionMs by remember { mutableLongStateOf(0L) }

    // Collapse immediately when user scrolls content
    LaunchedEffect(isScrolling) {
        if (isScrolling && isExpanded) {
            isExpanded = false
        }
    }

    // Auto-collapse after 1.8s of inactivity
    LaunchedEffect(isExpanded, lastInteractionMs) {
        if (isExpanded) {
            delay(1_800L)
            isExpanded = false
        }
    }

    val horizontalPadding by animateDpAsState(
        targetValue = if (isExpanded) 18.dp else 14.dp,
        animationSpec = if (appearance.reduceMotion) snap() else VesperMotion.navSpring(),
        label = "navHorizontalPadding"
    )

    val itemSpacing by animateDpAsState(
        targetValue = if (isExpanded) 12.dp else 8.dp,
        animationSpec = if (appearance.reduceMotion) snap() else VesperMotion.navSpring(),
        label = "navItemSpacing"
    )

    VesperGlassSurface(
        modifier = modifier.height(56.dp),
        shape = RoundedCornerShape(50),
        elevated = true
    ) {
        Row(
            modifier = Modifier.padding(horizontal = horizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(itemSpacing)
        ) {
            VesperTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                NavTabItem(
                    tab = tab,
                    isSelected = isSelected,
                    isExpanded = isExpanded,
                    reduceMotion = appearance.reduceMotion,
                    onClick = {
                        lastInteractionMs = System.currentTimeMillis()
                        isExpanded = true
                        onSelectTab(tab)
                    }
                )
            }
        }
    }
}

@Composable
private fun NavTabItem(
    tab: VesperTab,
    isSelected: Boolean,
    isExpanded: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit
) {
    val tokens = LocalVesperTokens.current
    val interactionSource = remember { MutableInteractionSource() }

    val iconAlpha by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0.62f,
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
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .semantics { contentDescription = tab.label }
            .padding(horizontal = if (isExpanded) 10.dp else 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentTint,
                    modifier = Modifier
                        .size(21.dp)
                        .alpha(iconAlpha)
                )

                AnimatedVisibility(
                    visible = isExpanded,
                    enter = if (reduceMotion) fadeIn(snap()) else fadeIn() + expandHorizontally(
                        animationSpec = VesperMotion.navSpring()
                    ),
                    exit = if (reduceMotion) fadeOut(snap()) else fadeOut() + shrinkHorizontally(
                        animationSpec = VesperMotion.navSpring()
                    )
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = contentTint,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(VesperSpacing.xs))

            Box(
                modifier = Modifier
                    .size(dotSize)
                    .then(
                        if (isSelected) {
                            Modifier.shadow(
                                elevation = 4.dp,
                                shape = CircleShape,
                                ambientColor = tokens.activeIndicator,
                                spotColor = tokens.activeIndicator
                            )
                        } else {
                            Modifier
                        }
                    )
                    .background(
                        color = if (isSelected) tokens.activeIndicator else tokens.textTertiary,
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
