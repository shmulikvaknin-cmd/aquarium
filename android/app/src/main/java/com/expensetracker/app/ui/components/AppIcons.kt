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

private var cachedCar: ImageVector? = null

/** A car, for transport expenses. */
val Icons.Filled.CarIcon: ImageVector
    get() = cachedCar ?: materialIcon(name = "Filled.CarIcon") {
        materialPath {
            moveTo(18.92f, 6.01f)
            curveTo(18.72f, 5.42f, 18.16f, 5f, 17.5f, 5f); horizontalLineTo(6.5f)
            curveTo(5.84f, 5f, 5.29f, 5.42f, 5.08f, 6.01f)
            lineTo(3f, 12f); verticalLineTo(20f)
            curveTo(3f, 20.55f, 3.45f, 21f, 4f, 21f); horizontalLineTo(5f)
            curveTo(5.55f, 21f, 6f, 20.55f, 6f, 20f); verticalLineTo(19f); horizontalLineTo(18f); verticalLineTo(20f)
            curveTo(18f, 20.55f, 18.45f, 21f, 19f, 21f); horizontalLineTo(20f)
            curveTo(20.55f, 21f, 21f, 20.55f, 21f, 20f); verticalLineTo(12f); close()
            moveTo(6.5f, 16f)
            curveTo(5.67f, 16f, 5f, 15.33f, 5f, 14.5f); curveTo(5f, 13.67f, 5.67f, 13f, 6.5f, 13f)
            curveTo(7.33f, 13f, 8f, 13.67f, 8f, 14.5f); curveTo(8f, 15.33f, 7.33f, 16f, 6.5f, 16f); close()
            moveTo(17.5f, 16f)
            curveTo(16.67f, 16f, 16f, 15.33f, 16f, 14.5f); curveTo(16f, 13.67f, 16.67f, 13f, 17.5f, 13f)
            curveTo(18.33f, 13f, 19f, 13.67f, 19f, 14.5f); curveTo(19f, 15.33f, 18.33f, 16f, 17.5f, 16f); close()
            moveTo(5f, 11f); lineTo(6.5f, 6.5f); horizontalLineTo(17.5f); lineTo(19f, 11f); close()
        }
    }.also { cachedCar = it }

private var cachedTrend: ImageVector? = null

/** A rising line, for comparisons. */
val Icons.Filled.TrendIcon: ImageVector
    get() = cachedTrend ?: materialIcon(name = "Filled.TrendIcon") {
        materialPath {
            moveTo(16f, 6f); lineTo(18.29f, 8.29f); lineTo(13.41f, 13.17f); lineTo(9.41f, 9.17f)
            lineTo(2f, 16.59f); lineTo(3.41f, 18f); lineTo(9.41f, 12f); lineTo(13.41f, 16f)
            lineTo(19.71f, 9.71f); lineTo(22f, 12f); verticalLineTo(6f); close()
        }
    }.also { cachedTrend = it }

private var cachedFood: ImageVector? = null

/** Fork and knife, for food. */
val Icons.Filled.FoodIcon: ImageVector
    get() = cachedFood ?: materialIcon(name = "Filled.FoodIcon") {
        materialPath {
            moveTo(11f, 9f); horizontalLineTo(9f); verticalLineTo(2f); horizontalLineTo(7f); verticalLineTo(9f)
            horizontalLineTo(5f); verticalLineTo(2f); horizontalLineTo(3f); verticalLineTo(9f)
            curveTo(3f, 11.12f, 4.66f, 12.84f, 6.75f, 12.97f); verticalLineTo(22f); horizontalLineTo(9.25f); verticalLineTo(12.97f)
            curveTo(11.34f, 12.84f, 13f, 11.12f, 13f, 9f); verticalLineTo(2f); horizontalLineTo(11f); close()
            moveTo(16f, 6f); verticalLineTo(14f); horizontalLineTo(18.5f); verticalLineTo(22f); horizontalLineTo(21f); verticalLineTo(2f)
            curveTo(18.24f, 2f, 16f, 4.24f, 16f, 6f); close()
        }
    }.also { cachedFood = it }
