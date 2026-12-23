package com.tolist.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * tolist's own icon set: 24dp grid, 2dp round strokes, drawn from simple
 * geometry so the whole app shares one hand.
 */
object ToIcons {
    private fun stroke(name: String, width: Float = 2f, block: PathBuilder.() -> Unit): ImageVector {
        val builder = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        builder.path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) { block() }
        return builder.build()
    }

    private fun filled(name: String, block: PathBuilder.() -> Unit): ImageVector {
        val builder = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        builder.path(fill = SolidColor(Color.Black)) { block() }
        return builder.build()
    }

    private fun PathBuilder.circle(cx: Float, cy: Float, radius: Float) {
        moveTo(cx - radius, cy)
        arcTo(radius, radius, 0f, true, true, cx + radius, cy)
        arcTo(radius, radius, 0f, true, true, cx - radius, cy)
        close()
    }

    private fun PathBuilder.line(x1: Float, y1: Float, x2: Float, y2: Float) {
        moveTo(x1, y1)
        lineTo(x2, y2)
    }

    val Check: ImageVector = stroke("check", 2.2f) {
        moveTo(4.5f, 12.5f)
        lineTo(9.5f, 17.5f)
        lineTo(19.5f, 6.5f)
    }

    val Close: ImageVector = stroke("close") {
        line(6f, 6f, 18f, 18f)
        line(18f, 6f, 6f, 18f)
    }

    val Back: ImageVector = stroke("back") {
        moveTo(15f, 5f)
        lineTo(8f, 12f)
        lineTo(15f, 19f)
    }

    val ChevronRight: ImageVector = stroke("chevron_right") {
        moveTo(9f, 5f)
        lineTo(16f, 12f)
        lineTo(9f, 19f)
    }

    val Calendar: ImageVector = stroke("calendar", 1.8f) {
        moveTo(4f, 6f)
        lineTo(20f, 6f)
        lineTo(20f, 20f)
        lineTo(4f, 20f)
        close()
        line(4f, 10f, 20f, 10f)
        line(8f, 3.5f, 8f, 7.5f)
        line(16f, 3.5f, 16f, 7.5f)
    }

    val Target: ImageVector = stroke("target", 1.8f) {
        circle(12f, 12f, 8f)
        circle(12f, 12f, 3.5f)
    }

    val Stats: ImageVector = stroke("stats", 1.8f) {
        line(4f, 20f, 20f, 20f)
        line(7.5f, 20f, 7.5f, 12.5f)
        line(12f, 20f, 12f, 6f)
        line(16.5f, 20f, 16.5f, 10f)
    }

    val Clock: ImageVector = stroke("clock", 1.8f) {
        circle(12f, 12f, 8f)
        moveTo(12f, 7f)
        lineTo(12f, 12.2f)
        lineTo(15.6f, 14.4f)
    }

    val More: ImageVector = filled("more") {
        circle(5f, 12f, 1.7f)
        circle(12f, 12f, 1.7f)
        circle(19f, 12f, 1.7f)
    }

    val Plus: ImageVector = stroke("plus", 2.2f) {
        line(12f, 5f, 12f, 19f)
        line(5f, 12f, 19f, 12f)
    }

    val Search: ImageVector = stroke("search", 1.9f) {
        circle(10.5f, 10.5f, 6.5f)
        line(15.4f, 15.4f, 20f, 20f)
    }

    val Star: ImageVector = stroke("star", 1.7f) {
        moveTo(12f, 3.6f)
        lineTo(14.6f, 9f)
        lineTo(20.4f, 9.8f)
        lineTo(16.2f, 13.9f)
        lineTo(17.2f, 19.7f)
        lineTo(12f, 16.9f)
        lineTo(6.8f, 19.7f)
        lineTo(7.8f, 13.9f)
        lineTo(3.6f, 9.8f)
        lineTo(9.4f, 9f)
        close()
    }

    val StarFilled: ImageVector = filled("star_filled") {
        moveTo(12f, 3.6f)
        lineTo(14.6f, 9f)
        lineTo(20.4f, 9.8f)
        lineTo(16.2f, 13.9f)
        lineTo(17.2f, 19.7f)
        lineTo(12f, 16.9f)
        lineTo(6.8f, 19.7f)
        lineTo(7.8f, 13.9f)
        lineTo(3.6f, 9.8f)
        lineTo(9.4f, 9f)
        close()
    }

    val Share: ImageVector = stroke("share", 1.9f) {
        line(12f, 15f, 12f, 3.5f)
        moveTo(7.5f, 8f)
        lineTo(12f, 3.5f)
        lineTo(16.5f, 8f)
        moveTo(5f, 13.5f)
        lineTo(5f, 20.5f)
        lineTo(19f, 20.5f)
        lineTo(19f, 13.5f)
    }

    val Copy: ImageVector = stroke("copy", 1.8f) {
        moveTo(9f, 9f)
        lineTo(20f, 9f)
        lineTo(20f, 20f)
        lineTo(9f, 20f)
        close()
        moveTo(15f, 5.5f)
        lineTo(4f, 5.5f)
        lineTo(4f, 16.5f)
    }

    val Edit: ImageVector = stroke("edit", 1.9f) {
        moveTo(4f, 20f)
        lineTo(4.6f, 15.8f)
        lineTo(15.8f, 4.6f)
        lineTo(19.4f, 8.2f)
        lineTo(8.2f, 19.4f)
        close()
        line(13.5f, 6.9f, 17.1f, 10.5f)
    }

    val Delete: ImageVector = stroke("delete", 1.8f) {
        line(4.5f, 7f, 19.5f, 7f)
        moveTo(9f, 7f)
        lineTo(9f, 3.8f)
        lineTo(15f, 3.8f)
        lineTo(15f, 7f)
        moveTo(6.5f, 7f)
        lineTo(7.6f, 20.2f)
        lineTo(16.4f, 20.2f)
        lineTo(17.5f, 7f)
        line(10f, 11f, 10f, 16.5f)
        line(14f, 11f, 14f, 16.5f)
    }

    val Play: ImageVector = filled("play") {
        moveTo(8f, 5f)
        lineTo(19f, 12f)
        lineTo(8f, 19f)
        close()
    }

    val Pause: ImageVector = filled("pause") {
        moveTo(7f, 5f)
        lineTo(10.5f, 5f)
        lineTo(10.5f, 19f)
        lineTo(7f, 19f)
        close()
        moveTo(13.5f, 5f)
        lineTo(17f, 5f)
        lineTo(17f, 19f)
        lineTo(13.5f, 19f)
        close()
    }

    val Image: ImageVector = stroke("image", 1.8f) {
        moveTo(4f, 5f)
        lineTo(20f, 5f)
        lineTo(20f, 19f)
        lineTo(4f, 19f)
        close()
        circle(8.3f, 9.3f, 1.6f)
        moveTo(4.5f, 16.5f)
        lineTo(9.8f, 11.5f)
        lineTo(13f, 14.5f)
        lineTo(15.8f, 11.8f)
        lineTo(19.5f, 15.4f)
    }

    val Note: ImageVector = stroke("note", 1.8f) {
        moveTo(5.5f, 4f)
        lineTo(15f, 4f)
        lineTo(18.5f, 7.5f)
        lineTo(18.5f, 20f)
        lineTo(5.5f, 20f)
        close()
        line(8.5f, 10f, 15.5f, 10f)
        line(8.5f, 13.5f, 15.5f, 13.5f)
        line(8.5f, 17f, 12.5f, 17f)
    }

    val Template: ImageVector = stroke("template", 1.8f) {
        moveTo(4f, 4f)
        lineTo(10.5f, 4f)
        lineTo(10.5f, 10.5f)
        lineTo(4f, 10.5f)
        close()
        moveTo(13.5f, 4f)
        lineTo(20f, 4f)
        lineTo(20f, 10.5f)
        lineTo(13.5f, 10.5f)
        close()
        moveTo(4f, 13.5f)
        lineTo(10.5f, 13.5f)
        lineTo(10.5f, 20f)
        lineTo(4f, 20f)
        close()
        moveTo(13.5f, 13.5f)
        lineTo(20f, 13.5f)
        lineTo(20f, 20f)
        lineTo(13.5f, 20f)
        close()
    }

    val Sparkles: ImageVector = filled("sparkles") {
        moveTo(11f, 3f)
        lineTo(12.8f, 8.2f)
        lineTo(18f, 10f)
        lineTo(12.8f, 11.8f)
        lineTo(11f, 17f)
        lineTo(9.2f, 11.8f)
        lineTo(4f, 10f)
        lineTo(9.2f, 8.2f)
        close()
        moveTo(18f, 14f)
        lineTo(19f, 16.9f)
        lineTo(21.5f, 17.8f)
        lineTo(19f, 18.7f)
        lineTo(18f, 21.5f)
        lineTo(17f, 18.7f)
        lineTo(14.5f, 17.8f)
        lineTo(17f, 16.9f)
        close()
    }

    val Lock: ImageVector = stroke("lock", 1.9f) {
        moveTo(6f, 11f)
        lineTo(18f, 11f)
        lineTo(18f, 20f)
        lineTo(6f, 20f)
        close()
        moveTo(8.5f, 11f)
        lineTo(8.5f, 7.8f)
        arcTo(3.5f, 3.5f, 0f, false, true, 15.5f, 7.8f)
        lineTo(15.5f, 11f)
    }

    val Settings: ImageVector = stroke("settings", 1.7f) {
        circle(12f, 12f, 3.3f)
        circle(12f, 12f, 7.6f)
        line(12f, 1.6f, 12f, 4.4f)
        line(12f, 19.6f, 12f, 22.4f)
        line(1.6f, 12f, 4.4f, 12f)
        line(19.6f, 12f, 22.4f, 12f)
        line(4.6f, 4.6f, 6.6f, 6.6f)
        line(17.4f, 17.4f, 19.4f, 19.4f)
        line(19.4f, 4.6f, 17.4f, 6.6f)
        line(6.6f, 17.4f, 4.6f, 19.4f)
    }

    val Scan: ImageVector = stroke("scan", 1.9f) {
        moveTo(4f, 8.5f)
        lineTo(4f, 4f)
        lineTo(8.5f, 4f)
        moveTo(15.5f, 4f)
        lineTo(20f, 4f)
        lineTo(20f, 8.5f)
        moveTo(20f, 15.5f)
        lineTo(20f, 20f)
        lineTo(15.5f, 20f)
        moveTo(8.5f, 20f)
        lineTo(4f, 20f)
        lineTo(4f, 15.5f)
        line(8f, 12f, 16f, 12f)
    }

    val Sun: ImageVector = stroke("sun", 1.8f) {
        circle(12f, 12f, 4.2f)
        line(12f, 2f, 12f, 5f)
        line(12f, 19f, 12f, 22f)
        line(2f, 12f, 5f, 12f)
        line(19f, 12f, 22f, 12f)
        line(4.9f, 4.9f, 7f, 7f)
        line(17f, 17f, 19.1f, 19.1f)
        line(19.1f, 4.9f, 17f, 7f)
        line(7f, 17f, 4.9f, 19.1f)
    }

    val Menu: ImageVector = stroke("menu", 2f) {
        line(4f, 7f, 20f, 7f)
        line(4f, 12f, 20f, 12f)
        line(4f, 17f, 20f, 17f)
    }

    val ChevronLeft: ImageVector = stroke("chevron_left") {
        moveTo(15f, 5f)
        lineTo(8f, 12f)
        lineTo(15f, 19f)
    }

    val ChevronDown: ImageVector = stroke("chevron_down") {
        moveTo(6f, 9f)
        lineTo(12f, 15f)
        lineTo(18f, 9f)
    }

    val ChevronUp: ImageVector = stroke("chevron_up") {
        moveTo(6f, 15f)
        lineTo(12f, 9f)
        lineTo(18f, 15f)
    }
}
