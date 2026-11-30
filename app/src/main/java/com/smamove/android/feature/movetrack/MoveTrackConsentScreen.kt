package com.smamove.android.feature.movetrack

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smamove.android.ui.components.CalmGlassSurface
import com.smamove.android.ui.components.SmaInfoCallout
import com.smamove.android.ui.components.SmaOutlinedButton
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaSecondaryButton
import com.smamove.android.ui.components.SmaStatusChip
import com.smamove.android.ui.components.SmaTopAppBar
import com.smamove.android.ui.theme.CalmShapes
import com.smamove.android.ui.theme.CalmTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveTrackConsentScreen(
    onContinue: () -> Unit,
    onBack: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val calmColors = CalmTheme.colors

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "MoveTrack",
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SmaStatusChip(
                    text = "OPTIONAL RESEARCH PROTOTYPE",
                    icon = Icons.Default.Science,
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Your movement, your choice",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "An optional, camera-based movement guidance session designed around your physical comfort and personal autonomy.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                    lineHeight = 22.sp
                )
            }

            // Privacy Guarantee Box in CalmGlassSurface
            CalmGlassSurface(
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(colors.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Your privacy comes first",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        Text(
                            text = "The camera will never activate on this screen. Before any session starts, you decide what is processed, what is stored, and who can view your summaries.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            lineHeight = 20.sp
                        )
                    }
                }
            }

            // Ethics Shield 3 Pillars
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EthicsShieldPillar(
                    icon = Icons.Default.CheckCircle,
                    title = "Strict Patient Autonomy",
                    description = "MoveTrack is strictly voluntary. Choosing not to participate does not affect your care plan or access to other features."
                )
                EthicsShieldPillar(
                    icon = Icons.Default.Memory,
                    title = "100% Local Processing",
                    description = "Vision analysis runs on your device. Video frames are analyzed transiently in RAM and never transmitted over the internet."
                )
                EthicsShieldPillar(
                    icon = Icons.Default.LockReset,
                    title = "Right to Withdraw Anytime",
                    description = "You can withdraw consent or delete saved preferences instantly from the Privacy Centre."
                )
            }

            // Honest Disclaimer Notice
            SmaInfoCallout(
                text = "Clinical note: MoveTrack is experimental movement guidance, not a diagnostic medical device or substitute for clinical physiotherapy assessment.",
                title = "Clinical Scope",
                icon = Icons.Default.Info,
                containerColor = calmColors.softMist,
                contentColor = colors.primary
            )

            // Actions
            SmaPrimaryButton(
                text = "Review Informed Consent",
                leadingIcon = Icons.AutoMirrored.Filled.ArrowForward,
                onClick = onContinue
            )

            SmaOutlinedButton(
                text = "Back to Dashboard",
                onClick = onBack
            )

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun EthicsShieldPillar(
    icon: ImageVector,
    title: String,
    description: String
) {
    val colors = MaterialTheme.colorScheme

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CalmShapes.CardSubtle,
        color = colors.surface,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier
                    .size(22.dp)
                    .padding(top = 2.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    lineHeight = 18.sp
                )
            }
        }
    }
}
