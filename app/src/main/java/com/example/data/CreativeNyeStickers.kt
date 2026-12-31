package com.example.data

import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * Luxury Art Deco New Year's Eve (Sylwester) procedural stickers — vector-crisp at 4K export
 * with transparent backgrounds, brushed champagne-gold gradients, glows, and soft drop shadows.
 */
internal object CreativeNyeStickers {

    private fun drawShadow(canvas: Canvas, path: Path, dx: Float, dy: Float, blur: Float, alpha: Int) {
        canvas.save()
        canvas.translate(dx, dy)
        canvas.drawPath(
            path,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(alpha, 8, 6, 12)
                maskFilter = BlurMaskFilter(blur.coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
            },
        )
        canvas.restore()
    }

    private fun goldLinearGradient(x0: Float, y0: Float, x1: Float, y1: Float): LinearGradient =
        LinearGradient(
            x0, y0, x1, y1,
            intArrayOf(
                Color.rgb(255, 240, 196),
                Color.rgb(228, 184, 92),
                Color.rgb(176, 128, 42),
                Color.rgb(248, 218, 142),
            ),
            floatArrayOf(0f, 0.35f, 0.68f, 1f),
            Shader.TileMode.CLAMP,
        )

    private fun drawStar4(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val t = r * 0.22f
        val p = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + t, cy - t)
            lineTo(cx + r, cy)
            lineTo(cx + t, cy + t)
            lineTo(cx, cy + r)
            lineTo(cx - t, cy + t)
            lineTo(cx - r, cy)
            lineTo(cx - t, cy - t)
            close()
        }
        canvas.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }

    /** 2027 brushed champagne-gold Art Deco medallion badge. */
    fun drawNye2027Badge(context: Context, canvas: Canvas, s: Float) {
        val w = s * 1.66f
        val h = s * 0.92f
        val rect = RectF(-w * 0.5f, -h * 0.5f, w * 0.5f, h * 0.5f)
        val r = s * 0.14f
        val card = Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) }

        drawShadow(canvas, card, s * 0.03f, s * 0.055f, s * 0.11f, 148)

        canvas.save()
        canvas.clipPath(card)
        // Rich obsidian-navy velvet base
        canvas.drawRect(
            rect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    intArrayOf(Color.rgb(16, 18, 28), Color.rgb(10, 10, 16), Color.rgb(24, 20, 30)),
                    null,
                    Shader.TileMode.CLAMP,
                )
            },
        )
        // Subtle warm golden top glow
        canvas.drawCircle(
            0f, -h * 0.36f, w * 0.62f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    0f, -h * 0.36f, w * 0.62f,
                    intArrayOf(Color.argb(66, 255, 222, 136), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP,
                )
            },
        )
        canvas.restore()

        // Outer brushed-gold foil rim + inner hairline frame
        canvas.drawRoundRect(
            rect, r, r,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(2f, s * 0.042f)
                shader = goldLinearGradient(rect.left, rect.top, rect.right, rect.bottom)
            },
        )
        val inset = s * 0.075f
        canvas.drawRoundRect(
            RectF(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset),
            r * 0.65f, r * 0.65f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(1f, s * 0.015f)
                color = Color.argb(160, 245, 214, 138)
            },
        )

        val serif = CreativeFrameRenderer.getFontTypeface(context, R.font.playfair_display, Typeface.SERIF)
        val mono = CreativeFrameRenderer.getFontTypeface(context, R.font.jetbrains_mono, Typeface.MONOSPACE)

        // Small crown starburst above text
        drawStar4(canvas, 0f, -h * 0.29f, s * 0.105f, Color.rgb(255, 234, 172))
        drawStar4(canvas, -w * 0.28f, -h * 0.23f, s * 0.055f, Color.argb(215, 248, 216, 132))
        drawStar4(canvas, w * 0.28f, -h * 0.23f, s * 0.055f, Color.argb(215, 248, 216, 132))

        val yearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(serif, Typeface.BOLD)
            textSize = h * 0.50f
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
            shader = goldLinearGradient(-w * 0.35f, -h * 0.18f, w * 0.35f, h * 0.22f)
        }
        canvas.drawText("2027", 0f, h * 0.16f, yearPaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mono
            color = Color.argb(225, 246, 224, 168)
            textSize = h * 0.125f
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.24f
        }
        canvas.drawText("NEW YEAR’S EVE", 0f, h * 0.34f, subPaint)
    }

    /** Notched luxury black-and-gold foil greeting ticket: "HELLO 2027". */
    fun drawNyeCountdownRibbon(context: Context, canvas: Canvas, s: Float) {
        val w = s * 1.84f
        val h = s * 0.78f
        val rect = RectF(-w * 0.5f, -h * 0.5f, w * 0.5f, h * 0.5f)
        val notch = h * 0.21f
        val ticket = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addRoundRect(rect, s * 0.055f, s * 0.055f, Path.Direction.CW)
            addCircle(rect.left, 0f, notch, Path.Direction.CW)
            addCircle(rect.right, 0f, notch, Path.Direction.CW)
        }
        drawShadow(canvas, ticket, s * 0.03f, s * 0.055f, s * 0.10f, 140)

        canvas.save()
        canvas.clipPath(ticket)
        canvas.drawRect(
            rect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    intArrayOf(Color.rgb(24, 20, 18), Color.rgb(12, 12, 18), Color.rgb(34, 26, 18)),
                    null,
                    Shader.TileMode.CLAMP,
                )
            },
        )
        // Gold diagonal shimmer band
        canvas.drawRect(
            RectF(rect.left + w * 0.07f, rect.top + h * 0.11f, rect.right - w * 0.07f, rect.bottom - h * 0.11f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(1.2f, s * 0.022f)
                shader = goldLinearGradient(rect.left, rect.top, rect.right, rect.bottom)
            },
        )
        val serif = CreativeFrameRenderer.getFontTypeface(context, R.font.playfair_display, Typeface.SERIF)
        val mono = CreativeFrameRenderer.getFontTypeface(context, R.font.jetbrains_mono, Typeface.MONOSPACE)

        drawStar4(canvas, -w * 0.34f, -h * 0.03f, s * 0.075f, Color.rgb(255, 224, 142))
        drawStar4(canvas, w * 0.34f, -h * 0.03f, s * 0.075f, Color.rgb(255, 224, 142))

        canvas.drawText(
            "HELLO 2027",
            0f, h * 0.06f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(serif, Typeface.BOLD)
                textSize = h * 0.34f
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.09f
                shader = goldLinearGradient(-w * 0.3f, -h * 0.2f, w * 0.3f, h * 0.1f)
            },
        )
        canvas.drawText(
            "31 • 12 • 2026",
            0f, h * 0.29f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = mono
                color = Color.argb(228, 248, 232, 186)
                textSize = h * 0.15f
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.20f
            },
        )
        canvas.restore()

        canvas.drawPath(
            ticket,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(1.4f, s * 0.020f)
                color = Color.argb(185, 238, 200, 114)
            },
        )
    }

    /** Art Deco midnight clock dial pointing at 00:00. */
    fun drawNyeMidnightClock(context: Context, canvas: Canvas, s: Float) {
        val r = s * 0.60f
        val circle = Path().apply { addCircle(0f, 0f, r, Path.Direction.CW) }
        drawShadow(canvas, circle, s * 0.03f, s * 0.05f, s * 0.10f, 140)

        // Outer metallic gold bezel
        canvas.drawCircle(
            0f, 0f, r,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = goldLinearGradient(-r, -r, r, r)
            },
        )
        // Dark obsidian watch face
        canvas.drawCircle(
            0f, 0f, r * 0.88f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    0f, -r * 0.18f, r * 0.96f,
                    intArrayOf(Color.rgb(34, 32, 46), Color.rgb(12, 12, 18)),
                    null,
                    Shader.TileMode.CLAMP,
                )
            },
        )
        // Delicate inner ring
        canvas.drawCircle(
            0f, 0f, r * 0.77f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(1f, s * 0.012f)
                color = Color.argb(130, 244, 210, 132)
            },
        )

        // 12 Art Deco baton markers
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            color = Color.rgb(245, 214, 136)
        }
        for (i in 0 until 12) {
            val angle = i * (PI / 6.0) - PI / 2.0
            val major = i % 3 == 0
            val inner = r * (if (major) 0.62f else 0.69f)
            val outer = r * 0.81f
            tickPaint.strokeWidth = max(1.2f, s * (if (major) 0.032f else 0.018f))
            canvas.drawLine(
                (cos(angle) * inner).toFloat(),
                (sin(angle) * inner).toFloat(),
                (cos(angle) * outer).toFloat(),
                (sin(angle) * outer).toFloat(),
                tickPaint,
            )
        }

        // "00:00" subtle inscription
        val mono = CreativeFrameRenderer.getFontTypeface(context, R.font.jetbrains_mono, Typeface.MONOSPACE)
        canvas.drawText(
            "00:00",
            0f, r * 0.42f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(mono, Typeface.BOLD)
                color = Color.argb(230, 250, 224, 152)
                textSize = r * 0.20f
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.08f
            },
        )

        // Hands striking midnight (minute straight up, hour just barely kissing 12)
        val handPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            shader = goldLinearGradient(0f, -r * 0.65f, 0f, 0f)
        }
        handPaint.strokeWidth = max(1.8f, s * 0.038f)
        canvas.drawLine(0f, 0f, -r * 0.04f, -r * 0.39f, handPaint)
        handPaint.strokeWidth = max(1.4f, s * 0.028f)
        canvas.drawLine(0f, 0f, 0f, -r * 0.56f, handPaint)

        // Center jewel cap & 12-o'clock sparkle
        canvas.drawCircle(0f, 0f, r * 0.075f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 232, 168) })
        drawStar4(canvas, 0f, -r * 0.90f, r * 0.22f, Color.rgb(255, 248, 214))
    }

    /** Two clinking crystal champagne flutes with rising golden bubbles and starburst. */
    fun drawNyeToastFlutes(canvas: Canvas, s: Float) {
        fun drawFlute(tiltDeg: Float) {
            canvas.save()
            canvas.rotate(tiltDeg)
            val bowl = Path().apply {
                moveTo(-s * 0.14f, -s * 0.56f)
                lineTo(s * 0.14f, -s * 0.56f)
                quadTo(s * 0.17f, -s * 0.12f, s * 0.055f, -s * 0.01f)
                quadTo(0f, s * 0.03f, -s * 0.055f, -s * 0.01f)
                quadTo(-s * 0.17f, -s * 0.12f, -s * 0.14f, -s * 0.56f)
                close()
            }
            // Soft outer glow/shadow
            drawShadow(canvas, bowl, s * 0.02f, s * 0.04f, s * 0.07f, 96)

            // Golden champagne liquid inside bowl
            canvas.save()
            canvas.clipPath(bowl)
            canvas.drawRect(
                RectF(-s * 0.22f, -s * 0.36f, s * 0.22f, s * 0.05f),
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        -s * 0.14f, -s * 0.36f, s * 0.14f, 0f,
                        intArrayOf(
                            Color.argb(235, 255, 240, 178),
                            Color.argb(228, 240, 198, 92),
                            Color.argb(220, 206, 152, 48),
                        ),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                },
            )
            // Delicate effervescent bubbles
            val bubbleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(220, 255, 252, 232) }
            canvas.drawCircle(-s * 0.035f, -s * 0.10f, s * 0.016f, bubbleP)
            canvas.drawCircle(s * 0.04f, -s * 0.18f, s * 0.018f, bubbleP)
            canvas.drawCircle(-s * 0.01f, -s * 0.26f, s * 0.014f, bubbleP)
            canvas.drawCircle(s * 0.025f, -s * 0.33f, s * 0.015f, bubbleP)
            // Glossy glass reflection strip
            canvas.drawRect(
                RectF(-s * 0.095f, -s * 0.54f, -s * 0.055f, -s * 0.08f),
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(120, 255, 255, 255) },
            )
            canvas.restore()

            // Crystal glass outline
            val glassOutline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(1.6f, s * 0.024f)
                color = Color.argb(235, 252, 248, 236)
            }
            canvas.drawPath(bowl, glassOutline)

            // Stem + base
            val stemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeCap = Paint.Cap.ROUND
                strokeWidth = max(2f, s * 0.034f)
                color = Color.argb(230, 245, 236, 210)
            }
            canvas.drawLine(0f, s * 0.01f, 0f, s * 0.44f, stemPaint)
            canvas.drawOval(
                RectF(-s * 0.19f, s * 0.40f, s * 0.19f, s * 0.49f),
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        -s * 0.19f, s * 0.40f, s * 0.19f, s * 0.49f,
                        intArrayOf(Color.argb(185, 255, 250, 235), Color.argb(220, 224, 198, 134)),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                },
            )
            canvas.drawOval(
                RectF(-s * 0.19f, s * 0.40f, s * 0.19f, s * 0.49f),
                glassOutline.apply { strokeWidth = max(1.2f, s * 0.018f) },
            )
            canvas.restore()
        }

        // Shift both flutes inward so rims kiss near (0, -0.50*s)
        canvas.save()
        canvas.translate(-s * 0.18f, s * 0.06f)
        drawFlute(18f)
        canvas.restore()

        canvas.save()
        canvas.translate(s * 0.18f, s * 0.06f)
        drawFlute(-18f)
        canvas.restore()

        // Golden clink starburst + celebratory rising bubbles
        drawStar4(canvas, 0f, -s * 0.50f, s * 0.24f, Color.rgb(255, 246, 200))
        drawStar4(canvas, -s * 0.16f, -s * 0.66f, s * 0.10f, Color.rgb(255, 218, 122))
        drawStar4(canvas, s * 0.18f, -s * 0.62f, s * 0.085f, Color.rgb(255, 226, 152))
    }

    /** Radiant handheld golden sparkler wand with realistic fiery burst rays. */
    fun drawNyeSparkler(canvas: Canvas, s: Float, seed: Int) {
        val rng = Random(seed + 2027)
        // Diagonal metal stick from bottom-left toward radiant center-top
        val headX = s * 0.14f
        val headY = -s * 0.16f
        canvas.drawLine(
            -s * 0.62f, s * 0.62f,
            headX, headY,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeCap = Paint.Cap.ROUND
                strokeWidth = max(2f, s * 0.036f)
                color = Color.rgb(196, 190, 178)
            },
        )
        // Glowing ember coating
        canvas.drawLine(
            -s * 0.14f, s * 0.12f,
            headX, headY,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeCap = Paint.Cap.ROUND
                strokeWidth = max(3f, s * 0.062f)
                color = Color.rgb(255, 202, 108)
            },
        )

        // Warm amber bloom around sparkler head
        canvas.drawCircle(
            headX, headY, s * 0.66f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    headX, headY, s * 0.66f,
                    intArrayOf(
                        Color.argb(245, 255, 252, 232),
                        Color.argb(175, 255, 198, 84),
                        Color.argb(72, 255, 128, 42),
                        Color.TRANSPARENT,
                    ),
                    floatArrayOf(0f, 0.18f, 0.48f, 1f),
                    Shader.TileMode.CLAMP,
                )
            },
        )

        // 22 delicate radiating spark streaks + tiny glittering star tips
        val rayP = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
        for (i in 0 until 22) {
            val ang = (i * (2.0 * PI / 22.0)) + (rng.nextFloat() - 0.5f) * 0.18
            val innerR = s * (0.06f + rng.nextFloat() * 0.08f)
            val outerR = s * (0.34f + rng.nextFloat() * 0.34f)
            val sx = headX + (cos(ang) * innerR).toFloat()
            val sy = headY + (sin(ang) * innerR).toFloat()
            val ex = headX + (cos(ang) * outerR).toFloat()
            val ey = headY + (sin(ang) * outerR).toFloat()
            rayP.strokeWidth = max(1f, s * (if (i % 3 == 0) 0.024f else 0.014f))
            rayP.color = if (i % 2 == 0) Color.rgb(255, 246, 206) else Color.rgb(255, 196, 88)
            canvas.drawLine(sx, sy, ex, ey, rayP)
            if (i % 2 == 0) {
                drawStar4(canvas, ex, ey, s * (0.036f + rng.nextFloat() * 0.028f), Color.rgb(255, 248, 220))
            }
        }
        canvas.drawCircle(headX, headY, s * 0.10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
    }

    /** Trio of glossy metallic gold, champagne & obsidian helium party balloons. */
    fun drawNyeGoldBalloons(canvas: Canvas, s: Float) {
        data class BalloonSpec(
            val cx: Float,
            val cy: Float,
            val rx: Float,
            val ry: Float,
            val colors: IntArray,
            val knotColor: Int,
        )

        val balloons = listOf(
            BalloonSpec(
                cx = -s * 0.30f, cy = -s * 0.14f, rx = s * 0.27f, ry = s * 0.34f,
                colors = intArrayOf(Color.rgb(92, 90, 108), Color.rgb(26, 26, 36), Color.rgb(10, 10, 14)),
                knotColor = Color.rgb(28, 28, 36),
            ),
            BalloonSpec(
                cx = s * 0.30f, cy = -s * 0.10f, rx = s * 0.26f, ry = s * 0.32f,
                colors = intArrayOf(Color.rgb(255, 242, 212), Color.rgb(232, 198, 138), Color.rgb(168, 128, 66)),
                knotColor = Color.rgb(198, 158, 86),
            ),
            BalloonSpec(
                cx = 0f, cy = -s * 0.28f, rx = s * 0.31f, ry = s * 0.38f,
                colors = intArrayOf(Color.rgb(255, 246, 204), Color.rgb(234, 186, 78), Color.rgb(154, 106, 28)),
                knotColor = Color.rgb(184, 132, 36),
            ),
        )

        // Curled golden strings meeting below
        val stringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1.2f, s * 0.018f)
            color = Color.argb(215, 238, 204, 128)
        }
        balloons.forEach { b ->
            val sp = Path().apply {
                moveTo(b.cx, b.cy + b.ry * 0.98f)
                cubicTo(b.cx + b.cx * 0.2f, b.cy + b.ry + s * 0.16f, -b.cx * 0.25f, s * 0.42f, 0f, s * 0.66f)
            }
            canvas.drawPath(sp, stringPaint)
        }

        balloons.forEach { b ->
            val oval = RectF(b.cx - b.rx, b.cy - b.ry, b.cx + b.rx, b.cy + b.ry)
            val bp = Path().apply { addOval(oval, Path.Direction.CW) }
            drawShadow(canvas, bp, s * 0.025f, s * 0.045f, s * 0.08f, 118)
            canvas.drawOval(
                oval,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        b.cx - b.rx * 0.34f, b.cy - b.ry * 0.32f, b.ry * 1.4f,
                        b.colors,
                        floatArrayOf(0f, 0.50f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                },
            )
            // Crisp specular window highlight
            canvas.save()
            canvas.rotate(-22f, b.cx - b.rx * 0.32f, b.cy - b.ry * 0.26f)
            canvas.drawOval(
                RectF(
                    b.cx - b.rx * 0.46f, b.cy - b.ry * 0.50f,
                    b.cx - b.rx * 0.18f, b.cy - b.ry * 0.04f,
                ),
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(145, 255, 255, 248) },
            )
            canvas.restore()
            // Knot triangle
            val knot = Path().apply {
                moveTo(b.cx, b.cy + b.ry * 0.94f)
                lineTo(b.cx - s * 0.045f, b.cy + b.ry * 1.07f)
                lineTo(b.cx + s * 0.045f, b.cy + b.ry * 1.07f)
                close()
            }
            canvas.drawPath(knot, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = b.knotColor })
        }
        // Subtle celebratory stars
        drawStar4(canvas, -s * 0.42f, -s * 0.52f, s * 0.08f, Color.rgb(255, 236, 174))
        drawStar4(canvas, s * 0.44f, -s * 0.46f, s * 0.07f, Color.rgb(255, 224, 138))
    }
}
