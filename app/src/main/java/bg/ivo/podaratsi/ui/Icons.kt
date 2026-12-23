package bg.ivo.podaratsi.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Линейните иконки от дизайна (мрежа 24×24). */
private val paths = mapOf(
    "gift" to "M4 8h16a1 1 0 0 1 1 1v2a1 1 0 0 1 -1 1h-16a1 1 0 0 1 -1 -1v-2a1 1 0 0 1 1 -1z M5 12v8a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-8M12 8v13M12 8C10.5 4.5 9 3.5 7.8 3.6 6 3.8 6 7.5 12 8zm0 0c1.5-3.5 3-4.5 4.2-4.4C18 3.8 18 7.5 12 8z",
    "cake" to "M4 21h16M5 21v-7a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2v7M5 16.5c1.6 1 3.2 1 4.6 0s3-1 4.6 0 3.2 1 4.8 0M12 12V8.5M12 6c.9-.8.9-2 0-3-.9 1-.9 2.2 0 3z",
    "star" to "M12 3.5l2.4 5 5.5.7-4 3.8 1 5.4L12 15.8l-4.9 2.6 1-5.4-4-3.8 5.5-.7z",
    "tree" to "M12 2.5 16.5 8H14l4 5h-2.6l3.6 5H5l3.6-5H6l4-5H7.5zM12 18v3.5",
    "flag" to "M5 21V4M5 4h12l-2.5 4L17 12H5",
    "plus" to "M12 5v14M5 12h14",
    "bolt" to "M13 2.5 4.5 13.5H11l-1 8 8.5-11H12z",
    "back" to "M20 12H5M11 5.5 4.5 12l6.5 6.5",
    "search" to "M4.5 11a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0 -13 0z M20 20l-4.2-4.2",
    "bell" to "M6 16.5V11a6 6 0 0 1 12 0v5.5l1.8 1.8H4.2zM10 21h4",
    "users" to "M5.5 8a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0z M2.5 20a6.5 6.5 0 0 1 13 0M16 4.6a3.5 3.5 0 0 1 0 6.8M18 14.3a6.2 6.2 0 0 1 3.5 5.7",
    "cal" to "M6 5h12a2.5 2.5 0 0 1 2.5 2.5v11a2.5 2.5 0 0 1 -2.5 2.5h-12a2.5 2.5 0 0 1 -2.5 -2.5v-11a2.5 2.5 0 0 1 2.5 -2.5z M3.5 10h17M8 3v4M16 3v4",
    "bulb" to "M9 18h6M10 21h4M12 3a6 6 0 0 0-3.6 10.8c.7.5 1.1 1.3 1.1 2.1v.1h5v-.1c0-.8.4-1.6 1.1-2.1A6 6 0 0 0 12 3z",
    "check" to "m5 12.5 4.5 4.5L19 7.5",
    "close" to "M6 6l12 12M18 6 6 18",
    "heart" to "M12 20s-7.5-4.6-7.5-10.2A4.2 4.2 0 0 1 12 7.2a4.2 4.2 0 0 1 7.5 2.6C19.5 15.4 12 20 12 20z",
    "chev" to "m9 6 6 6-6 6",
    "spark" to "M10 3.5l1.7 4.6L16.3 10l-4.6 1.7L10 16.3l-1.7-4.6L3.7 10l4.6-1.9zM18 14.5l.8 2 2 .8-2 .8-.8 2-.8-2-2-.8 2-.8z",
    "history" to "M3.5 12a8.5 8.5 0 1 0 2.6-6.1L3.5 8.5M3.5 3.5v5h5M12 7.5V12l3 2",
    "wallet" to "M19 7V5.5A1.5 1.5 0 0 0 17.5 4H6a2 2 0 0 0 0 4h14v11a1 1 0 0 1-1 1H6a2 2 0 0 1-2-2V6M16 14h.01",
    "cog" to "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z",
    "edit" to "M4 20h4L19 9a2.8 2.8 0 0 0-4-4L4 16zM13.5 6.5l4 4",
    "more" to "M10.7 5.5a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0 -2.6 0z M10.7 12a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0 -2.6 0z M10.7 18.5a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0 -2.6 0z",
    "cart" to "M3 4h2.2l2.3 11h10.3l2-7.5H6.3M9 20h.01M17 20h.01",
    "leaf" to "M5 19C5 10.5 10.5 5 20 4c0 9.5-5.5 15-13.5 15zM5 19l7.5-7.5",
    "mug" to "M4 9h12v6a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5zM16 10.5h1.5a2.5 2.5 0 0 1 0 5H16M8 3.5c-.7.8-.7 1.7 0 2.5M12 3.5c-.7.8-.7 1.7 0 2.5",
    "book" to "M4 18.5V5a2 2 0 0 1 2-2h13v15H6a2 2 0 0 0-2 2 2 2 0 0 0 2 2h13v-4",
    "headph" to "M4 15v-3a8 8 0 0 1 16 0v3M4 15h3v5H5a1 1 0 0 1-1-1zM20 15h-3v5h2a1 1 0 0 0 1-1z",
    "pot" to "M3.5 9.5h17M5 9.5l1.6 9.6a1 1 0 0 0 1 .9h8.8a1 1 0 0 0 1-.9L19 9.5M12 9.5c0-3 1.5-5 3.5-6M12 9.5c0-2-1-3.5-3-4.5",
    "seed" to "M12 21v-8M12 13c0-4 3-6.5 7-6.5 0 4-3 6.5-7 6.5zM12 15c0-3-2.3-5-5.5-5 0 3 2.3 5 5.5 5zM7 21h10",
    "sliders" to "M4 7h10M18 7h2M4 17h4M12 17h8 M14 7a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z M8 17a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z",
    "eyeoff" to "M3 3l18 18M10.6 6.1A9.8 9.8 0 0 1 12 6c5 0 8.5 4.5 9.5 6-.5.8-1.6 2.2-3.1 3.5M6.6 6.6C4.6 7.9 3.1 9.8 2.5 12c1 1.5 4.5 6 9.5 6 1.6 0 3-.4 4.3-1.1M9.9 9.9a3 3 0 0 0 4.2 4.2",
    "sun" to "M8 12a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z M12 2.5v2M12 19.5v2M2.5 12h2M19.5 12h2M5.3 5.3l1.4 1.4M17.3 17.3l1.4 1.4M5.3 18.7l1.4-1.4M17.3 6.7l1.4-1.4",
    "moon" to "M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5z",
    "trash" to "M4 7h16M9 7V4.5h6V7M6 7l1 13h10l1-13M10 11v5M14 11v5",
    "down" to "M12 4v11M7 10.5l5 5 5-5M4.5 19.5h15",
    "up" to "M12 16V5M7 9.5l5-5 5 5M4.5 19.5h15",
    "cutlery" to "M7 3v8M5 3v5a2 2 0 0 0 4 0V3M7 11v10M17 21V3c-2 1.5-3 4-3 7v3h3",
    "dumbbell" to "M6.5 6.5v11M3.5 9v6M17.5 6.5v11M20.5 9v6M6.5 12h11",
    "mountain" to "M3 20 9.5 8l4 7 2.5-4L21 20zM7.6 11.5l1.9 1.5 1.9-1.5",
    "music" to "M9 18V5l11-2v13 M4 18a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0z M15 16a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0z",
    "dice" to "M7 4h10a3 3 0 0 1 3 3v10a3 3 0 0 1 -3 3h-10a3 3 0 0 1 -3 -3v-10a3 3 0 0 1 3 -3z M7.4 8.5a1.1 1.1 0 1 0 2.2 0a1.1 1.1 0 1 0 -2.2 0z M14.4 15.5a1.1 1.1 0 1 0 2.2 0a1.1 1.1 0 1 0 -2.2 0z M10.9 12a1.1 1.1 0 1 0 2.2 0a1.1 1.1 0 1 0 -2.2 0z M14.4 8.5a1.1 1.1 0 1 0 2.2 0a1.1 1.1 0 1 0 -2.2 0z M7.4 15.5a1.1 1.1 0 1 0 2.2 0a1.1 1.1 0 1 0 -2.2 0z",
    "laptop" to "M5.5 5h13a1.5 1.5 0 0 1 1.5 1.5v8a1.5 1.5 0 0 1 -1.5 1.5h-13a1.5 1.5 0 0 1 -1.5 -1.5v-8a1.5 1.5 0 0 1 1.5 -1.5z M2 19.5h20",
    "camera" to "M4 8h3l2-2.5h6L17 8h3a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V9a1 1 0 0 1 1-1z M8.5 13.5a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0z",
    "plane" to "M21 3 3 10.5l7 2.5 2.5 7zM10 13l11-10",
    "wine" to "M8 3h8l-.5 5a3.5 3.5 0 0 1-7 0zM12 11.5V20M8.5 20.5h7",
    "shirt" to "M8 3.5 4 6 2.5 10l3 1.5V20h13v-8.5l3-1.5L20 6l-4-2.5a4 4 0 0 1-8 0z",
    "car" to "M5 16.5H3.5V12l2-5h13l2 5v4.5H19M5 12h14M9 16.5h6 M5.2 17a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0 -3.6 0z M15.2 17a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0 -3.6 0z",
    "fish" to "M3 12c3-4.5 9-6 13-3l4.5-3v12L16 15c-4 3-10 1.5-13-3z M7.3 11a0.7 0.7 0 1 0 1.4 0a0.7 0.7 0 1 0 -1.4 0z",
    "brush" to "M18.5 3.5 10 12l2 2 8.5-8.5a1.4 1.4 0 0 0-2-2zM10 12c-2 0-3.5 1.5-3.5 3.5 0 1.5-1 2.5-3 3 2 1.5 6 1.5 7.5-.5 1-1.2 1-2.8 1-4z",
    "film" to "M5 4h14a2 2 0 0 1 2 2v12a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-12a2 2 0 0 1 2 -2z M7 4v16M17 4v16M3 9h4M3 15h4M17 9h4M17 15h4",
    "paw" to "M4.7 10.5a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0 -3.6 0z M8.2 6.5a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0 -3.6 0z M12.7 6.5a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0 -3.6 0z M16.2 10.5a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0 -3.6 0z M12.2 12c-3 0-5.5 3.5-5.5 5.5 0 1.5 1.2 2.5 2.7 2.5 1 0 1.8-.5 2.8-.5s1.8.5 2.8.5c1.5 0 2.7-1 2.7-2.5 0-2-2.5-5.5-5.5-5.5z",
    "house" to "M3.5 11 12 4l8.5 7M6 9.5V20h12V9.5M10 20v-5h4v5",
    "lock" to "M7 10.5h10a2 2 0 0 1 2 2v6a2 2 0 0 1 -2 2h-10a2 2 0 0 1 -2 -2v-6a2 2 0 0 1 2 -2z M8 10.5V7.5a4 4 0 0 1 8 0v3",
    "link" to "M10 14a4.5 4.5 0 0 0 6.4 0l3-3a4.5 4.5 0 0 0-6.4-6.4l-1.2 1.2M14 10a4.5 4.5 0 0 0-6.4 0l-3 3a4.5 4.5 0 0 0 6.4 6.4l1.2-1.2",
    "ext" to "M14 4h6v6M20 4l-9 9M18 14v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h5",
    "image" to "M5 4h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2zM3.5 17l5-5 4 4 3-3 5 5M16 8.5h.01",
    "ruler" to "M15.5 3 21 8.5 8.5 21 3 15.5zM7 11.5l2 2M10 8.500l2.500 2.500M13 5.500l2 2",
    "shoe" to "M3 7v9a1.500 1.500 0 0 0 1.500 1.500h15A1.500 1.500 0 0 0 21 16c0-2-2-3-4.500-3.500L11 9c-1 1.500-5 2-8-2zM11.500 12l1.500-1.500M3 14.500h18",
    "ring" to "M12 9.500a5.500 5.500 0 1 0 0 11a5.500 5.500 0 1 0 0-11zM9 4h6l1.500 2.500L12 9.500 7.500 6.500z",
    "share" to "M12 15V3.500M7.500 8 12 3.500 16.500 8M5 12.500V20h14v-7.500",
    "refresh" to "M20 11a8 8 0 1 0-2.300 5.700M20 5v6h-6",
    "folder" to "M3 6.500A1.500 1.500 0 0 1 4.500 5H9l2 2.500h8.500A1.500 1.500 0 0 1 21 9v9a1.500 1.500 0 0 1-1.500 1.500h-15A1.500 1.500 0 0 1 3 18z",
)
private val cache = HashMap<String, Path>()
fun iconPath(name: String): Path = cache.getOrPut(name) { PathParser().parsePathString(paths[name] ?: paths.getValue("gift")).toPath() }

fun DrawScope.icon(name: String, color: Color, stroke: Float = 1.8f) {
    val k = size.minDimension / 24f
    scale(k, k, Offset.Zero) { drawPath(iconPath(name), color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
}

@Composable
fun Ic(name: String, color: Color, size: Dp = 24.dp, modifier: Modifier = Modifier, stroke: Float = 1.8f) {
    remember(name) { iconPath(name) }
    Canvas(modifier.size(size)) { icon(name, color, stroke) }
}
