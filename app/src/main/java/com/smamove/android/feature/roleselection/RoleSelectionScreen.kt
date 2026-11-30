package com.smamove.android.feature.roleselection

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smamove.android.ui.components.CalmGlassSurface
import com.smamove.android.ui.theme.CalmShapes
import com.smamove.android.ui.theme.CalmTheme
import com.smamove.android.ui.theme.SMAAndroidTheme

@Composable
fun RoleSelectionScreen(
    onNavigateToRole: (UserRole) -> Unit,
    viewModel: RoleSelectionViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    RoleSelectionContent(
        uiState = uiState,
        onRoleSelected = viewModel::selectRole,
        onContinueClicked = { viewModel.onContinueClicked(onNavigateToRole) }
    )
}

@Composable
private fun RoleSelectionContent(
    uiState: RoleSelectionState,
    onRoleSelected: (UserRole) -> Unit,
    onContinueClicked: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val calmColors = CalmTheme.colors

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = colors.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(colors.background)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Pill Badge
            Surface(
                color = calmColors.gentleBlue.copy(alpha = 0.25f),
                shape = CalmShapes.Control,
                border = BorderStroke(1.dp, calmColors.deepOcean.copy(alpha = 0.15f))
            ) {
                Text(
                    text = "SMA-MOVE  •  INDIA",
                    modifier = Modifier.padding(
                        horizontal = 14.dp,
                        vertical = 6.dp
                    ),
                    color = colors.primary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
            }

            // Headline & Mission
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Welcome to SMA-Move",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground,
                    modifier = Modifier.semantics { heading() }
                )

                Text(
                    text = "Your care, your movement, your choice.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Role Cards
            UserRole.entries.forEach { role ->
                RoleCard(
                    role = role,
                    selected = uiState.selectedRole == role,
                    onClick = { onRoleSelected(role) }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Continue Button
            Button(
                onClick = onContinueClicked,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .focusable(),
                shape = CalmShapes.Control,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Continue",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Optional message / alert banner
            uiState.message?.let {
                Surface(
                    color = colors.primaryContainer.copy(alpha = 0.70f),
                    shape = CalmShapes.CardSubtle,
                    border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.20f))
                ) {
                    Text(
                        text = it,
                        modifier = Modifier.padding(14.dp),
                        color = colors.onPrimaryContainer,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Reassuring privacy footnote
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Privacy-first care · Sharing stays under your control",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun RoleCard(
    role: UserRole,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val calmColors = CalmTheme.colors

    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            colors.primaryContainer.copy(alpha = 0.45f)
        } else {
            colors.surface
        },
        animationSpec = tween(durationMillis = 200),
        label = "roleContainerColor"
    )

    val borderColor = if (selected) {
        colors.primary
    } else {
        colors.outlineVariant.copy(alpha = 0.60f)
    }

    val borderWidth = if (selected) 2.dp else 1.dp

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CalmShapes.CardSubtle)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick
            )
            .focusable()
            .semantics {
                this.role = Role.RadioButton
                this.selected = selected
            },
        shape = CalmShapes.CardSubtle,
        color = containerColor,
        border = BorderStroke(borderWidth, borderColor),
        tonalElevation = if (selected) 2.dp else 0.dp
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Role Symbol / Icon Box
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .background(
                        color = if (selected) colors.primary else calmColors.softMist,
                        shape = CalmShapes.CardSubtle
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = role.symbol,
                    color = if (selected) colors.onPrimary else colors.primary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Role Metadata
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp, end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = role.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface
                )

                Text(
                    text = role.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    lineHeight = 18.sp
                )

                if (role == UserRole.PROFESSIONAL) {
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Verification required",
                            color = colors.primary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Radio Button / Indicator
            Surface(
                modifier = Modifier.size(26.dp),
                shape = CircleShape,
                color = if (selected) colors.primary else colors.surface,
                border = BorderStroke(
                    width = 2.dp,
                    color = if (selected) colors.primary else colors.outlineVariant
                )
            ) {
                if (selected) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = colors.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RoleSelectionScreenPreview() {
    SMAAndroidTheme {
        RoleSelectionContent(
            uiState = RoleSelectionState(),
            onRoleSelected = {},
            onContinueClicked = {}
        )
    }
}
