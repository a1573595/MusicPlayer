package com.a1573595.musicplayer.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage

@OptIn(ExperimentalTestApi::class)
internal fun SemanticsNodeInteraction.image(): ImageBitmap = captureToImage()
