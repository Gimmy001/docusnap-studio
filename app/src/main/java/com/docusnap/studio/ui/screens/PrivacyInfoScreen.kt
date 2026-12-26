package com.docusnap.studio.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.docusnap.studio.BuildConfig
import com.docusnap.studio.ui.components.GlassCard
import com.docusnap.studio.ui.components.PrivacyTrustBanner
import com.docusnap.studio.ui.theme.LocalGlassColors

@Composable
fun PrivacyInfoScreen(
    isDarkMode: Boolean,
    onToggleDarkMode: () -> Unit
) {
    val glass = LocalGlassColors.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Privacy & Info",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Zero-upload guarantee, appearance & roadmap",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item { PrivacyTrustBanner() }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.DarkMode,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Deep Midnight Dark Mode",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = if (isDarkMode) "Deep Midnight Indigo active" else "Royal Indigo & Pearl active",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(checked = isDarkMode, onCheckedChange = { onToggleDarkMode() })
                }
            }
        }

        item {
            PolicyItemCard(
                icon = Icons.Outlined.CloudOff,
                title = "Zero Internet Permission",
                body = "DocuSnap Studio does not even request android.permission.INTERNET. Every PDF edit, ID card print layout, passport photo cutout, compression, and QR scan happens 100% locally on your phone.",
                tint = glass.privacyAccent
            )
        }
        item {
            PolicyItemCard(
                icon = Icons.Outlined.Shield,
                title = "Safe for Aadhaar, PAN & Bank PDFs",
                body = "Sensitive ID cards, masked e-Aadhaar PDFs, signatures, and bank statements stay strictly inside your app's private storage until you choose to Share or Delete them.",
                tint = MaterialTheme.colorScheme.primary
            )
        }
        item {
            PolicyItemCard(
                icon = Icons.Outlined.VerifiedUser,
                title = "100% Free & Open-Source Stack",
                body = "Powered by Jetpack Compose, Native Android PdfRenderer/PdfDocument, Apache PDFBox Android, ZXing, CameraX, and Google Play Services ML Kit (zero paid APIs, zero watermarks).",
                tint = MaterialTheme.colorScheme.primary
            )
        }
        item {
            PolicyItemCard(
                icon = Icons.Outlined.Layers,
                title = "Phase 1 → 2 → 3 Super-App Roadmap",
                body = "• Phase 1 (Live Now): 25 flagship ID Card Print, Passport Photo, Sarkari Form, iLovePDF & Quick Utility tools.\n• Phase 2 (Planned): Jellykit-style Text, Case, JSON, Markdown, Hash & Unit Converters.\n• Phase 3 (Planned): Finance, GST/EMI calculators, Barcode bulk tools & productivity plugins via ToolRegistry.",
                tint = MaterialTheme.colorScheme.primary
            )
        }
        item {
            Text(
                text = "DocuSnap Studio v${BuildConfig.VERSION_NAME} • Built with Kotlin & Jetpack Compose",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun PolicyItemCard(
    icon: ImageVector,
    title: String,
    body: String,
    tint: androidx.compose.ui.graphics.Color
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
