/*
 * Copyright (C) 2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package org.lunaris.dolby.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.lunaris.dolby.R
import org.lunaris.dolby.utils.HapticFeedbackHelper
import org.lunaris.dolby.utils.rememberHapticFeedback

@Composable
fun ProfileSelector(
    currentProfile: Int,
    onProfileChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val profiles = stringArrayResource(R.array.dolby_profile_entries)
    val values = stringArrayResource(R.array.dolby_profile_values)
    val options = remember(profiles, values) {
        profiles.mapIndexedNotNull { index, name ->
            values.getOrNull(index)?.toIntOrNull()?.let { it to name }
        }
    }
    val haptic = rememberHapticFeedback()
    val scope = rememberCoroutineScope()
    val select: (Int) -> Unit = { value ->
        if (value != currentProfile) {
            scope.launch { haptic.performHaptic(HapticFeedbackHelper.HapticIntensity.CLICK) }
            onProfileChange(value)
        }
    }

    ModernSettingsCard(
        title = stringResource(R.string.dolby_profile_title),
        icon = Icons.Rounded.Headphones,
        modifier = modifier,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(6.dp)
                .selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.firstOrNull { it.first == 0 }?.let { (value, name) ->
                ProfileTile(
                    title = name,
                    icon = profileIconFor(value),
                    selected = currentProfile == value,
                    onClick = { select(value) },
                    subtitle = stringResource(R.string.dolby_profile_dynamic_summary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = if (maxWidth / LocalDensity.current.fontScale >= 280.dp) 2 else 1
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    options.filter { it.first != 0 }.chunked(columns).forEach { row ->
                        Row(
                            Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            row.forEach { (value, name) ->
                                ProfileTile(
                                    title = name,
                                    icon = profileIconFor(value),
                                    selected = currentProfile == value,
                                    onClick = { select(value) },
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                )
                            }
                            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

fun profileIconFor(profileValue: Int): ImageVector = when (profileValue) {
    0 -> Icons.Rounded.AutoAwesome
    1 -> Icons.Rounded.Movie
    2 -> Icons.Rounded.MusicNote
    3 -> Icons.Rounded.SportsEsports
    4 -> Icons.Rounded.Work
    5 -> Icons.Rounded.Coffee
    else -> Icons.Rounded.Favorite
}

@Composable
private fun ProfileTile(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val radius by animateDpAsState(
        if (pressed) 16.dp else if (selected) 28.dp else 20.dp,
        MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "profile_shape",
    )
    val container by animateColorAsState(
        if (selected) colors.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent,
        MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "profile_surface",
    )
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier.expressivePress(interaction).semantics { role = Role.RadioButton },
        interactionSource = interaction,
        shape = RoundedCornerShape(radius),
        color = container,
        contentColor = if (selected) colors.onSecondaryContainer else colors.onSurface,
    ) {
        Row(
            Modifier.heightIn(min = if (subtitle == null) 68.dp else 80.dp).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                if (selected) Icons.Rounded.Check else icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
