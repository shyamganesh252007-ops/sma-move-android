package com.smamove.android.feature.avatar

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smamove.android.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reusable, role-aware, CalmCare-styled Avatar component.
 *
 * Supports:
 * - Dynamic asynchronous Bitmap loading with in-memory caching
 * - Clean initials fallback with CalmCare teal background
 * - Center cropping and 1:1 aspect ratio circular clipping
 * - Accessible camera/edit badge overlay for profile management
 * - WCAG-compliant touch targets
 */
@Composable
fun SmaAvatar(
    userId: Int,
    role: String,
    fullName: String,
    modifier: Modifier = Modifier,
    size: Dp = 60.dp,
    showEditBadge: Boolean = false,
    avatarVersion: Long = 0L,
    onClick: (() -> Unit)? = null,
    contentDescription: String? = null
) {
    val context = LocalContext.current
    val storage = remember(context) { ProfilePictureStorage.create(context) }
    var loadedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    // Reload when userId, role, or avatarVersion changes
    LaunchedEffect(userId, role, avatarVersion) {
        isLoading = true
        loadedBitmap = withContext(Dispatchers.IO) {
            storage.getAvatarBitmap(userId, role)
        }
        isLoading = false
    }

    val initials = remember(fullName) {
        ProfilePictureStorage.extractInitials(fullName)
    }

    val resolvedDescription = contentDescription
        ?: if (loadedBitmap != null) {
            "Profile photo for $fullName, $role"
        } else {
            "Avatar initials $initials for $fullName, $role"
        }

    val baseModifier = if (onClick != null) {
        modifier
            .size(size)
            .clickable(
                onClick = onClick,
                onClickLabel = "Edit profile photo"
            )
            .semantics {
                this.contentDescription = resolvedDescription
                this.role = Role.Button
            }
            .focusable()
    } else {
        modifier
            .size(size)
            .semantics {
                this.contentDescription = resolvedDescription
            }
    }

    Box(
        modifier = baseModifier,
        contentAlignment = Alignment.Center
    ) {
        // Main Avatar Circle
        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(elevation = 2.dp, shape = CircleShape)
                .clip(CircleShape)
                .border(
                    BorderStroke(2.dp, MaterialTheme.colorScheme.primaryContainer),
                    CircleShape
                )
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Crossfade(
                targetState = loadedBitmap,
                label = "AvatarImageCrossfade"
            ) { bitmap ->
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(size * 0.45f),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    // Default CalmCare Initials Avatar
                    Text(
                        text = initials,
                        color = MaterialTheme.colorScheme.onPrimary,
                        style = when {
                            size >= 100.dp -> MaterialTheme.typography.headlineMedium
                            size >= 70.dp -> MaterialTheme.typography.titleLarge
                            size >= 48.dp -> MaterialTheme.typography.titleMedium
                            else -> MaterialTheme.typography.labelLarge
                        },
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }

        // Small Camera/Edit Badge Overlay (Bottom-Right)
        if (showEditBadge && onClick != null) {
            val badgeSize = (size * 0.35f).coerceIn(32.dp, 44.dp)
            val iconSize = badgeSize * 0.55f

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .size(badgeSize)
                    .shadow(elevation = 4.dp, shape = CircleShape)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .border(BorderStroke(2.dp, MaterialTheme.colorScheme.surface), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = "Edit photo",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}
