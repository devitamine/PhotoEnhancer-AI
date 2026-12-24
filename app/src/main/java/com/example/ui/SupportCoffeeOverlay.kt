package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Live crypto donation addresses configured (ETH / ALGO + USDC).
 */
object SupportConfig {
    const val ETH_ADDRESS = "0x9025342E6B56b8B166A2b29E13DdEBEd8113C6d5"
    const val ALGO_ADDRESS = "YLBLU2VRN6LVWDIZ6GD5ZVAUG55I275TVIYAXCTKEBHDSPMLYICV7RIGQE"
}

private data class CryptoWallet(
    val id: String,
    val symbol: String,
    val name: String,
    val network: String,
    val usdcNoteEn: String? = null,
    val usdcNotePl: String? = null,
    val address: String,
    val accent: Color,
)

private val CRYPTO_WALLETS = listOf(
    CryptoWallet(
        id = "eth",
        symbol = "Ξ",
        name = "Ethereum",
        network = "ETH · EVM / USDC",
        usdcNoteEn = "EVM network — also accepts USDC",
        usdcNotePl = "Sieć EVM — przyjmuje też USDC",
        address = SupportConfig.ETH_ADDRESS,
        accent = Color(0xFF8C9EFF),
    ),
    CryptoWallet(
        id = "algo",
        symbol = "Ⱥ",
        name = "Algorand",
        network = "ALGO · Mainnet / USDC",
        usdcNoteEn = "Algorand network — also accepts USDC (ASA)",
        usdcNotePl = "Sieć Algorand — przyjmuje też USDC (ASA)",
        address = SupportConfig.ALGO_ADDRESS,
        accent = Color(0xFF6EE7B7),
    ),
)

@Composable
fun SupportCoffeeOverlay(
    onClose: () -> Unit,
    onFeedback: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var copiedWalletId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(copiedWalletId) {
        if (copiedWalletId != null) {
            delay(2000L)
            copiedWalletId = null
        }
    }

    BackHandler(onBack = onClose)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A0A0D),
                        Color(0xFF12100E),
                        Color(0xFF0A0A0C),
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("support_coffee_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .padding(horizontal = 16.dp),
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f))
                            .border(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalCafe,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column {
                        Text(
                            text = tr("Support Project", "Wesprzyj projekt"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = tr(
                                en = "Support independent offline development",
                                pl = "Wesprzyj niezależny rozwój aplikacji offline",
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                IconButton(
                    onClick = onClose,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Color(0xFF1A1A20),
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("close_support_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = tr("Close support screen", "Zamknij ekran wsparcia"),
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Intro Card
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0xFF171412),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.34f),
                                RoundedCornerShape(22.dp),
                            ),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = tr(
                                    en = "Free forever. Zero ads. 100% offline.",
                                    pl = "Zawsze za darmo. Zero reklam. 100% offline.",
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                            Text(
                                text = tr(
                                    en = "PhotoEnhancer AI runs real on-device Neural AI without subscriptions, cloud uploads, or tracking. If it helps your photography, you can optionally support future updates via crypto below.",
                                    pl = "PhotoEnhancer AI działa w pełni na Twoim telefonie — bez abonamentu, chmury i śledzenia. Jeśli pomaga Ci w obróbce zdjęć, możesz dobrowolnie wesprzeć rozwój projektu poniżej.",
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.84f),
                            )
                        }
                    }
                }

                // Crypto section header
                item {
                    Column(
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = tr("CRYPTO DONATIONS", "WSPARCIE KRYPTO"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                        Text(
                            text = tr(
                                en = "Tap Copy to place a wallet address on your clipboard. ETH and ALGO addresses also accept USDC on their networks.",
                                pl = "Stuknij Kopiuj, aby skopiować adres portfela. Adresy ETH i ALGO przyjmują również USDC w swoich sieciach.",
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.58f),
                        )
                    }
                }

                // ETH / ALGO cards
                items(CRYPTO_WALLETS, key = { it.id }) { wallet ->
                    val isCopied = copiedWalletId == wallet.id
                    CryptoWalletCard(
                        wallet = wallet,
                        isCopied = isCopied,
                        onCopy = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            copyWalletAddress(context, wallet.name, wallet.address)
                            copiedWalletId = wallet.id
                            onFeedback(
                                tr(
                                    en = "${wallet.name} address copied.",
                                    pl = "Skopiowano adres ${wallet.name}.",
                                )
                            )
                        },
                    )
                }

                // Active wallet notice
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF1D1810),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f),
                                RoundedCornerShape(16.dp),
                            ),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(18.dp),
                            )
                            Text(
                                text = tr(
                                    en = "ETH (EVM) and Algorand addresses are live and also accept USDC on their respective networks.",
                                    pl = "Adresy ETH (EVM) i Algorand są aktywne i przyjmują również USDC w swoich sieciach.",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.72f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CryptoWalletCard(
    wallet: CryptoWallet,
    isCopied: Boolean,
    onCopy: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF141419),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isCopied) wallet.accent.copy(alpha = 0.70f) else Color.White.copy(alpha = 0.10f),
                RoundedCornerShape(18.dp),
            )
            .testTag("wallet_card_${wallet.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(wallet.accent.copy(alpha = 0.16f))
                            .border(1.dp, wallet.accent.copy(alpha = 0.50f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = wallet.symbol,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = wallet.accent,
                        )
                    }
                    Column {
                        Text(
                            text = wallet.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Text(
                            text = wallet.network,
                            style = MaterialTheme.typography.labelSmall,
                            color = wallet.accent,
                        )
                    }
                }

                Surface(
                    onClick = onCopy,
                    shape = RoundedCornerShape(50),
                    color = if (isCopied) wallet.accent.copy(alpha = 0.22f) else Color(0xFF1E1E26),
                    modifier = Modifier
                        .height(48.dp)
                        .border(
                            1.dp,
                            if (isCopied) wallet.accent else Color.White.copy(alpha = 0.14f),
                            RoundedCornerShape(50),
                        )
                        .testTag("copy_wallet_${wallet.id}_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (isCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = tr("Copy ${wallet.name} address", "Kopiuj adres ${wallet.name}"),
                            tint = if (isCopied) wallet.accent else Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isCopied) tr("Copied", "Skopiowano") else tr("Copy", "Kopiuj"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isCopied) wallet.accent else Color.White.copy(alpha = 0.90f),
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0C0C10))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = wallet.address,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = Color.White.copy(alpha = 0.82f),
                )
            }

            val noteEn = wallet.usdcNoteEn
            val notePl = wallet.usdcNotePl
            if (noteEn != null && notePl != null) {
                Text(
                    text = tr(noteEn, notePl),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = wallet.accent.copy(alpha = 0.90f),
                )
            }
        }
    }
}

private fun copyWalletAddress(context: Context, label: String, address: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, address))
}
