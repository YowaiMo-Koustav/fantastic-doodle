package dev.orbit.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Crisp geometric vector icon set crafted specifically for Orbit to keep Wasm bundles lean.
 */
object OrbitIcons {

    val Play: ImageVector by lazy {
        icon("Play") {
            path(fill = SolidColor(Color.White)) {
                moveTo(8f, 5.5f)
                lineTo(19f, 12f)
                lineTo(8f, 18.5f)
                close()
            }
        }
    }

    val Pause: ImageVector by lazy {
        icon("Pause") {
            path(fill = SolidColor(Color.White)) {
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
        }
    }

    val Reset: ImageVector by lazy {
        strokeIcon("Reset") {
            moveTo(4f, 12f)
            arcTo(8f, 8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 6.3f, 17.6f)
            moveTo(4f, 7f)
            lineTo(4f, 12f)
            lineTo(9f, 12f)
        }
    }

    val OrbitLogo: ImageVector by lazy {
        strokeIcon("OrbitLogo") {
            moveTo(15f, 12f)
            arcTo(3f, 3f, 0f, isMoreThanHalf = true, isPositiveArc = true, 9f, 12f)
            arcTo(3f, 3f, 0f, isMoreThanHalf = true, isPositiveArc = true, 15f, 12f)
            moveTo(21f, 12f)
            arcTo(9f, 5f, -25f, isMoreThanHalf = true, isPositiveArc = true, 3f, 12f)
            arcTo(9f, 5f, -25f, isMoreThanHalf = true, isPositiveArc = true, 21f, 12f)
        }
    }

    val Missions: ImageVector by lazy {
        strokeIcon("Missions") {
            moveTo(12f, 3f)
            lineTo(20f, 7.5f)
            lineTo(20f, 16.5f)
            lineTo(12f, 21f)
            lineTo(4f, 16.5f)
            lineTo(4f, 7.5f)
            close()
            moveTo(14.5f, 12f)
            arcTo(2.5f, 2.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 9.5f, 12f)
            arcTo(2.5f, 2.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 14.5f, 12f)
        }
    }

    val AiSpark: ImageVector by lazy {
        strokeIcon("AiSpark") {
            moveTo(12f, 3f)
            lineTo(14.3f, 9.7f)
            lineTo(21f, 12f)
            lineTo(14.3f, 14.3f)
            lineTo(12f, 21f)
            lineTo(9.7f, 14.3f)
            lineTo(3f, 12f)
            lineTo(9.7f, 9.7f)
            close()
        }
    }

    val Telemetry: ImageVector by lazy {
        strokeIcon("Telemetry") {
            moveTo(3f, 17f)
            lineTo(8f, 11f)
            lineTo(12.5f, 14.5f)
            lineTo(17f, 7f)
            lineTo(21f, 10.5f)
            moveTo(3f, 20f)
            lineTo(21f, 20f)
        }
    }

    val Inspector: ImageVector by lazy {
        strokeIcon("Inspector") {
            moveTo(4f, 7f)
            lineTo(20f, 7f)
            moveTo(4f, 12f)
            lineTo(20f, 12f)
            moveTo(4f, 17f)
            lineTo(20f, 17f)
            moveTo(9f, 5f)
            lineTo(9f, 9f)
            moveTo(15f, 10f)
            lineTo(15f, 14f)
            moveTo(10f, 15f)
            lineTo(10f, 19f)
        }
    }

    val Settings: ImageVector by lazy {
        strokeIcon("Settings") {
            moveTo(15f, 12f)
            arcTo(3f, 3f, 0f, isMoreThanHalf = true, isPositiveArc = true, 9f, 12f)
            arcTo(3f, 3f, 0f, isMoreThanHalf = true, isPositiveArc = true, 15f, 12f)
            moveTo(12f, 2.5f)
            lineTo(12f, 5f)
            moveTo(12f, 19f)
            lineTo(12f, 21.5f)
            moveTo(2.5f, 12f)
            lineTo(5f, 12f)
            moveTo(19f, 12f)
            lineTo(21.5f, 12f)
            moveTo(5.3f, 5.3f)
            lineTo(7.1f, 7.1f)
            moveTo(16.9f, 16.9f)
            lineTo(18.7f, 18.7f)
            moveTo(18.7f, 5.3f)
            lineTo(16.9f, 7.1f)
            moveTo(7.1f, 16.9f)
            lineTo(5.3f, 18.7f)
        }
    }

    val AudioOn: ImageVector by lazy {
        strokeIcon("AudioOn") {
            moveTo(4f, 9.5f)
            lineTo(8f, 9.5f)
            lineTo(13f, 5.5f)
            lineTo(13f, 18.5f)
            lineTo(8f, 14.5f)
            lineTo(4f, 14.5f)
            close()
            moveTo(16.5f, 9f)
            arcTo(4.5f, 4.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 16.5f, 15f)
            moveTo(19f, 6.5f)
            arcTo(8f, 8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19f, 17.5f)
        }
    }

    val AudioOff: ImageVector by lazy {
        strokeIcon("AudioOff") {
            moveTo(4f, 9.5f)
            lineTo(8f, 9.5f)
            lineTo(13f, 5.5f)
            lineTo(13f, 18.5f)
            lineTo(8f, 14.5f)
            lineTo(4f, 14.5f)
            close()
            moveTo(16.5f, 9.5f)
            lineTo(20.5f, 14.5f)
            moveTo(20.5f, 9.5f)
            lineTo(16.5f, 14.5f)
        }
    }

    val Check: ImageVector by lazy {
        strokeIcon("Check") {
            moveTo(5f, 12.5f)
            lineTo(9.5f, 17f)
            lineTo(19f, 7f)
        }
    }

    val Send: ImageVector by lazy {
        strokeIcon("Send") {
            moveTo(4f, 12f)
            lineTo(20f, 4f)
            lineTo(15f, 20f)
            lineTo(11f, 14f)
            close()
            moveTo(11f, 14f)
            lineTo(20f, 4f)
        }
    }

    val Share: ImageVector by lazy {
        strokeIcon("Share") {
            moveTo(12f, 15f)
            lineTo(12f, 4f)
            moveTo(8f, 8f)
            lineTo(12f, 4f)
            lineTo(16f, 8f)
            moveTo(5f, 14f)
            lineTo(5f, 19f)
            lineTo(19f, 19f)
            lineTo(19f, 14f)
        }
    }

    val Import: ImageVector by lazy {
        strokeIcon("Import") {
            moveTo(12f, 4f)
            lineTo(12f, 15f)
            moveTo(8f, 11f)
            lineTo(12f, 15f)
            lineTo(16f, 11f)
            moveTo(5f, 15f)
            lineTo(5f, 20f)
            lineTo(19f, 20f)
            lineTo(19f, 15f)
        }
    }

    val Delete: ImageVector by lazy {
        strokeIcon("Delete") {
            moveTo(4f, 7f)
            lineTo(20f, 7f)
            moveTo(9f, 7f)
            lineTo(9f, 4f)
            lineTo(15f, 4f)
            lineTo(15f, 7f)
            moveTo(6.5f, 7f)
            lineTo(7.5f, 20f)
            lineTo(16.5f, 20f)
            lineTo(17.5f, 7f)
        }
    }

    private fun icon(
        name: String,
        block: ImageVector.Builder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply(block).build()

    private fun strokeIcon(
        name: String,
        block: PathBuilder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathFillType = PathFillType.NonZero,
            pathBuilder = block,
        )
    }.build()
}
