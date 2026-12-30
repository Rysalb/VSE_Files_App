package com.vse.files.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Bespoke, crisp 24dp vector icon set tailored for every utility card in the VSE Tools Hub.
 */
object ToolIcons {

    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()

    private val strokePaint = SolidColor(Color.Black)

    val ImageToPdf: ImageVector by lazy {
        icon("ImageToPdf") {
            path(stroke = strokePaint, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3.5f, 5.5f); horizontalLineTo(13.5f); verticalLineTo(15.5f); horizontalLineTo(3.5f); close()
                moveTo(3.5f, 13f); lineTo(7f, 9.5f); lineTo(10f, 12.5f); lineTo(12f, 10.5f); lineTo(13.5f, 12.5f)
                moveTo(15.5f, 11.5f); horizontalLineTo(20.5f); verticalLineTo(20.5f); horizontalLineTo(11.5f); verticalLineTo(17.5f)
                moveTo(15.5f, 15.5f); horizontalLineTo(18.5f)
            }
        }
    }

    val PdfToWord: ImageVector by lazy {
        icon("PdfToWord") {
            path(stroke = strokePaint, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 4f); horizontalLineTo(11f); verticalLineTo(13f); horizontalLineTo(4f); close()
                moveTo(13.5f, 8.5f); horizontalLineTo(20f); lineTo(18f, 6.5f)
                moveTo(13.5f, 11.5f); horizontalLineTo(20.5f); verticalLineTo(20f); horizontalLineTo(12.5f); verticalLineTo(15f)
                moveTo(14.5f, 14.5f); lineTo(15.4f, 18f); lineTo(16.5f, 15.4f); lineTo(17.6f, 18f); lineTo(18.5f, 14.5f)
            }
        }
    }

    val OfficeToPdf: ImageVector by lazy {
        icon("OfficeToPdf") {
            path(stroke = strokePaint, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5f, 3.5f); horizontalLineTo(14f); lineTo(19f, 8.5f); verticalLineTo(20.5f); horizontalLineTo(5f); close()
                moveTo(14f, 3.5f); verticalLineTo(8.5f); horizontalLineTo(19f)
                moveTo(8.5f, 12.5f); horizontalLineTo(15.5f)
                moveTo(8.5f, 16f); horizontalLineTo(13f)
            }
        }
    }

    val PdfToImage: ImageVector by lazy {
        icon("PdfToImage") {
            path(stroke = strokePaint, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 5f); horizontalLineTo(20f); verticalLineTo(19f); horizontalLineTo(4f); close()
                moveTo(4f, 15.5f); lineTo(8.5f, 11f); lineTo(12.5f, 15f); lineTo(16f, 11.5f); lineTo(20f, 15.5f)
                moveTo(9f, 9f); arcTo(1.2f, 1.2f, 0f, true, true, 8.99f, 9f); close()
            }
        }
    }

    val PdfToText: ImageVector by lazy {
        icon("PdfToText") {
            path(stroke = strokePaint, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5f, 5.5f); horizontalLineTo(19f)
                moveTo(12f, 5.5f); verticalLineTo(18.5f)
                moveTo(9f, 18.5f); horizontalLineTo(15f)
                moveTo(5f, 5.5f); verticalLineTo(8f)
                moveTo(19f, 5.5f); verticalLineTo(8f)
            }
        }
    }

    val SplitPages: ImageVector by lazy {
        icon("SplitPages") {
            path(stroke = strokePaint, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3.5f, 6f); horizontalLineTo(9.5f); verticalLineTo(18f); horizontalLineTo(3.5f); close()
                moveTo(14.5f, 6f); horizontalLineTo(20.5f); verticalLineTo(18f); horizontalLineTo(14.5f); close()
                moveTo(12f, 3.5f); verticalLineTo(6.5f)
                moveTo(12f, 10.5f); verticalLineTo(13.5f)
                moveTo(12f, 17.5f); verticalLineTo(20.5f)
            }
        }
    }

    val CompressBox: ImageVector by lazy {
        icon("CompressBox") {
            path(stroke = strokePaint, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 9f); lineTo(9f, 9f); lineTo(9f, 4f)
                moveTo(20f, 9f); lineTo(15f, 9f); lineTo(15f, 4f)
                moveTo(4f, 15f); lineTo(9f, 15f); lineTo(9f, 20f)
                moveTo(20f, 15f); lineTo(15f, 15f); lineTo(15f, 20f)
                moveTo(3.5f, 3.5f); lineTo(9f, 9f)
                moveTo(20.5f, 3.5f); lineTo(15f, 9f)
                moveTo(3.5f, 20.5f); lineTo(9f, 15f)
                moveTo(20.5f, 20.5f); lineTo(15f, 15f)
            }
        }
    }

    val RotatePage: ImageVector by lazy {
        icon("RotatePage") {
            path(stroke = strokePaint, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(19f, 12f)
                arcTo(7f, 7f, 0f, isMoreThanHalf = true, isPositiveArc = true, 16.9f, 7f)
                moveTo(17f, 3.5f); verticalLineTo(7.5f); horizontalLineTo(13f)
            }
        }
    }

    val RedactBar: ImageVector by lazy {
        icon("RedactBar") {
            path(stroke = strokePaint, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 5f); horizontalLineTo(20f); verticalLineTo(19f); horizontalLineTo(4f); close()
                moveTo(7f, 15.5f); horizontalLineTo(13f)
            }
            path(fill = strokePaint) {
                moveTo(6.5f, 8.5f); horizontalLineTo(17.5f); verticalLineTo(12.2f); horizontalLineTo(6.5f); close()
            }
        }
    }

    val SignNib: ImageVector by lazy {
        icon("SignNib") {
            path(stroke = strokePaint, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 19.5f); horizontalLineTo(20f)
                moveTo(5.5f, 15.5f); curveTo(7.5f, 11f, 9f, 11f, 9.5f, 14.5f)
                curveTo(10f, 16.5f, 12f, 15.5f, 13.5f, 13.5f)
                curveTo(14.5f, 12f, 16f, 14.5f, 18.5f, 14.5f)
                moveTo(15f, 4f); lineTo(19f, 8f); lineTo(14.5f, 12.5f); lineTo(12f, 12f); lineTo(12.5f, 9.5f); close()
            }
        }
    }

    val FormCheck: ImageVector by lazy {
        icon("FormCheck") {
            path(stroke = strokePaint, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 4.5f); horizontalLineTo(20f); verticalLineTo(19.5f); horizontalLineTo(4f); close()
                moveTo(7.5f, 9.5f); lineTo(9f, 11f); lineTo(11.5f, 8.2f)
                moveTo(13.5f, 9.5f); horizontalLineTo(17.5f)
                moveTo(7.5f, 14.5f); horizontalLineTo(17.5f)
            }
        }
    }

    val ExcelGrid: ImageVector by lazy {
        icon("ExcelGrid") {
            path(stroke = strokePaint, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3.5f, 4.5f); horizontalLineTo(20.5f); verticalLineTo(19.5f); horizontalLineTo(3.5f); close()
                moveTo(3.5f, 9.5f); horizontalLineTo(20.5f)
                moveTo(3.5f, 14.5f); horizontalLineTo(20.5f)
                moveTo(9.5f, 4.5f); verticalLineTo(19.5f)
                moveTo(15f, 9.5f); verticalLineTo(19.5f)
            }
        }
    }

    val SlidesDeck: ImageVector by lazy {
        icon("SlidesDeck") {
            path(stroke = strokePaint, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3.5f, 5f); horizontalLineTo(20.5f); verticalLineTo(16f); horizontalLineTo(3.5f); close()
                moveTo(12f, 16f); verticalLineTo(20f)
                moveTo(8f, 20f); horizontalLineTo(16f)
                moveTo(7.5f, 12.5f); verticalLineTo(10f)
                moveTo(12f, 12.5f); verticalLineTo(8.5f)
                moveTo(16.5f, 12.5f); verticalLineTo(11f)
            }
        }
    }

    val MailMergeIcon: ImageVector by lazy {
        icon("MailMergeIcon") {
            path(stroke = strokePaint, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3.5f, 6.5f); horizontalLineTo(17.5f); verticalLineTo(17.5f); horizontalLineTo(3.5f); close()
                moveTo(3.5f, 6.5f); lineTo(10.5f, 12.5f); lineTo(17.5f, 6.5f)
                moveTo(7f, 4f); horizontalLineTo(20.5f); verticalLineTo(14.5f)
            }
        }
    }

    val IdCardBadge: ImageVector by lazy {
        icon("IdCardBadge") {
            path(stroke = strokePaint, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3f, 6f); horizontalLineTo(21f); verticalLineTo(18f); horizontalLineTo(3f); close()
                moveTo(8f, 10.5f); arcTo(1.7f, 1.7f, 0f, true, true, 7.99f, 10.5f); close()
                moveTo(5.8f, 15.2f); curveTo(6.2f, 13.6f, 9.8f, 13.6f, 10.2f, 15.2f)
                moveTo(13f, 10.5f); horizontalLineTo(18.5f)
                moveTo(13f, 14f); horizontalLineTo(17f)
            }
        }
    }

    val QrCodeIcon: ImageVector by lazy {
        icon("QrCodeIcon") {
            path(stroke = strokePaint, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 4f); horizontalLineTo(10f); verticalLineTo(10f); horizontalLineTo(4f); close()
                moveTo(14f, 4f); horizontalLineTo(20f); verticalLineTo(10f); horizontalLineTo(14f); close()
                moveTo(4f, 14f); horizontalLineTo(10f); verticalLineTo(20f); horizontalLineTo(4f); close()
                moveTo(14f, 14f); horizontalLineTo(16.5f); verticalLineTo(16.5f)
                moveTo(19.5f, 14f); verticalLineTo(20f); horizontalLineTo(14f)
                moveTo(17f, 17f); horizontalLineTo(17.5f)
            }
        }
    }

    val BatchStack: ImageVector by lazy {
        icon("BatchStack") {
            path(stroke = strokePaint, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(7f, 4f); horizontalLineTo(19f); verticalLineTo(16f); horizontalLineTo(7f); close()
                moveTo(4f, 8f); verticalLineTo(20f); horizontalLineTo(16f)
                moveTo(10.5f, 8.5f); horizontalLineTo(15.5f)
                moveTo(10.5f, 12f); horizontalLineTo(14f)
            }
        }
    }

    val SearchablePdfIcon: ImageVector by lazy {
        icon("SearchablePdfIcon") {
            path(stroke = strokePaint, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 7f); horizontalLineTo(10.5f)
                moveTo(4f, 11.5f); horizontalLineTo(9f)
                moveTo(4f, 16f); horizontalLineTo(8f)
                moveTo(14.5f, 10.5f); arcTo(3.8f, 3.8f, 0f, true, true, 14.49f, 10.5f); close()
                moveTo(17.3f, 13.4f); lineTo(20.5f, 16.6f)
            }
        }
    }

    val CropFrame: ImageVector by lazy {
        icon("CropFrame") {
            path(stroke = strokePaint, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(7f, 3f); verticalLineTo(17f); horizontalLineTo(21f)
                moveTo(3f, 7f); horizontalLineTo(17f); verticalLineTo(21f)
            }
        }
    }

    val ShieldCheck: ImageVector by lazy {
        icon("ShieldCheck") {
            path(stroke = strokePaint, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3f); lineTo(19f, 6f); verticalLineTo(11.5f)
                curveTo(19f, 16f, 16f, 19.3f, 12f, 21f)
                curveTo(8f, 19.3f, 5f, 16f, 5f, 11.5f); verticalLineTo(6f); close()
                moveTo(9f, 12f); lineTo(11.2f, 14.2f); lineTo(15.3f, 9.8f)
            }
        }
    }

    val BlankDocPlus: ImageVector by lazy {
        icon("BlankDocPlus") {
            path(stroke = strokePaint, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5f, 3.5f); horizontalLineTo(14f); lineTo(19f, 8.5f); verticalLineTo(20.5f); horizontalLineTo(5f); close()
                moveTo(14f, 3.5f); verticalLineTo(8.5f); horizontalLineTo(19f)
                moveTo(12f, 11.5f); verticalLineTo(17.5f)
                moveTo(9f, 14.5f); horizontalLineTo(15f)
            }
        }
    }

    val PageNumbersIcon: ImageVector by lazy {
        icon("PageNumbersIcon") {
            path(stroke = strokePaint, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6f, 9f); horizontalLineTo(18f)
                moveTo(6f, 15f); horizontalLineTo(18f)
                moveTo(10f, 4.5f); lineTo(8.5f, 19.5f)
                moveTo(15.5f, 4.5f); lineTo(14f, 19.5f)
            }
        }
    }

    val LockOpen: ImageVector by lazy {
        icon("LockOpen") {
            path(stroke = strokePaint, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6f, 11f); horizontalLineTo(18f); verticalLineTo(20f); horizontalLineTo(6f); close()
                moveTo(8.5f, 11f); verticalLineTo(7.5f)
                curveTo(8.5f, 5f, 10.2f, 3.5f, 12.2f, 3.5f)
                curveTo(13.8f, 3.5f, 15.1f, 4.4f, 15.6f, 5.8f)
                moveTo(12f, 14.5f); verticalLineTo(16.8f)
            }
        }
    }

    val WatermarkStamp: ImageVector by lazy {
        icon("WatermarkStamp") {
            path(stroke = strokePaint, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 19f); horizontalLineTo(20f)
                moveTo(6f, 15f); horizontalLineTo(18f); verticalLineTo(12f); horizontalLineTo(6f); close()
                moveTo(10f, 12f); verticalLineTo(9f)
                curveTo(10f, 6.8f, 8.8f, 5f, 12f, 5f)
                curveTo(15.2f, 5f, 14f, 6.8f, 14f, 9f); verticalLineTo(12f)
            }
        }
    }

    val PdfToExcel: ImageVector by lazy {
        icon("PdfToExcel") {
            path(stroke = strokePaint, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 4f); horizontalLineTo(11f); verticalLineTo(13f); horizontalLineTo(4f); close()
                moveTo(13.5f, 8.5f); horizontalLineTo(20f); lineTo(18f, 6.5f)
                moveTo(12.5f, 12f); horizontalLineTo(20.5f); verticalLineTo(20f); horizontalLineTo(12.5f); close()
                moveTo(12.5f, 16f); horizontalLineTo(20.5f)
                moveTo(16.5f, 12f); verticalLineTo(20f)
            }
        }
    }
}
