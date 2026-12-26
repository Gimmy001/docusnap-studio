package com.docusnap.studio.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.docusnap.studio.data.PreferencesManager
import com.docusnap.studio.data.ToolRegistry
import com.docusnap.studio.ui.components.GlassBackground
import com.docusnap.studio.ui.screens.HomeScreen
import com.docusnap.studio.ui.screens.MyFilesScreen
import com.docusnap.studio.ui.screens.PrivacyInfoScreen
import com.docusnap.studio.ui.screens.tools.BatchCompressScreen
import com.docusnap.studio.ui.screens.tools.CropRotateScreen
import com.docusnap.studio.ui.screens.tools.EAadhaarSlicerScreen
import com.docusnap.studio.ui.screens.tools.ExifStripperScreen
import com.docusnap.studio.ui.screens.tools.FormatConverterScreen
import com.docusnap.studio.ui.screens.tools.IdCardA4PrintScreen
import com.docusnap.studio.ui.screens.tools.ImageToPdfScreen
import com.docusnap.studio.ui.screens.tools.InvoiceMakerScreen
import com.docusnap.studio.ui.screens.tools.KbResizerScreen
import com.docusnap.studio.ui.screens.tools.LiveQrScannerScreen
import com.docusnap.studio.ui.screens.tools.PassportPhotoScreen
import com.docusnap.studio.ui.screens.tools.PdfCompressScreen
import com.docusnap.studio.ui.screens.tools.PdfLockScreen
import com.docusnap.studio.ui.screens.tools.PdfMergeScreen
import com.docusnap.studio.ui.screens.tools.PdfReaderScreen
import com.docusnap.studio.ui.screens.tools.PdfRedactScreen
import com.docusnap.studio.ui.screens.tools.PdfRotateReorderScreen
import com.docusnap.studio.ui.screens.tools.PdfSignScreen
import com.docusnap.studio.ui.screens.tools.PdfSplitScreen
import com.docusnap.studio.ui.screens.tools.PdfToImagesScreen
import com.docusnap.studio.ui.screens.tools.PdfUnlockScreen
import com.docusnap.studio.ui.screens.tools.PdfWatermarkScreen
import com.docusnap.studio.ui.screens.tools.QrGeneratorScreen
import com.docusnap.studio.ui.screens.tools.SarkariCombinerScreen
import com.docusnap.studio.ui.screens.tools.XeroxCleanerScreen
import com.docusnap.studio.ui.theme.LocalGlassColors
import kotlinx.coroutines.launch

private data class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val bottomTabs = listOf(
    BottomTab("tab/home", "Studio Home", Icons.Outlined.GridView),
    BottomTab("tab/files", "My Files", Icons.Outlined.FolderCopy),
    BottomTab("tab/privacy", "Privacy & Info", Icons.Outlined.PrivacyTip)
)

@Composable
fun AppNavigation(
    prefs: PreferencesManager,
    isDarkMode: Boolean
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val topToolIds by prefs.topToolIds.collectAsState(initial = ToolRegistry.defaultFrequentIds)
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = bottomTabs.any { it.route == currentRoute }
    val glass = LocalGlassColors.current
    val goBack: () -> Unit = { navController.popBackStack() }

    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = glass.cardSurface) {
                    bottomTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    navController.navigate(tab.route) {
                                        popUpTo("tab/home") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, maxLines = 1) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        GlassBackground {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = if (showBottomBar) innerPadding.calculateBottomPadding() else 0.dp)
            ) {
                NavHost(
                    navController = navController,
                    startDestination = "tab/home"
                ) {
                    composable("tab/home") {
                        HomeScreen(
                            topToolIds = topToolIds,
                            isDarkMode = isDarkMode,
                            onToggleDarkMode = { scope.launch { prefs.setDarkMode(!isDarkMode) } },
                            onToolClick = { tool ->
                                scope.launch { prefs.recordToolUsage(tool.id) }
                                navController.navigate(tool.route)
                            }
                        )
                    }
                    composable("tab/files") { MyFilesScreen() }
                    composable("tab/privacy") {
                        PrivacyInfoScreen(
                            isDarkMode = isDarkMode,
                            onToggleDarkMode = { scope.launch { prefs.setDarkMode(!isDarkMode) } }
                        )
                    }

                    // Category 1 — ID & Print Studio
                    composable("tool/id_card_a4") { IdCardA4PrintScreen(onBack = goBack) }
                    composable("tool/eaadhaar_slicer") { EAadhaarSlicerScreen(onBack = goBack) }
                    composable("tool/xerox_cleaner") { XeroxCleanerScreen(onBack = goBack) }

                    // Category 2 — Passport Photo & Form Studio
                    composable("tool/passport_photo") { PassportPhotoScreen(onBack = goBack) }
                    composable("tool/sarkari_combiner") { SarkariCombinerScreen(onBack = goBack) }
                    composable("tool/kb_resizer") { KbResizerScreen(onBack = goBack) }

                    // Category 3 — Complete iLovePDF Suite
                    composable("tool/pdf_unlock") { PdfUnlockScreen(onBack = goBack) }
                    composable("tool/pdf_lock") { PdfLockScreen(onBack = goBack) }
                    composable("tool/pdf_merge") { PdfMergeScreen(onBack = goBack) }
                    composable("tool/pdf_split") { PdfSplitScreen(onBack = goBack) }
                    composable("tool/pdf_compress") { PdfCompressScreen(onBack = goBack) }
                    composable("tool/img_to_pdf") { ImageToPdfScreen(onBack = goBack) }
                    composable("tool/pdf_to_img") { PdfToImagesScreen(onBack = goBack) }
                    composable("tool/pdf_rotate") { PdfRotateReorderScreen(onBack = goBack) }
                    composable("tool/pdf_watermark") { PdfWatermarkScreen(onBack = goBack) }
                    composable("tool/pdf_sign") { PdfSignScreen(onBack = goBack) }
                    composable("tool/pdf_redact") { PdfRedactScreen(onBack = goBack) }
                    composable("tool/pdf_reader") { PdfReaderScreen(onBack = goBack) }

                    // Category 4 — Smart Image & Quick Utilities
                    composable("tool/img_converter") { FormatConverterScreen(onBack = goBack) }
                    composable("tool/exif_stripper") { ExifStripperScreen(onBack = goBack) }
                    composable("tool/batch_compress") { BatchCompressScreen(onBack = goBack) }
                    composable("tool/crop_rotate") { CropRotateScreen(onBack = goBack) }
                    composable("tool/qr_generator") { QrGeneratorScreen(onBack = goBack) }
                    composable("tool/qr_scanner") { LiveQrScannerScreen(onBack = goBack) }
                    composable("tool/receipt_maker") { InvoiceMakerScreen(onBack = goBack) }
                }
            }
        }
    }
}
