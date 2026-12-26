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
 * Crisp tactile procedural stickers tailored to the new Concert, Fireworks, and Travel backdrops.
 */
internal object CreativeThemeStickers {

    fun drawVipPass(context: Context, canvas: Canvas, s: Float) {
        val w = s * 1.18f
        val h = s * 1.50f
        val rect = RectF(-w * 0.5f, -h * 0.5f, w * 0.5f, h * 0.5f)
        val r = s * 0.08f
        val card = Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) }

        drawShadow(canvas, card, s * 0.04f, s * 0.065f, s * 0.11f, 128)

        canvas.save()
        canvas.clipPath(card)

        // Deep holographic dark stage card with subtle iridescent sheen
        canvas.drawRect(
            rect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    intArrayOf(Color.rgb(20, 18, 34), Color.rgb(34, 22, 58), Color.rgb(16, 26, 44)),
                    null,
                    Shader.TileMode.CLAMP,
                )
            },
        )
        // Holographic diagonal foil stripe
        canvas.drawRect(
            RectF(rect.left, rect.top + h * 0.28f, rect.right, rect.top + h * 0.44f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left, 0f, rect.right, h * 0.35f,
                    intArrayOf(
                        Color.argb(190, 255, 118, 212),
                        Color.argb(210, 126, 232, 255),
                        Color.argb(195, 255, 222, 112),
                    ),
                    null,
                    Shader.TileMode.CLAMP,
                )
            },
        )

        // Lanyard slot punch at top
        canvas.drawRoundRect(
            RectF(-w * 0.18f, rect.top + h * 0.065f, w * 0.18f, rect.top + h * 0.115f),
            h * 0.025f, h * 0.025f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 10, 10, 14) },
        )

        val mono = CreativeFrameRenderer.getFontTypeface(context, R.font.jetbrains_mono, Typeface.MONOSPACE)
        val vipP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = Color.WHITE
            textSize = w * 0.34f
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.10f
        }
        canvas.drawText("VIP", 0f, rect.top + h * 0.64f, vipP)

        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mono
            color = Color.rgb(255, 222, 128)
            textSize = w * 0.095f
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.16f
        }
        canvas.drawText("ALL ACCESS • ’26", 0f, rect.top + h * 0.74f, subP)

        // Minimal barcode at bottom
        val barP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(220, 240, 242, 248) }
        var bx = -w * 0.34f
        var i = 0
        while (bx < w * 0.32f) {
            val bw = w * (if (i % 3 == 0) 0.028f else 0.014f)
            canvas.drawRect(bx, rect.bottom - h * 0.16f, bx + bw, rect.bottom - h * 0.06f, barP)
            bx += bw + w * (if (i % 2 == 0) 0.022f else 0.016f)
            i++
        }
        canvas.restore()

        canvas.drawPath(
            card,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(1.2f, s * 0.018f)
                color = Color.argb(145, 255, 232, 178)
            },
        )
    }

    fun drawStarburstFlare(canvas: Canvas, s: Float) {
        val r = s * 0.72f
        // Warm golden-magenta ambient halo
        canvas.drawCircle(
            0f, 0f, r * 0.85f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    0f, 0f, r * 0.85f,
                    intArrayOf(
                        Color.argb(240, 255, 248, 224),
                        Color.argb(165, 255, 198, 92),
                        Color.argb(65, 255, 108, 178),
                        Color.TRANSPARENT,
                    ),
                    floatArrayOf(0f, 0.22f, 0.56f, 1f),
                    Shader.TileMode.CLAMP,
                )
            },
        )
        // Sharp 4-point primary rays + 4 minor diagonal rays
        fun drawSpike(angleDeg: Float, len: Float, thick: Float, color: Int) {
            canvas.save()
            canvas.rotate(angleDeg)
            val p = Path().apply {
                moveTo(0f, -len)
                lineTo(thick, 0f)
                lineTo(0f, len)
                lineTo(-thick, 0f)
                close()
            }
            canvas.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
            canvas.restore()
        }
        for (a in listOf(0f, 90f)) drawSpike(a, r * 1.05f, r * 0.068f, Color.argb(240, 255, 250, 232))
        for (a in listOf(45f, 135f)) drawSpike(a, r * 0.66f, r * 0.042f, Color.argb(200, 255, 226, 152))
        canvas.drawCircle(0f, 0f, r * 0.14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
    }

    fun drawConfettiCluster(canvas: Canvas, s: Float, seed: Int) {
        val rng = Random(seed + 713)
        val palette = intArrayOf(
            Color.rgb(255, 212, 92),   // Gold foil
            Color.rgb(255, 86, 168),   // Concert magenta
            Color.rgb(86, 228, 255),   // Stage cyan
            Color.rgb(248, 246, 240),  // Silver white
            Color.rgb(198, 128, 255),  // Electric violet
        )
        for (i in 0 until 28) {
            val ang = rng.nextFloat() * 2f * PI.toFloat()
            val dist = s * (0.12f + rng.nextFloat() * 0.56f)
            val cx = cos(ang) * dist * 1.06f
            val cy = sin(ang) * dist * 0.92f
            val col = palette[i % palette.size]
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(rng.nextFloat() * 360f)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col }
            when (i % 3) {
                0 -> { // Rectangular metallic foil strip
                    val rw = s * (0.048f + rng.nextFloat() * 0.032f)
                    val rh = s * (0.022f + rng.nextFloat() * 0.015f)
                    canvas.drawRoundRect(RectF(-rw, -rh, rw, rh), rh * 0.25f, rh * 0.25f, p)
                }
                1 -> { // Tiny glowing circle dot
                    canvas.drawCircle(0f, 0f, s * (0.022f + rng.nextFloat() * 0.018f), p)
                }
                else -> { // Diamond sparkle
                    val d = s * (0.032f + rng.nextFloat() * 0.022f)
                    val dp = Path().apply {
                        moveTo(0f, -d); lineTo(d * 0.7f, 0f); lineTo(0f, d); lineTo(-d * 0.7f, 0f); close()
                    }
                    canvas.drawPath(dp, p)
                }
            }
            canvas.restore()
        }
    }

    fun drawConcertTicketSticker(context: Context, canvas: Canvas, s: Float) {
        val w = s * 1.72f
        val h = s * 0.74f
        val rect = RectF(-w * 0.5f, -h * 0.5f, w * 0.5f, h * 0.5f)
        val notch = h * 0.22f
        val ticket = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addRoundRect(rect, s * 0.045f, s * 0.045f, Path.Direction.CW)
            addCircle(rect.left, 0f, notch, Path.Direction.CW)
            addCircle(rect.right, 0f, notch, Path.Direction.CW)
        }
        drawShadow(canvas, ticket, s * 0.035f, s * 0.055f, s * 0.095f, 122)

        canvas.save()
        canvas.clipPath(ticket)
        canvas.drawRect(
            rect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    intArrayOf(Color.rgb(248, 86, 118), Color.rgb(255, 162, 62)),
                    null,
                    Shader.TileMode.CLAMP,
                )
            },
        )
        canvas.drawRect(
            RectF(rect.left + w * 0.06f, rect.top + h * 0.12f, rect.right - w * 0.06f, rect.bottom - h * 0.12f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(1f, s * 0.015f)
                color = Color.argb(185, 255, 248, 232)
            },
        )
        val mono = CreativeFrameRenderer.getFontTypeface(context, R.font.jetbrains_mono, Typeface.MONOSPACE)
        val mainP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(mono, Typeface.BOLD)
            color = Color.WHITE
            textSize = h * 0.28f
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.14f
        }
        canvas.drawText("LIVE TOUR ’26", 0f, h * 0.04f, mainP)
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mono
            color = Color.argb(235, 255, 244, 214)
            textSize = h * 0.16f
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.14f
        }
        canvas.drawText("FRONT ROW • ADMIT 1", 0f, h * 0.28f, subP)
        canvas.restore()
    }

    fun drawPassportStamp(context: Context, canvas: Canvas, s: Float) {
        val rx = s * 0.72f
        val ry = s * 0.50f
        val ink = Color.argb(215, 28, 66, 138)
        val ringP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1.6f, s * 0.032f)
            color = ink
        }
        canvas.drawOval(RectF(-rx, -ry, rx, ry), ringP)
        ringP.strokeWidth = max(1f, s * 0.015f)
        canvas.drawOval(RectF(-rx * 0.86f, -ry * 0.82f, rx * 0.86f, ry * 0.82f), ringP)

        val mono = CreativeFrameRenderer.getFontTypeface(context, R.font.jetbrains_mono, Typeface.MONOSPACE)
        val bigP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(mono, Typeface.BOLD)
            color = ink
            textSize = s * 0.22f
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.12f
        }
        canvas.drawText("ARRIVAL", 0f, -s * 0.04f, bigP)
        val smallP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mono
            color = ink
            textSize = s * 0.12f
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.14f
        }
        canvas.drawText("EU • 26 DEC ’26", 0f, s * 0.16f, smallP)
        canvas.drawText("✈  PASSPORT", 0f, s * 0.34f, smallP.apply { textSize = s * 0.095f })
    }

    fun drawAirmailLabel(context: Context, canvas: Canvas, s: Float) {
        val w = s * 1.62f
        val h = s * 0.68f
        val rect = RectF(-w * 0.5f, -h * 0.5f, w * 0.5f, h * 0.5f)
        val label = Path().apply { addRoundRect(rect, s * 0.04f, s * 0.04f, Path.Direction.CW) }
        drawShadow(canvas, label, s * 0.03f, s * 0.05f, s * 0.085f, 108)

        canvas.save()
        canvas.clipPath(label)
        canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(250, 246, 238) })

        // Classic diagonal red & navy airmail edge stripes
        val stripeH = h * 0.16f
        val stripeW = w * 0.09f
        var sx = rect.left - h
        var idx = 0
        while (sx < rect.right + h) {
            val col = if (idx % 2 == 0) Color.rgb(206, 46, 52) else Color.rgb(30, 62, 134)
            val sp = Path().apply {
                moveTo(sx, rect.top); lineTo(sx + stripeW, rect.top)
                lineTo(sx + stripeW - stripeH * 0.9f, rect.top + stripeH); lineTo(sx - stripeH * 0.9f, rect.top + stripeH); close()
            }
            val bp = Path().apply {
                moveTo(sx, rect.bottom - stripeH); lineTo(sx + stripeW, rect.bottom - stripeH)
                lineTo(sx + stripeW - stripeH * 0.9f, rect.bottom); lineTo(sx - stripeH * 0.9f, rect.bottom); close()
            }
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col }
            canvas.drawPath(sp, p)
            canvas.drawPath(bp, p)
            sx += stripeW * 1.45f
            idx++
        }
        val mono = CreativeFrameRenderer.getFontTypeface(context, R.font.jetbrains_mono, Typeface.MONOSPACE)
        canvas.drawText(
            "PAR AVION • AIR MAIL",
            0f, h * 0.08f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(mono, Typeface.BOLD)
                color = Color.rgb(26, 56, 126)
                textSize = h * 0.21f
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.08f
            },
        )
        canvas.restore()
    }

    fun drawBoardingStub(context: Context, canvas: Canvas, s: Float) {
        val w = s * 1.76f
        val h = s * 0.72f
        val rect = RectF(-w * 0.5f, -h * 0.5f, w * 0.5f, h * 0.5f)
        val stub = Path().apply { addRoundRect(rect, s * 0.05f, s * 0.05f, Path.Direction.CW) }
        drawShadow(canvas, stub, s * 0.03f, s * 0.05f, s * 0.085f, 112)

        canvas.save()
        canvas.clipPath(stub)
        canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(246, 241, 229) })
        // Top aviation navy header strip
        canvas.drawRect(
            RectF(rect.left, rect.top, rect.right, rect.top + h * 0.30f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(24, 52, 92) },
        )
        val mono = CreativeFrameRenderer.getFontTypeface(context, R.font.jetbrains_mono, Typeface.MONOSPACE)
        canvas.drawText(
            "BOARDING PASS",
            rect.left + w * 0.08f, rect.top + h * 0.21f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(mono, Typeface.BOLD)
                color = Color.rgb(252, 244, 224)
                textSize = h * 0.16f
                letterSpacing = 0.12f
            },
        )
        canvas.drawText(
            "WAW  ✈  CDG",
            -w * 0.04f, h * 0.12f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(mono, Typeface.BOLD)
                color = Color.rgb(28, 32, 42)
                textSize = h * 0.26f
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.08f
            },
        )
        canvas.drawText(
            "GATE 07  •  SEAT 12A  •  ’26",
            0f, h * 0.36f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = mono
                color = Color.rgb(104, 96, 84)
                textSize = h * 0.135f
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.12f
            },
        )
        canvas.restore()
    }

    private fun drawShadow(canvas: Canvas, path: Path, dx: Float, dy: Float, blur: Float, alpha: Int) {
        canvas.save()
        canvas.translate(dx, dy)
        canvas.drawPath(
            path,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(alpha, 12, 10, 14)
                maskFilter = BlurMaskFilter(blur.coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
            },
        )
        canvas.restore()
    }
}
