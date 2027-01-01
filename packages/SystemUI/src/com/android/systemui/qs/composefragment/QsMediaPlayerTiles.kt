/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.qs.composefragment

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import com.android.compose.animation.scene.ContentScope
import com.android.compose.theme.LocalAndroidColorScheme
import com.android.systemui.haptics.msdl.qs.TileHapticsViewModel
import com.android.systemui.media.controls.ui.view.MediaHost
import com.android.systemui.qs.panels.ui.compose.BounceableInfo
import com.android.systemui.qs.panels.ui.compose.TileListener
import com.android.systemui.qs.panels.ui.compose.infinitegrid.CommonTileDefaults
import com.android.systemui.qs.panels.ui.compose.infinitegrid.Tile
import com.android.systemui.qs.panels.ui.viewmodel.BounceableTileViewModel
import com.android.systemui.qs.panels.ui.viewmodel.DetailsViewModel
import com.android.systemui.qs.panels.ui.viewmodel.TileGridViewModel
import com.android.systemui.qs.panels.ui.viewmodel.TileViewModel
import com.android.systemui.qs.pipeline.shared.TileSpec
import com.android.systemui.qs.shared.ui.QuickSettings.Elements
import com.android.systemui.qs.shared.ui.QuickSettings.Elements.toElementKey
import com.android.systemui.res.R

/**
 * Top block used by the QS media player mode in both QQS and QS.
 *
 * The two first user tiles are stacked on the left (each occupying half of the grid width, the
 * same width as a two column tile), while the right half is reserved for the media player. The
 * media slot is always two tile rows high, regardless of whether there is media to show.
 */
@Composable
fun ContentScope.QsMediaPlayerTopBlock(
    tiles: List<TileViewModel>,
    largeTiles: Set<TileSpec>,
    mediaVisible: Boolean,
    media: @Composable () -> Unit,
    tileHapticsViewModelFactory: TileHapticsViewModel.Factory,
    squishiness: () -> Float,
    listening: () -> Boolean,
    detailsViewModel: DetailsViewModel?,
    modifier: Modifier = Modifier,
) {
    val firstTiles = remember(tiles) { tiles.take(2) }
    val bounceables = remember(firstTiles) { List(firstTiles.size) { BounceableTileViewModel() } }
    val scope = rememberCoroutineScope()
    val verticalSpacing = dimensionResource(R.dimen.qs_tile_margin_vertical)
    val horizontalSpacing = dimensionResource(R.dimen.qs_tile_margin_horizontal)
    val tileHeight = CommonTileDefaults.TileHeight

    TileListener(firstTiles, listening)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(verticalSpacing),
        ) {
            repeat(2) { index ->
                val tile = firstTiles.getOrNull(index)
                if (tile == null) {
                    Spacer(modifier = Modifier.fillMaxWidth().height(tileHeight))
                } else {
                    key(tile.spec) {
                        Element(tile.spec.toElementKey(), Modifier) {
                            Tile(
                                tile = tile,
                                iconOnly = !largeTiles.contains(tile.spec),
                                squishiness = squishiness,
                                coroutineScope = scope,
                                bounceableInfo =
                                    BounceableInfo(
                                        bounceable = bounceables[index],
                                        previousTile = null,
                                        nextTile = null,
                                        bounceEnd = false,
                                    ),
                                tileHapticsViewModelFactory = tileHapticsViewModelFactory,
                                detailsViewModel = detailsViewModel,
                                isVisible = listening,
                            )
                        }
                    }
                }
            }
        }

        QsMediaPlayerMediaSlot(
            mediaVisible = mediaVisible,
            media = media,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ContentScope.QsMediaPlayerMediaSlot(
    mediaVisible: Boolean,
    media: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tileHeight = CommonTileDefaults.TileHeight
    val verticalSpacing = dimensionResource(R.dimen.qs_tile_margin_vertical)
    val slotHeight = tileHeight * 2 + verticalSpacing

    Box(
        modifier = modifier.height(slotHeight),
        contentAlignment = Alignment.Center,
    ) {
        if (mediaVisible) {
            media()
        } else {
            Element(Elements.QsMediaPlayerMedia, Modifier.fillMaxSize()) {
                QsMediaPlayerNoMediaCard(Modifier.fillMaxSize())
            }
        }
    }
}

/**
 * M3E cookie-like shape used as the large decorative corner shape in the empty media player card.
 * Matches the Cookie9Sided polygon recipe from MaterialShapes without depending on experimental
 * Material3 shape APIs.
 */
private val QsMediaPlayerCookieShape: Shape =
    object : Shape {
        private val polygon =
            RoundedPolygon.star(
                numVerticesPerRadius = 9,
                innerRadius = 0.8f,
                rounding = CornerRounding(0.5f),
            )

        override fun createOutline(
            size: Size,
            layoutDirection: LayoutDirection,
            density: Density,
        ): Outline {
            val path = polygon.toPath().asComposePath()
            val matrix =
                Matrix().apply {
                    scale(size.width / 2f, size.height / 2f)
                    translate(1f, 1f)
                    rotateZ(-90f)
                }
            path.transform(matrix)
            return Outline.Generic(path)
        }
    }

@Composable
private fun QsMediaPlayerNoMediaCard(modifier: Modifier = Modifier) {
    val colorScheme = MaterialTheme.colorScheme
    val shapeSize = 120.dp
    val shapeOverhang = 32.dp

    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(CommonTileDefaults.ActiveTileCornerRadius))
                .background(LocalAndroidColorScheme.current.surfaceEffect1)
    ) {
        Box(
            modifier =
                Modifier.align(Alignment.TopEnd)
                    .offset(x = shapeOverhang, y = -shapeOverhang)
                    .size(shapeSize)
                    .clip(QsMediaPlayerCookieShape)
                    .background(colorScheme.secondaryContainer)
        )
        Icon(
            painter = painterResource(id = R.drawable.ic_music_note),
            contentDescription = null,
            tint = colorScheme.onSecondaryContainer,
            modifier =
                Modifier.align(Alignment.TopEnd)
                    .padding(top = 20.dp, end = 20.dp)
                    .size(32.dp),
        )
        Text(
            text = stringResource(id = R.string.quick_settings_media_player_no_media),
            color = colorScheme.onSurface,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
        )
    }
}

/**
 * Renders all tiles after the two tiles already shown in [QsMediaPlayerTopBlock], in their original
 * order, using the currently configured QS grid layout (including its footer and pagination).
 */
@Composable
fun ContentScope.QsMediaPlayerRemainingTiles(
    viewModel: TileGridViewModel,
    modifier: Modifier = Modifier,
    listening: () -> Boolean = { true },
) {
    val allTiles = viewModel.tileViewModels
    val remainingTiles = remember(allTiles) { allTiles.drop(2) }
    val gridLayout = viewModel.gridLayout
    with(gridLayout) {
        TileGrid(
            tiles = remainingTiles,
            modifier = modifier,
            listening = listening,
            enableRevealEffect = false,
        )
    }
}

/**
 * Makes legacy media hosts fill the height of their slot while the QS media player mode is active.
 * Restores the previous value when the mode is turned off.
 */
@Composable
fun RememberMediaHostFillParentHeight(mediaHost: MediaHost, enabled: Boolean) {
    DisposableEffect(mediaHost, enabled) {
        if (!enabled) {
            onDispose {}
        } else {
            val previous = mediaHost.expandedMatchesParentHeight
            mediaHost.expandedMatchesParentHeight = true
            onDispose { mediaHost.expandedMatchesParentHeight = previous }
        }
    }
}
