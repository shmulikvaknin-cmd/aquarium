package com.expensetracker.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

private var cachedBarChart: ImageVector? = null

/** Bar chart icon (same shape as Material's "BarChart"), to avoid the large extended icon set. */
val Icons.Filled.BarChartIcon: ImageVector
    get() = cachedBarChart ?: materialIcon(name = "Filled.BarChartIcon") {
        materialPath {
            moveTo(5f, 9.2f); horizontalLineToRelative(3f); verticalLineTo(19f); horizontalLineTo(5f); close()
            moveTo(10.6f, 5f); horizontalLineToRelative(2.8f); verticalLineToRelative(14f); horizontalLineToRelative(-2.8f); close()
            moveTo(16.2f, 13f); horizontalLineTo(19f); verticalLineToRelative(6f); horizontalLineToRelative(-2.8f); close()
        }
    }.also { cachedBarChart = it }

private var cachedSparkle: ImageVector? = null

/** Four-point sparkle, used for the assistant tab. */
val Icons.Filled.SparkleIcon: ImageVector
    get() = cachedSparkle ?: materialIcon(name = "Filled.SparkleIcon") {
        materialPath {
            moveTo(10f, 3f)
            curveTo(10.6f, 7.4f, 12.6f, 9.4f, 17f, 10f)
            curveTo(12.6f, 10.6f, 10.6f, 12.6f, 10f, 17f)
            curveTo(9.4f, 12.6f, 7.4f, 10.6f, 3f, 10f)
            curveTo(7.4f, 9.4f, 9.4f, 7.4f, 10f, 3f)
            close()
            moveTo(18f, 14f)
            curveTo(18.3f, 16.1f, 18.9f, 16.7f, 21f, 17f)
            curveTo(18.9f, 17.3f, 18.3f, 17.9f, 18f, 20f)
            curveTo(17.7f, 17.9f, 17.1f, 17.3f, 15f, 17f)
            curveTo(17.1f, 16.7f, 17.7f, 16.1f, 18f, 14f)
            close()
        }
    }.also { cachedSparkle = it }

private var cachedWallet: ImageVector? = null

/** Simple wallet, used for the expenses tab. */
val Icons.Filled.WalletIcon: ImageVector
    get() = cachedWallet ?: materialIcon(name = "Filled.WalletIcon") {
        materialPath {
            moveTo(4f, 6f); horizontalLineTo(18f); verticalLineTo(8f); horizontalLineTo(5f)
            verticalLineTo(18f); horizontalLineTo(19f); verticalLineTo(15f); horizontalLineTo(21f)
            verticalLineTo(20f); horizontalLineTo(3f); verticalLineTo(7f)
            curveTo(3f, 6.4f, 3.4f, 6f, 4f, 6f); close()
            moveTo(13f, 10f); horizontalLineTo(21f); verticalLineTo(14f); horizontalLineTo(13f); close()
            moveTo(15.5f, 11f); horizontalLineTo(17f); verticalLineTo(13f); horizontalLineTo(15.5f); close()
        }
    }.also { cachedWallet = it }

private var cachedMic: ImageVector? = null

/** Microphone, for voice commands. */
val Icons.Filled.MicIcon: ImageVector
    get() = cachedMic ?: materialIcon(name = "Filled.MicIcon") {
        materialPath {
            moveTo(12f, 14f)
            curveTo(13.66f, 14f, 15f, 12.66f, 15f, 11f); verticalLineTo(5f)
            curveTo(15f, 3.34f, 13.66f, 2f, 12f, 2f)
            curveTo(10.34f, 2f, 9f, 3.34f, 9f, 5f); verticalLineTo(11f)
            curveTo(9f, 12.66f, 10.34f, 14f, 12f, 14f); close()
            moveTo(17.3f, 11f)
            curveTo(17.3f, 14f, 14.76f, 16.1f, 12f, 16.1f)
            curveTo(9.24f, 16.1f, 6.7f, 14f, 6.7f, 11f); horizontalLineTo(5f)
            curveTo(5f, 14.41f, 7.72f, 17.23f, 11f, 17.72f); verticalLineTo(21f); horizontalLineTo(13f); verticalLineTo(17.72f)
            curveTo(16.28f, 17.24f, 19f, 14.42f, 19f, 11f); horizontalLineTo(17.3f); close()
        }
    }.also { cachedMic = it }
