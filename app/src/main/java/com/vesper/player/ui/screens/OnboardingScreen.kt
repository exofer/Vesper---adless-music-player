package com.vesper.player.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vesper.player.domain.model.AVAILABLE_CONTENT_REGIONS
import com.vesper.player.domain.model.AVAILABLE_MUSIC_GENRES
import com.vesper.player.domain.model.AVAILABLE_MUSIC_LANGUAGES
import com.vesper.player.domain.model.FeedPriorityMode
import com.vesper.player.domain.model.ReplayGainMode
import com.vesper.player.domain.model.ThemePreset
import com.vesper.player.ui.OnboardingUiState
import com.vesper.player.ui.OnboardingViewModel
import com.vesper.player.ui.components.AmbientBackdrop
import com.vesper.player.ui.components.VesperGlassSurface
import com.vesper.player.ui.theme.LocalAppearanceSettings
import com.vesper.player.ui.theme.LocalVesperTokens
import com.vesper.player.ui.theme.VesperMotion
import com.vesper.player.ui.theme.VesperSpacing
import com.vesper.player.ui.theme.tabular
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val tokens = LocalVesperTokens.current
    val appearance = LocalAppearanceSettings.current
    val pagerState = rememberPagerState(pageCount = { 5 })
    val scope = rememberCoroutineScope()
    val hazeState = remember { HazeState() }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientBackdrop(
            activeTrack = null,
            modifier = Modifier.hazeSource(state = hazeState)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = VesperSpacing.lg, vertical = VesperSpacing.md),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: step counter + Skip on Pages 1-4
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${pagerState.currentPage + 1} / 5",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = tokens.textTertiary
                )

                if (pagerState.currentPage < 4) {
                    Text(
                        text = "Skip",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.textSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { viewModel.skipOnboarding(onFinished) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                } else {
                    Spacer(modifier = Modifier.width(48.dp))
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                when (page) {
                    0 -> WelcomePage()
                    1 -> AtmosphereGlassPage(
                        state = state,
                        onSelectPreset = viewModel::selectThemePreset,
                        onBlurChange = viewModel::setGlassBlurDp
                    )
                    2 -> LanguagesAndTastePage(
                        state = state,
                        onToggleLanguage = viewModel::toggleLanguage,
                        onSelectCountry = viewModel::setContentCountry,
                        onToggleGenre = viewModel::toggleGenre,
                        onSelectPriority = viewModel::setFeedPriorityMode
                    )
                    3 -> SourcesAndFoldersPage(
                        state = state,
                        onFolderPicked = { uri -> viewModel.addMusicFolder(uri) }
                    )
                    else -> AudioAndFinishPage(
                        state = state,
                        onGaplessChange = viewModel::setGaplessPlayback,
                        onReplayGainChange = viewModel::setReplayGainEnabled,
                        onStartListening = { viewModel.completeOnboarding(onFinished) }
                    )
                }
            }

            // Bottom bar: animated pill indicators + Back / Continue
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(VesperSpacing.md)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(5) { idx ->
                        val active = idx == pagerState.currentPage
                        val width by animateDpAsState(
                            targetValue = if (active) 24.dp else 7.dp,
                            animationSpec = if (appearance.reduceMotion) snap() else VesperMotion.navSpring(),
                            label = "pillWidth"
                        )
                        val color by animateColorAsState(
                            targetValue = if (active) tokens.accent else tokens.textTertiary.copy(alpha = 0.4f),
                            animationSpec = if (appearance.reduceMotion) snap() else VesperMotion.sheetTween(),
                            label = "pillColor"
                        )
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .height(6.dp)
                                .width(width)
                                .clip(CircleShape)
                                .background(color)
                        )
                    }
                }

                if (pagerState.currentPage < 4) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(VesperSpacing.md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (pagerState.currentPage > 0) {
                            VesperGlassSurface(
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .height(50.dp)
                                    .clickable {
                                        scope.launch {
                                            pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                        }
                                    }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 20.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Back",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = tokens.textSecondary
                                    )
                                }
                            }
                        }

                        VesperGlassSurface(
                            shape = RoundedCornerShape(16.dp),
                            elevated = true,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .clickable {
                                    scope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (pagerState.currentPage == 0) "Get Started" else "Continue",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomePage() {
    val tokens = LocalVesperTokens.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = VesperSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        VesperGlassSurface(
            shape = RoundedCornerShape(28.dp),
            elevated = true,
            modifier = Modifier.size(96.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "V",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 46.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = tokens.accent
                )
            }
        }

        Spacer(modifier = Modifier.height(VesperSpacing.xl))

        Text(
            text = "Music, with nothing in the way",
            style = MaterialTheme.typography.displaySmall,
            color = tokens.textPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(VesperSpacing.xl))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(VesperSpacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            listOf(
                "No Accounts Required",
                "Zero Ads & Telemetry",
                "Lossless & Streaming Ready"
            ).forEach { badge ->
                VesperGlassSurface(
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth(0.82f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(tokens.accent, CircleShape)
                        )
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.textPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AtmosphereGlassPage(
    state: OnboardingUiState,
    onSelectPreset: (ThemePreset) -> Unit,
    onBlurChange: (Float) -> Unit
) {
    val tokens = LocalVesperTokens.current
    val presets = listOf(
        ThemePreset.MIDNIGHT_FROST,
        ThemePreset.MORNING_MIST,
        ThemePreset.PURE_OLED_BLACK,
        ThemePreset.SAGE_MIST
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = VesperSpacing.md),
        verticalArrangement = Arrangement.spacedBy(VesperSpacing.lg)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Atmosphere & Glass",
                style = MaterialTheme.typography.headlineSmall,
                color = tokens.textPrimary
            )
            Text(
                text = "Tune the surface depth and blur intensity.",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary
            )
        }

        // Interactive Mini Now Playing Glass Card Preview
        VesperGlassSurface(
            shape = RoundedCornerShape(22.dp),
            elevated = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(VesperSpacing.lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VesperSpacing.md)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(tokens.accent.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = tokens.accent,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Vesper Glass Preview",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "Live frosted blur & surface depth",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary
                    )
                }

                VesperGlassSurface(
                    shape = CircleShape,
                    elevated = true,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = tokens.textPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.sm)) {
            Text(
                text = "Theme Preset",
                style = MaterialTheme.typography.titleMedium,
                color = tokens.textPrimary
            )
            presets.chunked(2).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VesperSpacing.sm)
                ) {
                    row.forEach { preset ->
                        val selected = state.appearance.themePreset == preset
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) tokens.accent else tokens.surfaceSubtle)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) tokens.accent else tokens.hairlineBorder,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onSelectPreset(preset) }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) tokens.onAccent else tokens.textPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        VesperGlassSurface(
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(VesperSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Glass Blur",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "${state.appearance.blurIntensityDp.roundToInt()} dp",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = tokens.accent
                    )
                }
                Slider(
                    value = state.appearance.blurIntensityDp,
                    onValueChange = onBlurChange,
                    valueRange = 0f..40f,
                    colors = SliderDefaults.colors(
                        thumbColor = tokens.accent,
                        activeTrackColor = tokens.accent,
                        inactiveTrackColor = tokens.textPrimary.copy(alpha = 0.14f)
                    )
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguagesAndTastePage(
    state: OnboardingUiState,
    onToggleLanguage: (String) -> Unit,
    onSelectCountry: (String) -> Unit,
    onToggleGenre: (String) -> Unit,
    onSelectPriority: (FeedPriorityMode) -> Unit
) {
    val tokens = LocalVesperTokens.current
    val prefs = state.feedPreferences
    var regionMenuOpen by remember { mutableStateOf(false) }

    val selectedRegionLabel = AVAILABLE_CONTENT_REGIONS
        .firstOrNull { it.code == prefs.contentCountry }?.label ?: "Auto / Device Region"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = VesperSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(VesperSpacing.md)
    ) {
        Text(
            text = "Languages & Home Feed",
            style = MaterialTheme.typography.headlineSmall,
            color = tokens.textPrimary
        )

        // Music Languages
        Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.sm)) {
            Text(
                text = "Music Languages (pick at least 1)",
                style = MaterialTheme.typography.labelLarge,
                color = tokens.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AVAILABLE_MUSIC_LANGUAGES.forEach { lang ->
                    val selected = lang in prefs.selectedLanguages
                    SelectableGlassChip(
                        label = lang,
                        selected = selected,
                        onClick = { onToggleLanguage(lang) }
                    )
                }
            }
        }

        // Content Region Dropdown
        Box {
            VesperGlassSurface(
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { regionMenuOpen = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Content Region",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.textTertiary
                        )
                        Text(
                            text = selectedRegionLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.textPrimary
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Select Content Region",
                        tint = tokens.textSecondary
                    )
                }
            }

            DropdownMenu(
                expanded = regionMenuOpen,
                onDismissRequest = { regionMenuOpen = false },
                containerColor = tokens.glassElevatedTint
            ) {
                AVAILABLE_CONTENT_REGIONS.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option.label,
                                color = if (option.code == prefs.contentCountry) tokens.accent else tokens.textPrimary
                            )
                        },
                        onClick = {
                            onSelectCountry(option.code)
                            regionMenuOpen = false
                        }
                    )
                }
            }
        }

        // Preferred Genres & Vibes
        Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.sm)) {
            Text(
                text = "Preferred Genres & Vibes",
                style = MaterialTheme.typography.labelLarge,
                color = tokens.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AVAILABLE_MUSIC_GENRES.forEach { genre ->
                    val selected = genre in prefs.selectedGenres
                    SelectableGlassChip(
                        label = genre,
                        selected = selected,
                        onClick = { onToggleGenre(genre) }
                    )
                }
            }
        }

        // Home Feed Priority Selector
        Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.sm)) {
            Text(
                text = "Home Feed Priority",
                style = MaterialTheme.typography.labelLarge,
                color = tokens.textSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FeedPriorityMode.entries.forEach { mode ->
                    val selected = prefs.feedPriorityMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) tokens.accent else tokens.surfaceSubtle)
                            .border(
                                width = 1.dp,
                                color = if (selected) tokens.accent else tokens.hairlineBorder,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onSelectPriority(mode) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) tokens.onAccent else tokens.textPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SourcesAndFoldersPage(
    state: OnboardingUiState,
    onFolderPicked: (android.net.Uri) -> Unit
) {
    val tokens = LocalVesperTokens.current
    val context = LocalContext.current

    var hasMediaPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_MEDIA_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }
    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onFolderPicked(uri)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasMediaPermission = result[Manifest.permission.READ_MEDIA_AUDIO] ?: hasMediaPermission
            hasNotifPermission = result[Manifest.permission.POST_NOTIFICATIONS] ?: hasNotifPermission
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = VesperSpacing.md),
        verticalArrangement = Arrangement.spacedBy(VesperSpacing.lg)
    ) {
        Text(
            text = "Music Sources",
            style = MaterialTheme.typography.headlineSmall,
            color = tokens.textPrimary
        )

        // Local Library Card
        VesperGlassSurface(
            shape = RoundedCornerShape(20.dp),
            elevated = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(VesperSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(VesperSpacing.md)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = tokens.accent
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Local Library",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = if (state.trackedFolders.isEmpty()) {
                                "FLAC, WAV, ALAC, MP3, Opus from device folders"
                            } else {
                                "${state.trackedFolders.size} folder(s) added"
                            },
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                            color = tokens.textSecondary
                        )
                    }
                    if (state.isScanningFolder) {
                        CircularProgressIndicator(
                            color = tokens.accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(tokens.accent)
                        .clickable { folderLauncher.launch(null) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Select Music Folders",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.onAccent
                    )
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    (!hasMediaPermission || !hasNotifPermission)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(tokens.surfaceSubtle)
                            .border(1.dp, tokens.hairlineBorder, RoundedCornerShape(12.dp))
                            .clickable {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_MEDIA_AUDIO,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    )
                                )
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Notifications,
                            contentDescription = null,
                            tint = tokens.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Allow Audio & Playback Notification Permissions",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.textPrimary
                        )
                    }
                }
            }
        }

        // Accountless Streaming Card
        VesperGlassSurface(
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(VesperSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(VesperSpacing.sm)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = tokens.accent
                    )
                    Text(
                        text = "Accountless Streaming Active",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary
                    )
                }
                Text(
                    text = "YouTube Music and SoundCloud search and playback are ready with no sign-in needed. Optional connections (Spotify playlist import, Last.fm) live in Settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary
                )
            }
        }
    }
}

