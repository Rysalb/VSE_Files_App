package com.vse.files.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight bespoke vector icon set replacing the 11.5 MB material-icons-extended library.
 */
object VseIcons {

    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()
    }

    val DocumentScanner: ImageVector by lazy {
        icon("DocumentScanner") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 7f); verticalLineTo(4f); horizontalLineTo(7f)
                moveTo(17f, 4f); horizontalLineTo(20f); verticalLineTo(7f)
                moveTo(20f, 17f); verticalLineTo(20f); horizontalLineTo(17f)
                moveTo(7f, 20f); horizontalLineTo(4f); verticalLineTo(17f)
                moveTo(7f, 8f); horizontalLineTo(17f); verticalLineTo(16f); horizontalLineTo(7f); close()
                moveTo(3f, 12f); horizontalLineTo(21f)
            }
        }
    }

    val FolderOpen: ImageVector by lazy {
        icon("FolderOpen") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3f, 7f); verticalLineTo(18f); horizontalLineTo(19f); lineTo(21f, 10f); horizontalLineTo(9f); lineTo(7.5f, 8f); horizontalLineTo(3f)
                moveTo(3f, 7f); verticalLineTo(5f); horizontalLineTo(9f); lineTo(11f, 7f); horizontalLineTo(19f); verticalLineTo(10f)
            }
        }
    }

    val DarkMode: ImageVector by lazy {
        icon("DarkMode") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(20f, 14.5f)
                arcTo(8f, 8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 9.5f, 4f)
                arcTo(6.5f, 6.5f, 0f, isMoreThanHalf = false, isPositiveArc = false, 20f, 14.5f)
                close()
            }
        }
    }

    val LightMode: ImageVector by lazy {
        icon("LightMode") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 8f); arcTo(4f, 4f, 0f, true, true, 11.99f, 8f); close()
                moveTo(12f, 2f); verticalLineTo(4f)
                moveTo(12f, 20f); verticalLineTo(22f)
                moveTo(4f, 12f); horizontalLineTo(2f)
                moveTo(22f, 12f); horizontalLineTo(20f)
                moveTo(5.6f, 5.6f); lineTo(7f, 7f)
                moveTo(17f, 17f); lineTo(18.4f, 18.4f)
                moveTo(18.4f, 5.6f); lineTo(17f, 7f)
                moveTo(7f, 17f); lineTo(5.6f, 18.4f)
            }
        }
    }

    val StarOutline: ImageVector by lazy {
        icon("StarOutline") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3f); lineTo(14.8f, 8.7f); lineTo(21f, 9.6f); lineTo(16.5f, 14f)
                lineTo(17.6f, 20.2f); lineTo(12f, 17.3f); lineTo(6.4f, 20.2f); lineTo(7.5f, 14f)
                lineTo(3f, 9.6f); lineTo(9.2f, 8.7f); close()
            }
        }
    }

    val StarFilled: ImageVector by lazy {
        icon("StarFilled") {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
                moveTo(12f, 3f); lineTo(14.8f, 8.7f); lineTo(21f, 9.6f); lineTo(16.5f, 14f)
                lineTo(17.6f, 20.2f); lineTo(12f, 17.3f); lineTo(6.4f, 20.2f); lineTo(7.5f, 14f)
                lineTo(3f, 9.6f); lineTo(9.2f, 8.7f); close()
            }
        }
    }

    val Rename: ImageVector by lazy {
        icon("Rename") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 20f); horizontalLineTo(8.5f); lineTo(19f, 9.5f); lineTo(14.5f, 5f); lineTo(4f, 15.5f); close()
                moveTo(12.5f, 7f); lineTo(17f, 11.5f)
            }
        }
    }

    val FlashOn: ImageVector by lazy {
        icon("FlashOn") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(13f, 2f); lineTo(5f, 13f); horizontalLineTo(12f); lineTo(11f, 22f); lineTo(19f, 11f); horizontalLineTo(12f); close()
            }
        }
    }

    val FlashOff: ImageVector by lazy {
        icon("FlashOff") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(13f, 2f); lineTo(9.5f, 6.8f)
                moveTo(7f, 10.2f); lineTo(5f, 13f); horizontalLineTo(12f); lineTo(11f, 22f); lineTo(15.5f, 15.8f)
                moveTo(3f, 3f); lineTo(21f, 21f)
            }
        }
    }

    val GridOn: ImageVector by lazy {
        icon("GridOn") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 4f); horizontalLineTo(20f); verticalLineTo(20f); horizontalLineTo(4f); close()
                moveTo(9.3f, 4f); verticalLineTo(20f)
                moveTo(14.7f, 4f); verticalLineTo(20f)
                moveTo(4f, 9.3f); horizontalLineTo(20f)
                moveTo(4f, 14.7f); horizontalLineTo(20f)
            }
        }
    }

    val GridOff: ImageVector by lazy {
        icon("GridOff") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 4f); horizontalLineTo(20f); verticalLineTo(20f); horizontalLineTo(4f); close()
                moveTo(3f, 3f); lineTo(21f, 21f)
            }
        }
    }

    val AutoEdge: ImageVector by lazy {
        icon("AutoEdge") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5f, 19f); lineTo(15f, 9f)
                moveTo(16f, 4f); verticalLineTo(7f); moveTo(14.5f, 5.5f); horizontalLineTo(17.5f)
                moveTo(19f, 10f); verticalLineTo(13f); moveTo(17.5f, 11.5f); horizontalLineTo(20.5f)
                moveTo(8f, 4f); verticalLineTo(6.5f); moveTo(6.75f, 5.25f); horizontalLineTo(9.25f)
            }
        }
    }

    val PhotoLibrary: ImageVector by lazy {
        icon("PhotoLibrary") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 5f); horizontalLineTo(17f); verticalLineTo(17f); horizontalLineTo(4f); close()
                moveTo(7f, 20f); horizontalLineTo(20f); verticalLineTo(8f)
                moveTo(6f, 14f); lineTo(9.5f, 10.5f); lineTo(12.5f, 13.5f); lineTo(14.5f, 11.5f); lineTo(16.5f, 14f)
            }
        }
    }

    val Crop: ImageVector by lazy {
        icon("Crop") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(7f, 3f); verticalLineTo(17f); horizontalLineTo(21f)
                moveTo(3f, 7f); horizontalLineTo(17f); verticalLineTo(21f)
            }
        }
    }

    val RotateRight: ImageVector by lazy {
        icon("RotateRight") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(19f, 12f); arcTo(7f, 7f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12f, 5f)
                horizontalLineTo(17f)
                moveTo(14.5f, 2.5f); lineTo(17.5f, 5f); lineTo(14.5f, 7.5f)
            }
        }
    }

    val Tune: ImageVector by lazy {
        icon("Tune") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 6f); horizontalLineTo(20f)
                moveTo(4f, 12f); horizontalLineTo(20f)
                moveTo(4f, 18f); horizontalLineTo(20f)
                moveTo(9f, 4f); verticalLineTo(8f)
                moveTo(15f, 10f); verticalLineTo(14f)
                moveTo(10f, 16f); verticalLineTo(20f)
            }
        }
    }

    val AddAPhoto: ImageVector by lazy {
        icon("AddAPhoto") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 8f); horizontalLineTo(8f); lineTo(9.5f, 5.5f); horizontalLineTo(14.5f); lineTo(16f, 8f); horizontalLineTo(20f)
                verticalLineTo(19f); horizontalLineTo(4f); close()
                moveTo(12f, 11f); verticalLineTo(16f)
                moveTo(9.5f, 13.5f); horizontalLineTo(14.5f)
            }
        }
    }

    val Code: ImageVector by lazy {
        icon("Code") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(8f, 7f); lineTo(3f, 12f); lineTo(8f, 17f)
                moveTo(16f, 7f); lineTo(21f, 12f); lineTo(16f, 17f)
                moveTo(13.5f, 5f); lineTo(10.5f, 19f)
            }
        }
    }

    val ContentCopy: ImageVector by lazy {
        icon("ContentCopy") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9f, 9f); horizontalLineTo(20f); verticalLineTo(20f); horizontalLineTo(9f); close()
                moveTo(15f, 9f); verticalLineTo(4f); horizontalLineTo(4f); verticalLineTo(15f); horizontalLineTo(9f)
            }
        }
    }

    val FolderZip: ImageVector by lazy {
        icon("FolderZip") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3f, 6f); horizontalLineTo(10f); lineTo(12f, 8f); horizontalLineTo(21f); verticalLineTo(19f); horizontalLineTo(3f); close()
                moveTo(12f, 11f); verticalLineTo(16f)
            }
        }
    }

    val FileDoc: ImageVector by lazy {
        icon("FileDoc") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6f, 3f); horizontalLineTo(14f); lineTo(18f, 7f); verticalLineTo(21f); horizontalLineTo(6f); close()
                moveTo(14f, 3f); verticalLineTo(7f); horizontalLineTo(18f)
            }
        }
    }

    val DownloadSave: ImageVector by lazy {
        icon("DownloadSave") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 4f); verticalLineTo(15f)
                moveTo(7.5f, 10.5f); lineTo(12f, 15f); lineTo(16.5f, 10.5f)
                moveTo(5f, 19f); horizontalLineTo(19f)
            }
        }
    }

    val ArrowBack: ImageVector by lazy {
        icon("ArrowBack") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(19f, 12f); horizontalLineTo(5f)
                moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f)
            }
        }
    }

    val ArrowForward: ImageVector by lazy {
        icon("ArrowForward") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5f, 12f); horizontalLineTo(19f)
                moveTo(13f, 6f); lineTo(19f, 12f); lineTo(13f, 18f)
            }
        }
    }

    val ChevronLeft: ImageVector by lazy {
        icon("ChevronLeft") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(15f, 6f); lineTo(9f, 12f); lineTo(15f, 18f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        icon("ChevronRight") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9f, 6f); lineTo(15f, 12f); lineTo(9f, 18f)
            }
        }
    }

    val Check: ImageVector by lazy {
        icon("Check") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5f, 12.5f); lineTo(9.5f, 17f); lineTo(19f, 7f)
            }
        }
    }

    val Close: ImageVector by lazy {
        icon("Close") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6f, 6f); lineTo(18f, 18f)
                moveTo(18f, 6f); lineTo(6f, 18f)
            }
        }
    }

    val Search: ImageVector by lazy {
        icon("Search") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(10.5f, 4.5f); arcTo(6f, 6f, 0f, true, true, 10.49f, 4.5f); close()
                moveTo(15f, 15f); lineTo(20f, 20f)
            }
        }
    }

    val Share: ImageVector by lazy {
        icon("Share") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 15f); verticalLineTo(4f)
                moveTo(8f, 8f); lineTo(12f, 4f); lineTo(16f, 8f)
                moveTo(5f, 13f); verticalLineTo(19f); horizontalLineTo(19f); verticalLineTo(13f)
            }
        }
    }

    val Delete: ImageVector by lazy {
        icon("Delete") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 6f); horizontalLineTo(20f)
                moveTo(9f, 6f); verticalLineTo(4f); horizontalLineTo(15f); verticalLineTo(6f)
                moveTo(6f, 6f); lineTo(7f, 20f); horizontalLineTo(17f); lineTo(18f, 6f)
                moveTo(10f, 10.5f); verticalLineTo(16f)
                moveTo(14f, 10.5f); verticalLineTo(16f)
            }
        }
    }

    val MoreVert: ImageVector by lazy {
        icon("MoreVert") {
            val f = SolidColor(Color.Black)
            path(fill = f, pathFillType = PathFillType.NonZero) {
                moveTo(12f, 5f); arcTo(1.3f, 1.3f, 0f, true, true, 11.99f, 5f); close()
                moveTo(12f, 11f); arcTo(1.3f, 1.3f, 0f, true, true, 11.99f, 11f); close()
                moveTo(12f, 17f); arcTo(1.3f, 1.3f, 0f, true, true, 11.99f, 17f); close()
            }
        }
    }

    val Lock: ImageVector by lazy {
        icon("Lock") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5f, 11f); horizontalLineTo(19f); verticalLineTo(20f); horizontalLineTo(5f); close()
                moveTo(8f, 11f); verticalLineTo(7.5f); arcTo(4f, 4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 16f, 7.5f); verticalLineTo(11f)
            }
        }
    }

    val Warning: ImageVector by lazy {
        icon("Warning") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3.5f); lineTo(21f, 19.5f); horizontalLineTo(3f); close()
                moveTo(12f, 9.5f); verticalLineTo(14f)
                moveTo(12f, 16.8f); verticalLineTo(17.1f)
            }
        }
    }

    val AddPlus: ImageVector by lazy {
        icon("AddPlus") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 5f); verticalLineTo(19f)
                moveTo(5f, 12f); horizontalLineTo(19f)
            }
        }
    }

    val SwapConvert: ImageVector by lazy {
        icon("SwapConvert") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 8f); horizontalLineTo(19f)
                moveTo(15f, 4.5f); lineTo(19f, 8f); lineTo(15f, 11.5f)
                moveTo(20f, 16f); horizontalLineTo(5f)
                moveTo(9f, 12.5f); lineTo(5f, 16f); lineTo(9f, 19.5f)
            }
        }
    }

    val MergeLayers: ImageVector by lazy {
        icon("MergeLayers") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 8f); lineTo(12f, 4f); lineTo(20f, 8f); lineTo(12f, 12f); close()
                moveTo(4f, 13f); lineTo(12f, 17f); lineTo(20f, 13f)
                moveTo(4f, 17.5f); lineTo(12f, 21f); lineTo(20f, 17.5f)
            }
        }
    }

    val LanguageGlobe: ImageVector by lazy {
        icon("LanguageGlobe") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3f); arcTo(9f, 9f, 0f, true, true, 11.99f, 3f); close()
                moveTo(3.5f, 12f); horizontalLineTo(20.5f)
                moveTo(12f, 3f); curveTo(14.8f, 6f, 14.8f, 18f, 12f, 21f)
                moveTo(12f, 3f); curveTo(9.2f, 6f, 9.2f, 18f, 12f, 21f)
            }
        }
    }

    val ArrowUp: ImageVector by lazy {
        icon("ArrowUp") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6f, 15f); lineTo(12f, 9f); lineTo(18f, 15f)
            }
        }
    }

    val ArrowDown: ImageVector by lazy {
        icon("ArrowDown") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6f, 9f); lineTo(12f, 15f); lineTo(18f, 9f)
            }
        }
    }

    val SettingsGear: ImageVector by lazy {
        icon("SettingsGear") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                // Center ring
                moveTo(12f, 8.7f)
                arcTo(3.3f, 3.3f, 0f, true, true, 11.99f, 8.7f)
                close()
                // Crisp minimal 8-tooth gear outline
                moveTo(12f, 2.5f); lineTo(13.6f, 4.4f); lineTo(16.1f, 3.9f); lineTo(16.8f, 6.3f)
                lineTo(19.2f, 7.2f); lineTo(18.7f, 9.7f); lineTo(20.6f, 11.4f); lineTo(19.3f, 13.6f)
                lineTo(20.0f, 16.0f); lineTo(17.7f, 17.2f); lineTo(17.2f, 19.7f); lineTo(14.7f, 19.4f)
                lineTo(13.0f, 21.3f); lineTo(10.8f, 20.0f); lineTo(8.4f, 20.7f); lineTo(7.2f, 18.4f)
                lineTo(4.7f, 17.9f); lineTo(5.0f, 15.4f); lineTo(3.1f, 13.7f); lineTo(4.4f, 11.5f)
                lineTo(3.7f, 9.1f); lineTo(6.0f, 7.9f); lineTo(6.5f, 5.4f); lineTo(9.0f, 5.7f)
                lineTo(10.7f, 3.8f); close()
            }
        }
    }

    val HomeFiles: ImageVector by lazy {
        icon("HomeFiles") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3f, 10.5f); lineTo(12f, 3f); lineTo(21f, 10.5f)
                moveTo(5.5f, 9.5f); verticalLineTo(20f); horizontalLineTo(18.5f); verticalLineTo(9.5f)
            }
        }
    }

    val ClockRecent: ImageVector by lazy {
        icon("ClockRecent") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3f); arcTo(9f, 9f, 0f, true, true, 11.99f, 3f); close()
                moveTo(12f, 7f); verticalLineTo(12f); lineTo(15.5f, 14f)
            }
        }
    }

    val GridTools: ImageVector by lazy {
        icon("GridTools") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 4f); horizontalLineTo(10f); verticalLineTo(10f); horizontalLineTo(4f); close()
                moveTo(14f, 4f); horizontalLineTo(20f); verticalLineTo(10f); horizontalLineTo(14f); close()
                moveTo(4f, 14f); horizontalLineTo(10f); verticalLineTo(20f); horizontalLineTo(4f); close()
                moveTo(14f, 14f); horizontalLineTo(20f); verticalLineTo(20f); horizontalLineTo(14f); close()
            }
        }
    }

    val ViewGrid: ImageVector by lazy {
        icon("ViewGrid") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 4f); horizontalLineTo(10f); verticalLineTo(10f); horizontalLineTo(4f); close()
                moveTo(14f, 4f); horizontalLineTo(20f); verticalLineTo(10f); horizontalLineTo(14f); close()
                moveTo(4f, 14f); horizontalLineTo(10f); verticalLineTo(20f); horizontalLineTo(4f); close()
                moveTo(14f, 14f); horizontalLineTo(20f); verticalLineTo(20f); horizontalLineTo(14f); close()
            }
        }
    }

    val ViewList: ImageVector by lazy {
        icon("ViewList") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 7f); horizontalLineTo(20f)
                moveTo(4f, 12f); horizontalLineTo(20f)
                moveTo(4f, 17f); horizontalLineTo(20f)
            }
        }
    }

    val SortLines: ImageVector by lazy {
        icon("SortLines") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 6f); horizontalLineTo(16f)
                moveTo(4f, 12f); horizontalLineTo(12f)
                moveTo(4f, 18f); horizontalLineTo(8f)
                moveTo(18f, 9f); verticalLineTo(19f)
                moveTo(15f, 16f); lineTo(18f, 19f); lineTo(21f, 16f)
            }
        }
    }

    val BookmarkOutline: ImageVector by lazy {
        icon("BookmarkOutline") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6f, 4f); horizontalLineTo(18f); verticalLineTo(20.5f); lineTo(12f, 16.5f); lineTo(6f, 20.5f); close()
            }
        }
    }

    val BookmarkFilled: ImageVector by lazy {
        icon("BookmarkFilled") {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
                moveTo(6f, 4f); horizontalLineTo(18f); verticalLineTo(20.5f); lineTo(12f, 16.5f); lineTo(6f, 20.5f); close()
            }
        }
    }

    val PenDraw: ImageVector by lazy {
        icon("PenDraw") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 20f); lineTo(8.5f, 19f); lineTo(19.5f, 8f); lineTo(16f, 4.5f); lineTo(5f, 15.5f); close()
                moveTo(14f, 6.5f); lineTo(17.5f, 10f)
            }
        }
    }

    val Highlighter: ImageVector by lazy {
        icon("Highlighter") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9f, 11f); lineTo(15f, 5f); lineTo(19f, 9f); lineTo(13f, 15f); close()
                moveTo(9f, 11f); lineTo(6f, 16f); lineTo(8f, 18f); lineTo(13f, 15f)
                moveTo(4f, 20f); horizontalLineTo(13f)
            }
        }
    }

    val SwipePages: ImageVector by lazy {
        icon("SwipePages") {
            val s = SolidColor(Color.Black)
            path(stroke = s, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 5f); horizontalLineTo(10.5f); verticalLineTo(19f); horizontalLineTo(4f); close()
                moveTo(13.5f, 5f); horizontalLineTo(20f); verticalLineTo(19f); horizontalLineTo(13.5f); close()
            }
        }
    }

    val MoreDots: ImageVector by lazy {
        icon("MoreDots") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 5f); arcTo(1.5f, 1.5f, 0f, true, true, 11.99f, 5f); close()
                moveTo(12f, 10.5f); arcTo(1.5f, 1.5f, 0f, true, true, 11.99f, 10.5f); close()
                moveTo(12f, 16f); arcTo(1.5f, 1.5f, 0f, true, true, 11.99f, 16f); close()
            }
        }
    }
}
