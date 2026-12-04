package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BorderBlue
import com.example.ui.theme.PaleBlue
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SoftBlueTint
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class StickerPack(val label: String) {
    ALL("All Packs"),
    GREETINGS("Greetings"),
    REACTIONS("Reactions"),
    LOVE_CARE("Care"),
    DAILY_LIFE("Daily")
}

enum class StickerShapeStyle {
    SPEECH_CLOUD,
    STAR_BURST,
    SOFT_BADGE,
    STAMP_SEAL
}

data class LoyalSticker(
    val id: String,
    val pack: StickerPack,
    val emoji: String,
    val bannerText: String,
    val bgStart: Color,
    val bgEnd: Color,
    val pillColor: Color,
    val shapeStyle: StickerShapeStyle
)

object StickerCatalog {
    val allStickers: List<LoyalSticker> = listOf(
        // Greetings
        LoyalSticker("moni_wave", StickerPack.GREETINGS, "👋", "MONI!", Color(0xFF0EA5E9), Color(0xFF0369A1), Color(0xFF0F172A), StickerShapeStyle.SPEECH_CLOUD),
        LoyalSticker("good_morning", StickerPack.GREETINGS, "☀️", "MORNING!", Color(0xFFF59E0B), Color(0xFFEA580C), Color(0xFF7C2D12), StickerShapeStyle.STAR_BURST),
        LoyalSticker("good_night", StickerPack.GREETINGS, "🌙", "NIGHT!", Color(0xFF312E81), Color(0xFF1E1B4B), Color(0xFF4338CA), StickerShapeStyle.SOFT_BADGE),
        LoyalSticker("on_my_way", StickerPack.GREETINGS, "🏃", "ON MY WAY", Color(0xFF10B981), Color(0xFF047857), Color(0xFF064E3B), StickerShapeStyle.SPEECH_CLOUD),
        LoyalSticker("how_are_you", StickerPack.GREETINGS, "😊", "HOW R U?", Color(0xFF3B82F6), Color(0xFF1D4ED8), Color(0xFF1E3A8A), StickerShapeStyle.STAMP_SEAL),
        LoyalSticker("see_you", StickerPack.GREETINGS, "✨", "SEE YA!", Color(0xFF8B5CF6), Color(0xFF6D28D9), Color(0xFF4C1D95), StickerShapeStyle.STAR_BURST),

        // Reactions
        LoyalSticker("yebo_yes", StickerPack.REACTIONS, "🙌", "YEBO!!", Color(0xFF06B6D4), Color(0xFF0284C7), Color(0xFF0C4A6E), StickerShapeStyle.STAR_BURST),
        LoyalSticker("haha_laugh", StickerPack.REACTIONS, "😂", "HAHAHA!", Color(0xFFFBBF24), Color(0xFFD97706), Color(0xFF78350F), StickerShapeStyle.SPEECH_CLOUD),
        LoyalSticker("fire_lit", StickerPack.REACTIONS, "🔥", "SO LIT!", Color(0xFFEF4444), Color(0xFFEA580C), Color(0xFF7F1D1D), StickerShapeStyle.STAR_BURST),
        LoyalSticker("mind_blown", StickerPack.REACTIONS, "🤯", "WHOA!", Color(0xFFEC4899), Color(0xFF9333EA), Color(0xFF581C87), StickerShapeStyle.STAMP_SEAL),
        LoyalSticker("hundred_pct", StickerPack.REACTIONS, "💯", "100%!", Color(0xFF2563EB), Color(0xFF1E40AF), Color(0xFF0F172A), StickerShapeStyle.SOFT_BADGE),
        LoyalSticker("congrats", StickerPack.REACTIONS, "🎉", "CONGRATS!", Color(0xFF14B8A6), Color(0xFF0D9488), Color(0xFF134E4A), StickerShapeStyle.STAR_BURST),

        // Love & Care
        LoyalSticker("love_it", StickerPack.LOVE_CARE, "❤️", "LOVE IT!", Color(0xFFF43F5E), Color(0xFFBE123C), Color(0xFF881337), StickerShapeStyle.SOFT_BADGE),
        LoyalSticker("thank_you", StickerPack.LOVE_CARE, "🙏", "THANK YOU", Color(0xFF0EA5E9), Color(0xFF2563EB), Color(0xFF1E3A8A), StickerShapeStyle.STAMP_SEAL),
        LoyalSticker("sending_hugs", StickerPack.LOVE_CARE, "🤗", "BIG HUG", Color(0xFFF97316), Color(0xFFE11D48), Color(0xFF881337), StickerShapeStyle.SPEECH_CLOUD),
        LoyalSticker("proud_of_u", StickerPack.LOVE_CARE, "🌟", "SO PROUD!", Color(0xFFEAB308), Color(0xFFCA8A04), Color(0xFF713F12), StickerShapeStyle.STAR_BURST),
        LoyalSticker("miss_you", StickerPack.LOVE_CARE, "💙", "MISS YOU", Color(0xFF38BDF8), Color(0xFF0284C7), Color(0xFF0C4A6E), StickerShapeStyle.SOFT_BADGE),
        LoyalSticker("cheers", StickerPack.LOVE_CARE, "🥂", "CHEERS!", Color(0xFFA855F7), Color(0xFF7E22CE), Color(0xFF3B0764), StickerShapeStyle.STAMP_SEAL),

        // Daily Life
        LoyalSticker("coffee_time", StickerPack.DAILY_LIFE, "☕", "COFFEE?", Color(0xFF78350F), Color(0xFF92400E), Color(0xFF451A03), StickerShapeStyle.SPEECH_CLOUD),
        LoyalSticker("hustle_work", StickerPack.DAILY_LIFE, "💻", "WORKING", Color(0xFF0F172A), Color(0xFF1E40AF), Color(0xFF087BF0), StickerShapeStyle.SOFT_BADGE),
        LoyalSticker("deal_done", StickerPack.DAILY_LIFE, "🤝", "DEAL DONE", Color(0xFF059669), Color(0xFF047857), Color(0xFF022C22), StickerShapeStyle.STAMP_SEAL),
        LoyalSticker("call_me", StickerPack.DAILY_LIFE, "📞", "CALL ME", Color(0xFF0284C7), Color(0xFF0369A1), Color(0xFF0C4A6E), StickerShapeStyle.SPEECH_CLOUD),
        LoyalSticker("food_time", StickerPack.DAILY_LIFE, "🍲", "LUNCH?", Color(0xFFEA580C), Color(0xFFC2410C), Color(0xFF7C2D12), StickerShapeStyle.SOFT_BADGE),
        LoyalSticker("weekend", StickerPack.DAILY_LIFE, "🌴", "WEEKEND!", Color(0xFF10B981), Color(0xFF0284C7), Color(0xFF064E3B), StickerShapeStyle.STAR_BURST)
    )

