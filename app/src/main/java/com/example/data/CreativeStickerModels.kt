package com.example.data

import androidx.compose.runtime.Immutable
import java.util.UUID

/**
 * Number of seamless 4:5 Instagram carousel slides rendered across a single panoramic canvas.
 */
enum class FrameCarouselCount(
    val label: String,
    val shortLabel: String,
    val slideCount: Int,
    val cardSlotCount: Int,
) {
    SINGLE("Single", "1×", 1, 1),
    SLIDES_2("2 Slides", "2×", 2, 3),
    SLIDES_3("3 Slides", "3×", 3, 5),
}

enum class FrameStickerKind(
    val label: String,
    val badgeText: String,
    val defaultRotationDeg: Float = 0f,
    val defaultScale: Float = 1f,
) {
    WASHI_GOLD("Gold Tape", "TAPE", -18f, 1.05f),
    WASHI_ROSE("Rose Tape", "ROSE", 16f, 1.05f),
    WASHI_SAGE("Sage Tape", "SAGE", -12f, 1.05f),
    PAPERCLIP("Paperclip", "CLIP", -12f, 0.95f),
    BINDER_CLIP("Binder", "HOLD", -8f, 0.96f),
    PHOTO_CORNER("Corner", "CRN", 0f, 0.95f),
    BRASS_PIN("Brass Pin", "PIN", 0f, 0.88f),
    WAX_SEAL("Wax Seal", "SEAL", -8f, 1.0f),
    GOLD_WAX_SEAL("Gold Seal", "GOLD", 6f, 1.0f),
    BOTANICAL_LEAF("Leaf", "LEAF", -22f, 1.05f),
    POSTAGE_STAMP("Stamp ’26", "’26", 9f, 1.0f),
    STAR_DOODLE("Gold Star", "★", -10f, 0.92f),
    HEART_DOODLE("Heart", "♥", 11f, 0.90f),
    LABEL_35MM("35mm Tag", "35MM", -4f, 1.0f),
    LABEL_MEMORY("Memory", "NOTE", 3f, 1.0f),
    BARCODE_TAG("Archive", "ARC", -2f, 1.0f),
    CUSTOM_STAMP("Custom Text", "TEXT", -3f, 1.0f),
    SHELL_SCALLOP("Scallop", "SHL", -14f, 1.02f),
    SHELL_CONCH("Spiral", "SPI", -18f, 1.12f),
    SHELL_CLAM("Cowrie", "COW", -16f, 0.96f),
    STARFISH("Starfish", "STA", 12f, 1.04f),
    TROPICAL_DRINK("Drink", "DRK", -6f, 1.16f),
    CHAMPAGNE_COUPE("Champagne", "BRUT", 8f, 1.10f),
}

/**
 * A draggable, scalable, rotatable decorative sticker placed in normalized canvas coordinates [0..1].
 * On a multi-slide carousel, [centerX] spans the entire panoramic canvas so stickers placed across
 * a seam split seamlessly between neighboring slides on export.
 */
@Immutable
data class FrameSticker(
    val id: String = UUID.randomUUID().toString(),
    val kind: FrameStickerKind,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.22f,
    val scale: Float = kind.defaultScale,
    val rotationDeg: Float = kind.defaultRotationDeg,
    val customText: String = "",
) {
    fun clamped(): FrameSticker = copy(
        centerX = centerX.coerceIn(0.04f, 0.96f),
        centerY = centerY.coerceIn(0.04f, 0.96f),
        scale = scale.coerceIn(0.45f, 2.2f),
        rotationDeg = rotationDeg.coerceIn(-180f, 180f),
        customText = customText.take(28),
    )

    companion object {
        const val MAX_STICKERS = 16
        const val DEFAULT_CUSTOM_TEXT = "DECEMBER '26"
    }
}
