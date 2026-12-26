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

enum class FrameStickerCategory(val labelEn: String, val labelPl: String) {
    ALL("All", "Wszystkie"),
    FLOWERS("Flowers", "Kwiaty"),
    CONCERT("Concert", "Koncert"),
    TRAVEL("Travel", "Podróże"),
    LIFESTYLE("Cafe & Beach", "Kawa i plaża"),
    CLIPS_TAPE("Tape & Clips", "Taśmy i spinacze"),
    SEALS("Seals", "Pieczęcie"),
    LABELS("Tags", "Etykiety"),
}

enum class FrameStickerKind(
    val label: String,
    val badgeText: String,
    val category: FrameStickerCategory,
    val defaultRotationDeg: Float = 0f,
    val defaultScale: Float = 1f,
) {
    ROSE_RED("Red Rose", "ROSE", FrameStickerCategory.FLOWERS, -8f, 1.32f),
    ROSE_BLUSH("Pink Rose", "BLSH", FrameStickerCategory.FLOWERS, 10f, 1.18f),
    CLOVER_FOUR_LEAF("Clover", "CLVR", FrameStickerCategory.FLOWERS, -10f, 1.02f),
    DAISY_TOP("Daisy", "DAIS", FrameStickerCategory.FLOWERS, 6f, 1.08f),
    PANSY_TOP("Pansy", "PNSY", FrameStickerCategory.FLOWERS, -6f, 1.12f),
    LOTUS_TOP("Lotus", "LTUS", FrameStickerCategory.FLOWERS, 0f, 1.24f),
    BOTANICAL_LEAF("Leaf", "LEAF", FrameStickerCategory.FLOWERS, -22f, 1.05f),
    DISCO_BALL("Disco Ball", "DSCO", FrameStickerCategory.CONCERT, 0f, 1.18f),
    VIP_PASS("VIP Pass", "VIP", FrameStickerCategory.CONCERT, -9f, 1.12f),
    STARBURST_FLARE("Spark Flare", "GLOW", FrameStickerCategory.CONCERT, 14f, 1.26f),
    CONFETTI_CLUSTER("Confetti", "PRTY", FrameStickerCategory.CONCERT, -6f, 1.32f),
    TICKET_CONCERT("Gig Ticket", "LIVE", FrameStickerCategory.CONCERT, 7f, 1.14f),
    CAMERA_RETRO("Film Cam", "35MM", FrameStickerCategory.TRAVEL, -7f, 1.22f),
    COMPASS_ROSE("Compass", "CMP", FrameStickerCategory.TRAVEL, 12f, 1.14f),
    PASSPORT_STAMP("Passport", "PASS", FrameStickerCategory.TRAVEL, -11f, 1.14f),
    AIRMAIL_LABEL("Air Mail", "AVIA", FrameStickerCategory.TRAVEL, 6f, 1.06f),
    BOARDING_STUB("Boarding", "GATE", FrameStickerCategory.TRAVEL, -5f, 1.16f),
    COFFEE_HEART("Latte Heart", "CAFE", FrameStickerCategory.LIFESTYLE, -8f, 1.08f),
    CHAMPAGNE_COUPE("Champagne", "BRUT", FrameStickerCategory.LIFESTYLE, 8f, 1.10f),
    TROPICAL_DRINK("Drink", "DRK", FrameStickerCategory.LIFESTYLE, -6f, 1.16f),
    SHELL_SCALLOP("Scallop", "SHL", FrameStickerCategory.LIFESTYLE, -14f, 1.02f),
    SHELL_CONCH("Spiral", "SPI", FrameStickerCategory.LIFESTYLE, -18f, 1.12f),
    SHELL_CLAM("Cowrie", "COW", FrameStickerCategory.LIFESTYLE, -16f, 0.96f),
    STARFISH("Starfish", "STA", FrameStickerCategory.LIFESTYLE, 12f, 1.04f),
    WASHI_GOLD("Gold Tape", "TAPE", FrameStickerCategory.CLIPS_TAPE, -18f, 1.05f),
    WASHI_ROSE("Rose Tape", "ROSE", FrameStickerCategory.CLIPS_TAPE, 16f, 1.05f),
    WASHI_SAGE("Sage Tape", "SAGE", FrameStickerCategory.CLIPS_TAPE, -12f, 1.05f),
    PAPERCLIP("Paperclip", "CLIP", FrameStickerCategory.CLIPS_TAPE, -12f, 0.95f),
    BINDER_CLIP("Binder", "HOLD", FrameStickerCategory.CLIPS_TAPE, -8f, 0.96f),
    PHOTO_CORNER("Corner", "CRN", FrameStickerCategory.CLIPS_TAPE, 0f, 0.95f),
    BRASS_PIN("Brass Pin", "PIN", FrameStickerCategory.CLIPS_TAPE, 0f, 0.88f),
    WAX_SEAL("Wax Seal", "SEAL", FrameStickerCategory.SEALS, -8f, 1.0f),
    GOLD_WAX_SEAL("Gold Seal", "GOLD", FrameStickerCategory.SEALS, 6f, 1.0f),
    POSTAGE_STAMP("Stamp ’26", "’26", FrameStickerCategory.SEALS, 9f, 1.0f),
    STAR_DOODLE("Gold Star", "★", FrameStickerCategory.SEALS, -10f, 0.92f),
    HEART_DOODLE("Heart", "♥", FrameStickerCategory.SEALS, 11f, 0.90f),
    LABEL_35MM("35mm Tag", "35MM", FrameStickerCategory.LABELS, -4f, 1.0f),
    LABEL_MEMORY("Memory", "NOTE", FrameStickerCategory.LABELS, 3f, 1.0f),
    BARCODE_TAG("Archive", "ARC", FrameStickerCategory.LABELS, -2f, 1.0f),
    CUSTOM_STAMP("Custom Text", "TEXT", FrameStickerCategory.LABELS, -3f, 1.0f),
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
        scale = scale.coerceIn(0.30f, 2.6f),
        rotationDeg = rotationDeg.coerceIn(-180f, 180f),
        customText = customText.take(28),
    )

    companion object {
        const val MAX_STICKERS = 16
        const val DEFAULT_CUSTOM_TEXT = "DECEMBER '26"
    }
}
