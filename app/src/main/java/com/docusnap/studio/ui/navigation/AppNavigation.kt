package com.docusnap.studio.ui.navigation

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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
    val context = LocalContext.current
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val topToolIds by prefs.topToolIds.collectAsState(initial = ToolRegistry.defaultFrequentIds)
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = bottomTabs.any { it.route == currentRoute }
    val glass = LocalGlassColors.current
    var lastBackPressTime by remember { mutableLongStateOf(0L) }

    // Safe back navigation: never pop the root home destination off the stack (fixes blank screen bug)
    val goBack: () -> Unit = {
        val routeNow = navController.currentBackStackEntry?.destination?.route
        if (routeNow != null && routeNow != "tab/home") {
            val popped = navController.popBackStack("tab/home", inclusive = false)
            if (!popped) {
                navController.navigate("tab/home") {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }

    // Double-back-to-exit guard on Home tab; back returns to Home from other tabs
    BackHandler(enabled = currentRoute == "tab/home") {
        val now = System.currentTimeMillis()
        if (now - lastBackPressTime < 2000L) {
            (context as? Activity)?.finish()
        } else {
            lastBackPressTime = now
            Toast.makeText(context, "Press back again to exit", Toast.LENGTH_SHORT).show()
        }
    }
    BackHandler(enabled = currentRoute == "tab/files" || currentRoute == "tab/privacy") {
        navController.navigate("tab/home") {
            popUpTo("tab/home") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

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
                    startDestination = "tab/home",
                    enterTransition = { EnterTransition.None },
                    exitTransition = { ExitTransition.None },
                    popEnterTransition = { EnterTransition.None },
                    popExitTransition = { ExitTransition.None }
                ) {
                    composable("tab/home") {
                        HomeScreen(
                            topToolIds = topToolIds,
                            isDarkMode = isDarkMode,
                            onToggleDarkMode = { scope.launch { prefs.setDarkMode(!isDarkMode) } },
                            onToolClick = { tool ->
                                scope.launch { prefs.recordToolUsage(tool.id) }
                                navController.navigate(tool.route) { launchSingleTop = true }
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

                    // ID & Print
                    composable("tool/id_card_a4") { IdCardA4PrintScreen(onBack = goBack) }
                    composable("tool/eaadhaar_slicer") { EAadhaarSlicerScreen(onBack = goBack) }
                    composable("tool/xerox_cleaner") { XeroxCleanerScreen(onBack = goBack) }

                    // Passport & Form
                    composable("tool/passport_photo") { PassportPhotoScreen(onBack = goBack) }
                    composable("tool/sarkari_combiner") { SarkariCombinerScreen(onBack = goBack) }
                    composable("tool/kb_resizer") { KbResizerScreen(onBack = goBack) }

                    // PDF Tools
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

                    // Image & Utilities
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
