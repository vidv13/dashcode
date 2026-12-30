@file:OptIn(ExperimentalMaterial3Api::class)

package com.vidv13.dashcode.mobile.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private class Landscape(val skyTop: Color, val skyBottom: Color, val farRidge: Color, val nearRidge: Color)

private val Day = Landscape(Color(0xFF2A7AD0), Color(0xFF5560CC), Color(0x738FB0EC), Color(0xFF3B55B8))
private val Night = Landscape(Color(0xFF13294F), Color(0xFF29306B), Color(0x7337508C), Color(0xFF1B2850))

// The mountains of the launcher icon, whose drawing is 108 wide and has them in its bottom half
private const val FAR_RIDGE = "M0,80 L22,62 L33,71 L48,56 L64,72 L82,55 L108,78 V108 H0 Z"
private const val NEAR_RIDGE = "M0,88 L18,78 L36,87 L58,76 L78,87 L94,77 L108,85 V108 H0 Z"
private const val ICON_WIDTH = 108f
private const val RIDGES_TOP = 54f

private val RidgeHeight = 84.dp
private val CollapsingHeight = 48.dp
private val SheetCorner = 24.dp

@Composable
fun LandscapeHeader(scrollBehavior: TopAppBarScrollBehavior, onSync: () -> Unit) {
    val landscape = if (isSystemInDarkTheme()) Night else Day
    val sheetColor = MaterialTheme.colorScheme.background
    val farRidge = remember { PathParser().parsePathString(FAR_RIDGE).toPath() }
    val nearRidge = remember { PathParser().parsePathString(NEAR_RIDGE).toPath() }
    val collapsing = with(LocalDensity.current) { CollapsingHeight.toPx() }
    val state = scrollBehavior.state
    SideEffect {
        if (state.heightOffsetLimit != -collapsing) state.heightOffsetLimit = -collapsing
    }

    Column(
        Modifier.drawBehind {
            clipRect {
                drawRect(Brush.verticalGradient(listOf(landscape.skyTop, landscape.skyBottom)))
                val visible = 1f - state.collapsedFraction
                val ridgeHeight = RidgeHeight.toPx()
                withTransform({
                    translate(top = size.height - ridgeHeight)
                    scale(size.width / ICON_WIDTH, ridgeHeight / (ICON_WIDTH - RIDGES_TOP), Offset.Zero)
                    translate(top = -RIDGES_TOP)
                }) {
                    drawPath(farRidge, landscape.farRidge, alpha = visible)
                    drawPath(nearRidge, landscape.nearRidge, alpha = visible)
                }
                drawSheetTop(sheetColor)
            }
        }
    ) {
        TopAppBar(
            title = {
                Text("DashCode", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            },
            actions = {
                IconButton(onClick = onSync) {
                    Icon(Icons.Default.Sync, contentDescription = "Sync to watch")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                titleContentColor = Color.White,
                actionIconContentColor = Color.White
            )
        )
        Spacer(
            Modifier.layout { measurable, constraints ->
                val height = (collapsing + state.heightOffset).roundToInt().coerceAtLeast(0)
                val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth, height))
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            }
        )
        Spacer(Modifier.height(SheetCorner))
    }
}

private fun DrawScope.drawSheetTop(color: Color) {
    val corner = SheetCorner.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(0f, size.height - corner),
        size = Size(size.width, corner * 2),
        cornerRadius = CornerRadius(corner)
    )
}
