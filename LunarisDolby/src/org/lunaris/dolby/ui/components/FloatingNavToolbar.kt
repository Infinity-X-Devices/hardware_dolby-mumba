/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package org.lunaris.dolby.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.lunaris.dolby.R
import org.lunaris.dolby.utils.HapticFeedbackHelper
import org.lunaris.dolby.utils.rememberHapticFeedback

@Composable
fun FloatingNavToolbar(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHapticFeedback()
    val scope = rememberCoroutineScope()
    val routes = remember { listOf("settings", "equalizer", "advanced") }
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.widthIn(max = 360.dp).fillMaxWidth(),
        shape = RoundedCornerShape(36.dp),
        color = colors.surfaceContainerHigh,
    ) {
        Row(
            Modifier.padding(6.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            routes.forEach { route ->
                val selected = currentRoute == route
                val interaction = remember { MutableInteractionSource() }
                val background by animateColorAsState(
                    if (selected) colors.secondaryContainer else Color.Transparent,
                    MaterialTheme.motionScheme.fastEffectsSpec(),
                    label = "navigation_surface",
                )
                val foreground = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant
                Column(
                    Modifier
                        .weight(1f)
                        .expressivePress(interaction)
                        .clip(RoundedCornerShape(30.dp))
                        .background(background)
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            interactionSource = interaction,
                            indication = LocalIndication.current,
                            onClick = {
                                if (!selected) {
                                    scope.launch { haptic.performHaptic(HapticFeedbackHelper.HapticIntensity.CLICK) }
                                    onNavigate(route)
                                }
                            },
                        )
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                ) {
                    Icon(
                        when (route) {
                            "equalizer" -> Icons.Rounded.GraphicEq
                            "advanced" -> Icons.Rounded.Tune
                            else -> Icons.Rounded.Home
                        },
                        contentDescription = null,
                        tint = foreground,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        stringResource(
                            when (route) {
                                "equalizer" -> R.string.equalizer
                                "advanced" -> R.string.advanced
                                else -> R.string.home
                            }
                        ),
                        color = foreground,
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
