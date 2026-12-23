package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
 * Single place to replace placeholder donation links and wallet addresses before release.
 */
object SupportConfig {
    const val BUY_ME_A_COFFEE_URL = "https://buymeacoffee.com/your-handle-placeholder"
    const val BTC_ADDRESS = "bc1qplaceholder0000000000000000000000000000"
    const val ETH_ADDRESS = "0x000000000000000000000000000000PLACEHOLDER"
    const val ALGO_ADDRESS = "PLACEHOLDERALGO000000000000000000000000000000000000000000"
}

private data class CryptoWallet(
    val id: String,
    val symbol: String,
    val name: String,
    val network: String,
    val usdcNote: String? = null,
    val address: String,
    val accent: Color,
)

private val CRYPTO_WALLETS = listOf(
    CryptoWallet(
        id = "btc",
        symbol = "₿",
        name = "Bitcoin",
        network = "BTC · SegWit",
        address = SupportConfig.BTC_ADDRESS,
        accent = Color(0xFFF7931A),
    ),
    CryptoWallet(
        id = "eth",
        symbol = "Ξ",
        name = "Ethereum",
        network = "ETH · ERC-20 / USDC",
        usdcNote = "Also accepts USDC on Ethereum (ERC-20)",
        address = SupportConfig.ETH_ADDRESS,
        accent = Color(0xFF8C9EFF),
    ),
    CryptoWallet(
        id = "algo",
        symbol = "Ⱥ",
        name = "Algorand",
        network = "ALGO · Mainnet / USDC",
        usdcNote = "Also accepts USDC on Algorand (ASA)",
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
                            text = "Buy Me a Coffee",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Support independent offline development",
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
                        contentDescription = "Close support screen",
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Hero Buy Me a Coffee Card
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
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "Free forever. Zero ads. 100% offline.",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                            Text(
                                text = "PhotoEnhancer AI runs real on-device Neural AI without subscriptions, cloud uploads, or tracking. If it helps your photography, buying a coffee keeps new updates coming.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.84f),
                            )

                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val opened = openExternalSupportUrl(
                                        context = context,
                                        url = SupportConfig.BUY_ME_A_COFFEE_URL,
                                    )
                                    if (!opened) {
                                        onFeedback("No browser available to open Buy Me a Coffee.")
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.tertiary,
                                    contentColor = Color(0xFF14110C),
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("open_buy_me_a_coffee_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalCafe,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Support on Buy Me a Coffee",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }

                            Text(
                                text = SupportConfig.BUY_ME_A_COFFEE_URL,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = Color.White.copy(alpha = 0.56f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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
                            text = "CRYPTO DONATIONS",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                        Text(
                            text = "Tap Copy to place a wallet address on your clipboard. ETH and ALGO addresses also accept USDC on their networks.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.58f),
                        )
                    }
                }

                // BTC / ETH / ALGO cards
                items(CRYPTO_WALLETS, key = { it.id }) { wallet ->
                    val isCopied = copiedWalletId == wallet.id
                    CryptoWalletCard(
                        wallet = wallet,
                        isCopied = isCopied,
                        onCopy = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            copyWalletAddress(context, wallet.name, wallet.address)
                            copiedWalletId = wallet.id
                            onFeedback("${wallet.name} placeholder address copied.")
                        },
                    )
                }

                // Clear placeholder notice so nobody mistakes demo addresses for real ones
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
                                text = "Placeholder addresses shown for testing. Replace SupportConfig values (Buy Me a Coffee URL, BTC, ETH, ALGO) with your real links before publishing.",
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
                            contentDescription = "Copy ${wallet.name} address",
                            tint = if (isCopied) wallet.accent else Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isCopied) "Copied" else "Copy",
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

            if (wallet.usdcNote != null) {
                Text(
                    text = wallet.usdcNote,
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

private fun openExternalSupportUrl(context: Context, url: String): Boolean {
    return runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}