    fun findById(id: String?): LoyalSticker? = allStickers.find { it.id == id }

    val emojiCategories: List<Pair<String, List<String>>> = listOf(
        "Smileys" to listOf("😊", "😂", "🥰", "😍", "🤩", "😎", "🥳", "🤗", "😌", "😁", "😅", "🤣", "😉", "😇", "🥺", "😢", "😮", "🤔", "😴", "🤯", "🙌"),
        "Gestures" to listOf("👋", "👍", "👎", "👏", "🙏", "🤝", "✌️", "🤞", "🫶", "💪", "👌", "🫵", "🫡", "✍️"),
        "Hearts" to listOf("❤️", "💙", "💜", "💛", "🧡", "💚", "🤍", "💖", "💝", "💘", "💕", "✨", "🌟", "🔥"),
        "Celebrate" to listOf("🎉", "🎊", "🎈", "🎁", "🎂", "🥂", "🏆", "🥇", "🎵", "🎶", "💃", "🕺", "🚀", "💯"),
        "Life" to listOf("☕", "🍲", "🍕", "🌍", "✈️", "🚗", "💻", "📱", "📸", "⚽", "☀️", "🌙", "🌴", "⛈️")
    )
}

@Composable
fun LoyalStickerArtwork(
    sticker: LoyalSticker,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val emojiFontSize = (size.value * 0.42f).sp
    val labelFontSize = (size.value * 0.105f).coerceIn(9f, 14f).sp

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h * 0.47f
            val radius = minOf(w, h) * 0.40f
            val brush = Brush.linearGradient(listOf(sticker.bgStart, sticker.bgEnd))

            when (sticker.shapeStyle) {
                StickerShapeStyle.STAR_BURST -> {
                    val points = 12
                    val path = Path()
                    for (i in 0 until points * 2) {
                        val r = if (i % 2 == 0) radius * 1.12f else radius * 0.86f
                        val angle = (i * PI / points).toFloat()
                        val x = cx + r * cos(angle)
                        val y = cy + r * sin(angle)
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    path.close()
                    drawPath(path = path, color = Color.White, style = Stroke(width = w * 0.055f))
                    drawPath(path = path, brush = brush)
                }
                StickerShapeStyle.SPEECH_CLOUD -> {
                    // White outer sticker outline + main rounded bubble + tail
                    drawCircle(color = Color.White, radius = radius * 1.07f, center = Offset(cx, cy))
                    drawCircle(brush = brush, radius = radius, center = Offset(cx, cy))
                    val tailPath = Path().apply {
                        moveTo(cx - radius * 0.45f, cy + radius * 0.65f)
                        lineTo(cx - radius * 0.82f, cy + radius * 1.05f)
                        lineTo(cx - radius * 0.08f, cy + radius * 0.82f)
                        close()
                    }
                    drawPath(tailPath, color = Color.White, style = Stroke(width = w * 0.04f))
                    drawPath(tailPath, brush = brush)
                }
                StickerShapeStyle.STAMP_SEAL -> {
                    drawCircle(color = Color.White, radius = radius * 1.08f, center = Offset(cx, cy))
                    drawCircle(brush = brush, radius = radius, center = Offset(cx, cy))
                    drawCircle(
                        color = Color.White.copy(alpha = 0.42f),
                        radius = radius * 0.86f,
                        center = Offset(cx, cy),
                        style = Stroke(width = w * 0.02f)
                    )
                }
                StickerShapeStyle.SOFT_BADGE -> {
                    drawCircle(color = Color.White, radius = radius * 1.08f, center = Offset(cx, cy))
                    drawCircle(brush = brush, radius = radius, center = Offset(cx, cy))
                    // Glossy highlight arc
                    drawCircle(
                        color = Color.White.copy(alpha = 0.22f),
                        radius = radius * 0.65f,
                        center = Offset(cx - radius * 0.2f, cy - radius * 0.22f)
                    )
                }
            }
        }

        // Center expressive emoji
        Text(
            text = sticker.emoji,
            fontSize = emojiFontSize,
            modifier = Modifier.padding(bottom = size * 0.14f)
        )

        // Crisp sticker ribbon banner at bottom
        Surface(
            shape = RoundedCornerShape(50),
            color = sticker.pillColor,
            border = BorderStroke(1.5.dp, PureWhite),
            shadowElevation = 3.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = size * 0.03f)
                .rotate(-2f)
        ) {
            Text(
                text = sticker.bannerText,
                color = PureWhite,
                fontSize = labelFontSize,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.4.sp,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = size * 0.10f, vertical = size * 0.025f)
            )
        }
    }
}

