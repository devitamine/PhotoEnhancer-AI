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
    val labelPl: String = label,
) {
    SINGLE("Single", "1×", 1, 1, "Pojedyncza"),
    SLIDES_2("2 Slides", "2×", 2, 3, "2 slajdy"),
    SLIDES_3("3 Slides", "3×", 3, 5, "3 slajdy"),
}

enum class FrameStickerCategory(val labelEn: String, val labelPl: String) {
    ALL("All", "Wszystkie"),
    NEW_YEAR("New Year", "Sylwester"),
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
    val labelPl: String = label,
) {
    NYE_2027_BADGE("2027 Gold", "2027", FrameStickerCategory.NEW_YEAR, -5f, 1.24f, labelPl = "Złoto 2027"),
    NYE_COUNTDOWN_RIBBON("Hello 2027", "NYE", FrameStickerCategory.NEW_YEAR, 4f, 1.22f, labelPl = "Witaj 2027"),
    NYE_MIDNIGHT_CLOCK("Midnight", "00:00", FrameStickerCategory.NEW_YEAR, -7f, 1.18f, labelPl = "Północ"),
    NYE_TOAST_FLUTES("Cheers!", "BRUT", FrameStickerCategory.NEW_YEAR, 0f, 1.24f, labelPl = "Toast!"),
    NYE_SPARKLER("Sparkler", "GLOW", FrameStickerCategory.NEW_YEAR, -18f, 1.32f, labelPl = "Zimny ogień"),
    NYE_GOLD_BALLOONS("Balloons", "PRTY", FrameStickerCategory.NEW_YEAR, 6f, 1.24f, labelPl = "Balony"),
    ROSE_RED("Red Rose", "ROSE", FrameStickerCategory.FLOWERS, -8f, 1.32f, labelPl = "Czerwona róża"),
    ROSE_BLUSH("Pink Rose", "BLSH", FrameStickerCategory.FLOWERS, 10f, 1.18f, labelPl = "Różowa róża"),
    CLOVER_FOUR_LEAF("Clover", "CLVR", FrameStickerCategory.FLOWERS, -10f, 1.02f, labelPl = "Koniczyna"),
    DAISY_TOP("Daisy", "DAIS", FrameStickerCategory.FLOWERS, 6f, 1.08f, labelPl = "Stokrotka"),
    PANSY_TOP("Pansy", "PNSY", FrameStickerCategory.FLOWERS, -6f, 1.12f, labelPl = "Bratek"),
    LOTUS_TOP("Lotus", "LTUS", FrameStickerCategory.FLOWERS, 0f, 1.24f, labelPl = "Lotos"),
    BOTANICAL_LEAF("Leaf", "LEAF", FrameStickerCategory.FLOWERS, -22f, 1.05f, labelPl = "Liść"),
    DISCO_BALL("Disco Ball", "DSCO", FrameStickerCategory.CONCERT, 0f, 1.18f, labelPl = "Kula disco"),
    VIP_PASS("VIP Pass", "VIP", FrameStickerCategory.CONCERT, -9f, 1.12f, labelPl = "Karnet VIP"),
    STARBURST_FLARE("Spark Flare", "GLOW", FrameStickerCategory.CONCERT, 14f, 1.26f, labelPl = "Rozbłysk"),
    CONFETTI_CLUSTER("Confetti", "PRTY", FrameStickerCategory.CONCERT, -6f, 1.32f, labelPl = "Konfetti"),
    TICKET_CONCERT("Gig Ticket", "LIVE", FrameStickerCategory.CONCERT, 7f, 1.14f, labelPl = "Bilet"),
    CAMERA_RETRO("Film Cam", "35MM", FrameStickerCategory.TRAVEL, -7f, 1.22f, labelPl = "Aparat 35mm"),
    COMPASS_ROSE("Compass", "CMP", FrameStickerCategory.TRAVEL, 12f, 1.14f, labelPl = "Kompas"),
    PASSPORT_STAMP("Passport", "PASS", FrameStickerCategory.TRAVEL, -11f, 1.14f, labelPl = "Paszport"),
    AIRMAIL_LABEL("Air Mail", "AVIA", FrameStickerCategory.TRAVEL, 6f, 1.06f, labelPl = "Lotnicza"),
    BOARDING_STUB("Boarding", "GATE", FrameStickerCategory.TRAVEL, -5f, 1.16f, labelPl = "Bilet lotn."),
    COFFEE_HEART("Latte Heart", "CAFE", FrameStickerCategory.LIFESTYLE, -8f, 1.08f, labelPl = "Latte"),
    CHAMPAGNE_COUPE("Champagne", "BRUT", FrameStickerCategory.LIFESTYLE, 8f, 1.10f, labelPl = "Szampan"),
    TROPICAL_DRINK("Drink", "DRK", FrameStickerCategory.LIFESTYLE, -6f, 1.16f, labelPl = "Drink"),
    SHELL_SCALLOP("Scallop", "SHL", FrameStickerCategory.LIFESTYLE, -14f, 1.02f, labelPl = "Muszelka"),
    SHELL_CONCH("Spiral", "SPI", FrameStickerCategory.LIFESTYLE, -18f, 1.12f, labelPl = "Muszla"),
    SHELL_CLAM("Cowrie", "COW", FrameStickerCategory.LIFESTYLE, -16f, 0.96f, labelPl = "Kauri"),
    STARFISH("Starfish", "STA", FrameStickerCategory.LIFESTYLE, 12f, 1.04f, labelPl = "Rozgwiazda"),
    WASHI_GOLD("Gold Tape", "TAPE", FrameStickerCategory.CLIPS_TAPE, -18f, 1.05f, labelPl = "Złota taśma"),
    WASHI_ROSE("Rose Tape", "ROSE", FrameStickerCategory.CLIPS_TAPE, 16f, 1.05f, labelPl = "Różowa taśma"),
    WASHI_SAGE("Sage Tape", "SAGE", FrameStickerCategory.CLIPS_TAPE, -12f, 1.05f, labelPl = "Szałwiowa"),
    PAPERCLIP("Paperclip", "CLIP", FrameStickerCategory.CLIPS_TAPE, -12f, 0.95f, labelPl = "Spinacz"),
    BINDER_CLIP("Binder", "HOLD", FrameStickerCategory.CLIPS_TAPE, -8f, 0.96f, labelPl = "Klips"),
    PHOTO_CORNER("Corner", "CRN", FrameStickerCategory.CLIPS_TAPE, 0f, 0.95f, labelPl = "Narożnik"),
    BRASS_PIN("Brass Pin", "PIN", FrameStickerCategory.CLIPS_TAPE, 0f, 0.88f, labelPl = "Pinezka"),
    WAX_SEAL("Wax Seal", "SEAL", FrameStickerCategory.SEALS, -8f, 1.0f, labelPl = "Pieczęć"),
    GOLD_WAX_SEAL("Gold Seal", "GOLD", FrameStickerCategory.SEALS, 6f, 1.0f, labelPl = "Złota pieczęć"),
    POSTAGE_STAMP("Stamp ’26", "’26", FrameStickerCategory.SEALS, 9f, 1.0f, labelPl = "Znaczek ’26"),
    STAR_DOODLE("Gold Star", "★", FrameStickerCategory.SEALS, -10f, 0.92f, labelPl = "Gwiazdka"),
    HEART_DOODLE("Heart", "♥", FrameStickerCategory.SEALS, 11f, 0.90f, labelPl = "Serce"),
    LABEL_35MM("35mm Tag", "35MM", FrameStickerCategory.LABELS, -4f, 1.0f, labelPl = "Tag 35mm"),
    LABEL_MEMORY("Memory", "NOTE", FrameStickerCategory.LABELS, 3f, 1.0f, labelPl = "Notatka"),
    BARCODE_TAG("Archive", "ARC", FrameStickerCategory.LABELS, -2f, 1.0f, labelPl = "Archiwum"),
    CUSTOM_STAMP("Custom Text", "TEXT", FrameStickerCategory.LABELS, -3f, 1.0f, labelPl = "Własny tekst"),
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
