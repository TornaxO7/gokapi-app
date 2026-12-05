package dev.tornax.gokapi.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Stroke icons copied 1:1 from the SVGs in `docs/design.html` (24×24 viewBox).
 * Use with `Icon(…, tint = …)`; the black stroke is replaced by the tint.
 */
object GkIcons {

    private fun circle(cx: Float, cy: Float, r: Float) =
        "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0"

    private fun rect(x: Float, y: Float, w: Float, h: Float, rx: Float) =
        "M${x + rx} ${y}h${w - 2 * rx}a$rx $rx 0 0 1 $rx ${rx}v${h - 2 * rx}a$rx $rx 0 0 1 ${-rx} ${rx}" +
            "h${-(w - 2 * rx)}a$rx $rx 0 0 1 ${-rx} ${-rx}v${-(h - 2 * rx)}a$rx $rx 0 0 1 $rx ${-rx}z"

    private fun stroke(
        name: String,
        width: Float,
        vararg paths: String,
        round: Boolean = true,
        roundCap: Boolean = round,
    ): ImageVector {
        val builder = ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        )
        for (d in paths) {
            builder.addPath(
                pathData = PathParser().parsePathString(d).toNodes(),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = width,
                strokeLineCap = if (roundCap) StrokeCap.Round else StrokeCap.Butt,
                strokeLineJoin = if (round) StrokeJoin.Round else StrokeJoin.Miter,
            )
        }
        return builder.build()
    }

    val Search = stroke("search", 2f, circle(11f, 11f, 7f), "m20 20-3.5-3.5", round = false, roundCap = true)
    val Chevron = stroke("chevron", 2f, "m9 6 6 6-6 6", round = false, roundCap = true)
    val Plus = stroke("plus", 2.4f, "M12 5v14M5 12h14", round = false, roundCap = true)
    val Logout = stroke("logout", 2f, "M15 4h3a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-3M10 8l-4 4 4 4M6 12h10")
    val Back = stroke("back", 2f, "M19 12H5M11 6l-6 6 6 6")
    val Close = stroke("close", 2f, "M6 6l12 12M18 6 6 18", round = false, roundCap = true)
    val Link = stroke(
        "link", 1.9f,
        "M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1",
        "M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1",
    )
    val Zap = stroke("zap", 1.9f, "M13 2 4 14h7l-1 8 9-12h-7z")
    val Qr = stroke(
        "qr", 1.9f,
        rect(3f, 3f, 7f, 7f, 1f), rect(14f, 3f, 7f, 7f, 1f), rect(3f, 14f, 7f, 7f, 1f),
        "M14 14h3v3h-3zM18 18h3v3h-3zM14 20h1M20 14h1",
        roundCap = false,
    )
    val Share = stroke(
        "share", 1.9f,
        circle(18f, 5f, 3f), circle(6f, 12f, 3f), circle(18f, 19f, 3f),
        "m8.6 13.5 6.8 4M15.4 6.5l-6.8 4",
    )
    val Eye = stroke("eye", 1.9f, "M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z", circle(12f, 12f, 3f))
    val EyeClosed = stroke(
        "eye_closed", 1.9f,
        "M2 10s3.6 6 10 6 10-6 10-6",
        "M4.6 13.1 3 15M9 15.6l-.5 2.4M15 15.6l.5 2.4M19.4 13.1 21 15",
    )
    val Download = stroke("download", 1.9f, "M12 4v11M7 10l5 5 5-5M5 20h14")
    val Edit = stroke("edit", 1.9f, "M4 20h4L19 9a2.8 2.8 0 0 0-4-4L4 16z", "m13.5 6.5 4 4")
    val Trash = stroke("trash", 1.9f, "M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3")
    val Alert = stroke("alert", 2f, circle(12f, 12f, 9f), "M12 7.5v5.5M12 16.5v.01")
    val Copy = stroke("copy", 2f, rect(9f, 9f, 11f, 11f, 2f), "M5 15V5a1 1 0 0 1 1-1h10")
    val Upload = stroke("upload", 2.2f, "M12 19V8M7 12l5-5 5 5M5 4h14")
    val Check = stroke("check", 2.4f, "m5 12 5 5L20 7")
    val CloudUpload = stroke(
        "cloud_upload", 2f,
        "M17.5 19a4.5 4.5 0 1 0-1.4-8.8A6 6 0 0 0 4.5 12.5 3.5 3.5 0 0 0 6 19z",
        "M12 16v-5",
        "m9.5 13.5 2.5-2.5 2.5 2.5",
    )
    val FileOutline = stroke(
        "file_outline", 1.9f,
        "M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z",
        "M14 3v5h5",
        roundCap = false,
    )

    /** Filled two-tone file icon of the file list. Use with `Image`, not `Icon`. */
    fun fileFilled(body: Color, fold: Color): ImageVector =
        ImageVector.Builder("file_filled", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z").toNodes(),
                fill = SolidColor(body),
            )
            .addPath(
                pathData = PathParser().parsePathString("M14 3v5h5z").toNodes(),
                fill = SolidColor(fold),
            )
            .build()
}