@Composable
fun StickerAndEmojiPanel(
    onEmojiSelected: (String) -> Unit,
    onBackspace: () -> Unit,
    onStickerSelected: (LoyalSticker) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(1) } // 0 = Emojis, 1 = Stickers (polished WhatsApp-style tray)
    var selectedEmojiCat by remember { mutableIntStateOf(0) }
    var selectedStickerPack by remember { mutableStateOf(StickerPack.ALL) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 250.dp, max = 300.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Mode Bar: Emojis | Stickers
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PaleBlue.copy(alpha = 0.6f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TrayModeChip(
                    icon = Icons.Filled.EmojiEmotions,
                    label = "Emojis",
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    modifier = Modifier.weight(1f)
                )
                TrayModeChip(
                    icon = Icons.Filled.StickyNote2,
                    label = "Stickers",
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    modifier = Modifier.weight(1f)
                )
                if (activeTab == 0) {
                    IconButton(
                        onClick = onBackspace,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = "Backspace",
                            tint = PrimaryBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (activeTab == 0) {
                // Emoji category chips
                val categories = StickerCatalog.emojiCategories
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEachIndexed { idx, (title, _) ->
                        val selected = idx == selectedEmojiCat
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) SoftBlueTint else Color.Transparent,
                            border = BorderStroke(1.dp, if (selected) PrimaryBlue else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selectedEmojiCat = idx }
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) PrimaryBlue else SecondaryText,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                val emojis = categories[selectedEmojiCat].second
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    val cols = if (maxWidth >= 520.dp) 10 else 7
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        emojis.chunked(cols).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                rowItems.forEach { emoji ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onEmojiSelected(emoji) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(text = emoji, fontSize = 24.sp)
                                    }
                                }
                                repeat(cols - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            } else {
                // WhatsApp-style Sticker Pack strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StickerPack.entries.forEach { pack ->
                        val selected = pack == selectedStickerPack
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) SoftBlueTint else Color.Transparent,
                            border = BorderStroke(1.dp, if (selected) PrimaryBlue else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selectedStickerPack = pack }
                        ) {
                            Text(
                                text = pack.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) PrimaryBlue else SecondaryText,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                val stickers = remember(selectedStickerPack) {
                    if (selectedStickerPack == StickerPack.ALL) StickerCatalog.allStickers
                    else StickerCatalog.allStickers.filter { it.pack == selectedStickerPack }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    val cols = if (maxWidth >= 560.dp) 6 else 4
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        stickers.chunked(cols).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { sticker ->
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { onStickerSelected(sticker) }
                                            .padding(vertical = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        LoyalStickerArtwork(sticker = sticker, size = 72.dp)
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = sticker.bannerText,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = SecondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                                repeat(cols - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrayModeChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) PrimaryBlue else MaterialTheme.colorScheme.surface,
        border = if (selected) null else BorderStroke(1.dp, BorderBlue),
        modifier = modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) PureWhite else PrimaryBlue,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) PureWhite else PrimaryBlue,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
