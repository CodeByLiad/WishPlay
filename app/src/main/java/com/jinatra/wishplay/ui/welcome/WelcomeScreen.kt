package com.jinatra.wishplay.ui.welcome

import com.jinatra.wishplay.ui.theme.OnColour
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.jinatra.wishplay.ui.components.PlatformIcon
import com.jinatra.wishplay.ui.library.Choice
import com.jinatra.wishplay.ui.road.Muted
import com.jinatra.wishplay.ui.road.Pill
import com.jinatra.wishplay.ui.road.Raised
import com.jinatra.wishplay.ui.road.edgeTint
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinatra.wishplay.R
import com.jinatra.wishplay.domain.model.Platform

@Composable
fun WelcomeScreen(
    viewModel: WelcomeViewModel,
    onNavigateToWishlist: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.activity.compose.BackHandler(enabled = uiState.currentStep > 0) { viewModel.onStepBack() }
    AnimatedContent(
        targetState = uiState.currentStep,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "onboarding_step"
    ) { step ->
        when (step) {
            0 -> WelcomeStepZero(
                onContinueWithGoogle = { viewModel.onContinueWithGoogle(context) },
                isSigningIn = uiState.isSigningIn,
                signInError = uiState.signInError,
                onContinueAsGuest = viewModel::onContinueAsGuest
            )
            1 -> SetupStepPlatforms(
                selectedPlatforms = uiState.selectedPlatforms,
                onTogglePlatform = viewModel::togglePlatform,
                onBack = viewModel::onStepBack,
                onSkip = { viewModel.onSkipOnboarding(onNavigateToWishlist) },
                onNext = viewModel::onStepNext
            )
            2 -> SetupStepLead(
                selectedLead = uiState.selectedLead,
                onSelectLead = viewModel::selectLead,
                onBack = viewModel::onStepBack,
                onSkip = { viewModel.onSkipOnboarding(onNavigateToWishlist) },
                onDone = { viewModel.onCompleteOnboarding(onNavigateToWishlist) }
            )
        }
    }
}

/** Full-height onboarding page: one solid colour, content at the top, actions at the bottom. */
@Composable
private fun SetupPage(color: Color, content: @Composable ColumnScope.() -> Unit, actions: @Composable ColumnScope.() -> Unit) {
    SideEffect { edgeTint = color }
    OnColour {
    BoxWithConstraints(Modifier.fillMaxSize().background(color)) {
        // Scrolls on short screens and with large text; otherwise the actions rest at the bottom.
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(content = content)
            Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = actions)
        }
    }
    }
}

@Composable
private fun CountCard(days: String, tint: Color, modifier: Modifier) {
    Column(
        modifier.size(150.dp, 214.dp).clip(RoundedCornerShape(22.dp)).background(tint).padding(16.dp),
        verticalArrangement = Arrangement.Bottom
    ) {
        Text(days, color = Color.White, fontSize = 64.sp, lineHeight = 66.sp, fontWeight = FontWeight.ExtraBold)
        Text("days to go", color = Color.White, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun WelcomeStepZero(
    onContinueWithGoogle: () -> Unit,
    onContinueAsGuest: () -> Unit,
    isSigningIn: Boolean,
    signInError: String?
) {
    SetupPage(Color(0xFF1D3B8F), content = {
        Box(Modifier.fillMaxWidth().padding(top = 24.dp).height(270.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
            CountCard("12", Color(0xFF0C5C4A), Modifier.graphicsLayer { translationX = -92.dp.toPx(); translationY = 16.dp.toPx(); rotationZ = -12f })
            CountCard("41", Color(0xFF4B1D4F), Modifier.graphicsLayer { translationX = 92.dp.toPx(); translationY = 16.dp.toPx(); rotationZ = 12f })
            CountCard("3", Color(0xFF9A3412), Modifier)
        }
    }, actions = {
        Text(stringResource(R.string.onboarding_headline), style = MaterialTheme.typography.displayLarge, color = Color.White)
        Text(stringResource(R.string.onboarding_subtitle), color = Color.White, modifier = Modifier.padding(bottom = 8.dp))
        signInError?.let { Text(it, color = Color(0xFFFFD0D0), fontWeight = FontWeight.Bold) }
        Pill(
            if (isSigningIn) "Signing in…" else stringResource(R.string.continue_with_google),
            { if (!isSigningIn) onContinueWithGoogle() }, Modifier.fillMaxWidth()
        )
        Pill(stringResource(R.string.continue_as_guest), { if (!isSigningIn) onContinueAsGuest() }, Modifier.fillMaxWidth(), filled = false)
        Text(stringResource(R.string.guest_note), style = MaterialTheme.typography.bodySmall, color = Color.White,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetupStepPlatforms(
    selectedPlatforms: Set<String>,
    onTogglePlatform: (String) -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onNext: () -> Unit
) {
    SetupPage(Color(0xFF0C5C4A), content = {
        SetupTopBar(step = 1, totalSteps = 2, onBack = onBack, onSkip = onSkip)
        SetupHeading(stringResource(R.string.step_platforms_title), stringResource(R.string.step_platforms_subtitle))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Platform.entries.forEach { platform ->
                val selected = platform.shortName in selectedPlatforms
                Row(
                    Modifier.clip(CircleShape).background(if (selected) Color.White else Color(0x1FFFFFFF))
                        .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onTogglePlatform(platform.shortName) })
                        .heightIn(min = 48.dp).padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val ink = if (selected) Color(0xFF08080A) else Color.White
                    PlatformIcon(platform = platform, tint = ink)
                    Text(platform.shortName, color = ink, fontWeight = FontWeight.Bold)
                }
            }
        }
    }, actions = {
        Pill(
            if (selectedPlatforms.isEmpty()) "Continue"
            else "Continue with ${selectedPlatforms.size} platform${if (selectedPlatforms.size == 1) "" else "s"}",
            onNext, Modifier.fillMaxWidth()
        )
    })
}

@Composable
private fun SetupStepLead(
    selectedLead: String,
    onSelectLead: (String) -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onDone: () -> Unit
) {
    SetupPage(Color(0xFF4B1D4F), content = {
        SetupTopBar(step = 2, totalSteps = 2, onBack = onBack, onSkip = onSkip)
        SetupHeading(stringResource(R.string.step_lead_title), stringResource(R.string.step_lead_subtitle))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("1 day", "3 days", "1 week").forEach { lead ->
                Choice(lead, selectedLead == lead) { onSelectLead(lead) }
            }
        }
        Column(Modifier.padding(top = 24.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Raised).padding(16.dp)) {
            Text("A game you are waiting for is out soon", color = Color.White, fontWeight = FontWeight.Bold)
            Text("$selectedLead to go", color = Muted)
        }
    }, actions = {
        Pill(stringResource(R.string.start_wishlist), onDone, Modifier.fillMaxWidth())
    })
}

@Composable
private fun SetupHeading(title: String, note: String) {
    Text(title, style = MaterialTheme.typography.headlineLarge, color = Color.White, modifier = Modifier.padding(top = 28.dp, bottom = 8.dp))
    Text(note, color = Color.White, modifier = Modifier.padding(bottom = 24.dp))
}

@Composable
private fun SetupTopBar(
    step: Int,
    totalSteps: Int,
    onBack: () -> Unit,
    onSkip: () -> Unit
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Pill("Back", onBack, filled = false)
        TextButton(onClick = onSkip) {
            Text(stringResource(R.string.skip), color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 1..totalSteps) {
            Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(if (i <= step) Color.White else Color(0x40FFFFFF)))
        }
    }
}