@Composable
private fun AudioAndFinishPage(
    state: OnboardingUiState,
    onGaplessChange: (Boolean) -> Unit,
    onReplayGainChange: (Boolean) -> Unit,
    onStartListening: () -> Unit
) {
    val tokens = LocalVesperTokens.current
    val replayGainEnabled = state.dspSettings.replayGainMode != ReplayGainMode.OFF

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = VesperSpacing.md),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.lg)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Audio Preferences",
                    style = MaterialTheme.typography.headlineSmall,
                    color = tokens.textPrimary
                )
                Text(
                    text = "You can adjust the 10-band EQ and DSP anytime.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary
                )
            }

            VesperGlassSurface(
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VesperSpacing.lg, vertical = VesperSpacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Gapless Playback",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "Seamless transitions between album tracks",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
                        )
                    }
                    Switch(
                        checked = state.dspSettings.gaplessPlayback,
                        onCheckedChange = onGaplessChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = tokens.onAccent,
                            checkedTrackColor = tokens.accent
                        )
                    )
                }
            }

            VesperGlassSurface(
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VesperSpacing.lg, vertical = VesperSpacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ReplayGain Normalization",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "Balance loudness across albums and streams",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
                        )
                    }
                    Switch(
                        checked = replayGainEnabled,
                        onCheckedChange = onReplayGainChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = tokens.onAccent,
                            checkedTrackColor = tokens.accent
                        )
                    )
                }
            }
        }

        VesperGlassSurface(
            shape = RoundedCornerShape(18.dp),
            elevated = true,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clickable(onClick = onStartListening)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = tokens.accent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Start Listening",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.textPrimary
                )
            }
        }
    }
}

@Composable
private fun SelectableGlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tokens = LocalVesperTokens.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) tokens.accent else tokens.surfaceSubtle)
            .border(
                width = 1.dp,
                color = if (selected) tokens.accent else tokens.hairlineBorder,
                shape = RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) tokens.onAccent else tokens.textPrimary
        )
    }
}
