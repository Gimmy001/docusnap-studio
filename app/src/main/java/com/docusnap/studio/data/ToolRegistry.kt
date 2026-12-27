package com.docusnap.studio.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CallMerge
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.CropRotate
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.FaceRetouchingNatural
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.HideImage
import androidx.compose.material.icons.outlined.HowToVote
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LayersClear
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PersonPin
import androidx.compose.material.icons.outlined.PhotoSizeSelectLarge
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Transform
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.docusnap.studio.ui.theme.AccentGreen
import com.docusnap.studio.ui.theme.AccentIdPrint
import com.docusnap.studio.ui.theme.AccentPdfSuite
import com.docusnap.studio.ui.theme.AccentPhotoForm
import com.docusnap.studio.ui.theme.AccentTeal
import com.docusnap.studio.ui.theme.AccentUtilities

enum class ToolCategory(
    val id: String,
    val title: String,
    val shortSubtitle: String,
    val accent: Color
) {
    ID_PRINT(
        id = "id_print",
        title = "CSC & ID Print",
        shortSubtitle = "Aadhaar, PAN, Voter to A4",
        accent = AccentIdPrint
    ),
    PHOTO_FORM(
        id = "photo_form",
        title = "Passport & Form",
        shortSubtitle = "Auto BG, DOP & sign KB",
        accent = AccentPhotoForm
    ),
    PDF_SUITE(
        id = "pdf_suite",
        title = "PDF Master Suite",
        shortSubtitle = "Unlock, merge, compress",
        accent = AccentPdfSuite
    ),
    UTILITIES(
        id = "utilities",
        title = "Image & Utilities",
        shortSubtitle = "Convert, QR & invoice",
        accent = AccentUtilities
    )
}

/** Scalable 4-Phase × 30-Tool architecture (120+ tools total; future phases plug in cleanly). */
enum class ToolPhase { PHASE_1, PHASE_2, PHASE_3, PHASE_4 }

data class ToolItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: ToolCategory,
    val icon: ImageVector,
    val route: String,
    val phase: ToolPhase = ToolPhase.PHASE_1,
    val keywords: List<String> = emptyList(),
    val badge: String? = null,
    val iconColor: Color = category.accent
)

/**
 * Scalable data-driven ToolRegistry powering all 30 Phase 1 flagship tools
 * and ready to accept Phases 2, 3, and 4 without refactoring.
 */
object ToolRegistry {

    val phase1Tools: List<ToolItem> = listOf(
        // 1–6: CSC & ID Card Print Studio (300 DPI)
        ToolItem(
            id = "id_card_a4",
            title = "ID Card A4 Print",
            subtitle = "Front & Back 85.6×54mm A4",
            category = ToolCategory.ID_PRINT,
            icon = Icons.Outlined.Badge,
            route = "tool/id_card_a4",
            keywords = listOf("aadhaar", "pan", "voter", "driving", "card", "print", "a4", "id"),
            badge = "300 DPI",
            iconColor = Color(0xFF2B3481)
        ),
        ToolItem(
            id = "eaadhaar_slicer",
            title = "e-Aadhaar Slicer",
            subtitle = "Auto-snap bottom front/back",
            category = ToolCategory.ID_PRINT,
            icon = Icons.Outlined.ContentCut,
            route = "tool/eaadhaar_slicer",
            keywords = listOf("eaadhaar", "aadhaar", "slice", "crop", "cut", "pdf", "card"),
            iconColor = Color(0xFF06B6D4)
        ),
        ToolItem(
            id = "epan_slicer",
            title = "e-PAN Slicer",
            subtitle = "Crop e-PAN card at 300 DPI",
            category = ToolCategory.ID_PRINT,
            icon = Icons.Outlined.CreditCard,
            route = "tool/epan_slicer",
            keywords = listOf("epan", "pan", "card", "slice", "nsdl", "uti", "pdf"),
            iconColor = Color(0xFF0284C7)
        ),
        ToolItem(
            id = "evoter_slicer",
            title = "e-Voter Slicer",
            subtitle = "Auto-snap upper e-EPIC card",
            category = ToolCategory.ID_PRINT,
            icon = Icons.Outlined.HowToVote,
            route = "tool/evoter_slicer",
            keywords = listOf("evoter", "voter", "epic", "election", "card", "slice", "pdf"),
            iconColor = Color(0xFF0D9488)
        ),
        ToolItem(
            id = "xerox_cleaner",
            title = "Xerox B&W Cleaner",
            subtitle = "Restore faded docs & erase",
            category = ToolCategory.ID_PRINT,
            icon = Icons.Outlined.AutoFixHigh,
            route = "tool/xerox_cleaner",
            keywords = listOf("xerox", "scan", "clean", "bw", "black", "white", "contrast", "eraser"),
            iconColor = Color(0xFF475569)
        ),
        ToolItem(
            id = "multi_card_a4",
            title = "Multi-Card A4 Sheet",
            subtitle = "1 to 4 ID copies on A4",
            category = ToolCategory.ID_PRINT,
            icon = Icons.Outlined.GridView,
            route = "tool/multi_card_a4",
            keywords = listOf("multi", "copies", "4", "sheet", "a4", "print", "id", "card"),
            iconColor = Color(0xFF3B49DF)
        ),

        // 7–11: Passport Photo & Sarkari Form Studio
        ToolItem(
            id = "passport_photo",
            title = "Passport Photo + BG",
            subtitle = "Auto BG & 6/row A4 grid",
            category = ToolCategory.PHOTO_FORM,
            icon = Icons.Outlined.FaceRetouchingNatural,
            route = "tool/passport_photo",
            keywords = listOf("passport", "photo", "background", "bg", "remove", "blue", "white", "red", "stamp"),
            badge = "Studio",
            iconColor = Color(0xFFF43F5E)
        ),
        ToolItem(
            id = "sarkari_combiner",
            title = "Photo + Sign Joiner",
            subtitle = "Sarkari 20KB–50KB export",
            category = ToolCategory.PHOTO_FORM,
            icon = Icons.Outlined.FilterNone,
            route = "tool/sarkari_combiner",
            keywords = listOf("sarkari", "ssc", "upsc", "form", "signature", "photo", "combine", "merge", "20kb", "50kb"),
            iconColor = Color(0xFF10B981)
        ),
        ToolItem(
            id = "photo_dop",
            title = "Photo + Name & DOP",
            subtitle = "Add exam name & date strip",
            category = ToolCategory.PHOTO_FORM,
            icon = Icons.Outlined.PersonPin,
            route = "tool/photo_dop",
            keywords = listOf("name", "date", "dop", "photo", "ssc", "upsc", "railway", "exam", "form"),
            badge = "New",
            iconColor = Color(0xFFEC4899)
        ),
        ToolItem(
            id = "kb_resizer",
            title = "Exact KB Resizer",
            subtitle = "Resize to 20/50/100 KB or MB",
            category = ToolCategory.PHOTO_FORM,
            icon = Icons.Outlined.PhotoSizeSelectLarge,
            route = "tool/kb_resizer",
            keywords = listOf("kb", "mb", "resize", "size", "compress", "target", "20kb", "50kb", "100kb"),
            iconColor = Color(0xFF06B6D4)
        ),
        ToolItem(
            id = "pdf_sign",
            title = "E-Signature Studio",
            subtitle = "9:16 pad & PDF transform",
            category = ToolCategory.PHOTO_FORM,
            icon = Icons.Outlined.Draw,
            route = "tool/pdf_sign",
            keywords = listOf("sign", "signature", "esign", "stamp", "draw", "pdf", "pad"),
            iconColor = Color(0xFF2563EB)
        ),

        // 12–24: Complete PDF Master Suite
        ToolItem(
            id = "pdf_unlock",
            title = "Unlock PDF",
            subtitle = "Remove e-Aadhaar password",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.LockOpen,
            route = "tool/pdf_unlock",
            keywords = listOf("unlock", "password", "remove", "decrypt", "aadhaar", "bank", "pdf"),
            badge = "Hot",
            iconColor = Color(0xFFF59E0B)
        ),
        ToolItem(
            id = "pdf_lock",
            title = "Protect PDF",
            subtitle = "Lock PDF with password",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.Lock,
            route = "tool/pdf_lock",
            keywords = listOf("lock", "protect", "password", "encrypt", "secure", "pdf"),
            iconColor = Color(0xFFD97706)
        ),
        ToolItem(
            id = "pdf_merge",
            title = "Merge PDFs",
            subtitle = "Combine & reorder PDFs",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.CallMerge,
            route = "tool/pdf_merge",
            keywords = listOf("merge", "combine", "join", "pdf"),
            iconColor = Color(0xFFEA580C)
        ),
        ToolItem(
            id = "pdf_split",
            title = "Split / Extract PDF",
            subtitle = "Extract selected pages",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.CallSplit,
            route = "tool/pdf_split",
            keywords = listOf("split", "extract", "pages", "range", "pdf"),
            iconColor = Color(0xFFF97316)
        ),
        ToolItem(
            id = "pdf_compress",
            title = "Compress PDF",
            subtitle = "Shrink with target KB slider",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.Compress,
            route = "tool/pdf_compress",
            keywords = listOf("compress", "shrink", "reduce", "size", "kb", "pdf"),
            iconColor = Color(0xFFEF4444)
        ),
        ToolItem(
            id = "img_to_pdf",
            title = "Image to PDF",
            subtitle = "Photos to 300 DPI A4 PDF",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.PictureAsPdf,
            route = "tool/img_to_pdf",
            keywords = listOf("image", "photo", "jpg", "png", "pdf", "convert"),
            iconColor = Color(0xFFDC2626)
        ),
        ToolItem(
            id = "pdf_to_img",
            title = "PDF to HD Images",
            subtitle = "Export crisp 300 DPI pages",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.Image,
            route = "tool/pdf_to_img",
            keywords = listOf("pdf", "image", "png", "jpg", "export", "hd", "300dpi"),
            iconColor = Color(0xFFE11D48)
        ),
        ToolItem(
            id = "pdf_rotate",
            title = "Rotate PDF Pages",
            subtitle = "Turn pages 90°, 180°, 270°",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.RotateRight,
            route = "tool/pdf_rotate",
            keywords = listOf("rotate", "turn", "orientation", "pages", "pdf"),
            iconColor = Color(0xFFB45309)
        ),
        ToolItem(
            id = "pdf_reorder",
            title = "Reorder / Delete Pages",
            subtitle = "Arrange or drop PDF pages",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.DeleteSweep,
            route = "tool/pdf_reorder",
            keywords = listOf("reorder", "delete", "remove", "sort", "order", "pages", "pdf"),
            iconColor = Color(0xFFC2410C)
        ),
        ToolItem(
            id = "pdf_page_numbers",
            title = "Add Page Numbers",
            subtitle = "Number every PDF page",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.FormatListNumbered,
            route = "tool/pdf_page_numbers",
            keywords = listOf("page", "number", "numbering", "footer", "pdf"),
            iconColor = Color(0xFF0284C7)
        ),
        ToolItem(
            id = "pdf_watermark",
            title = "Text Watermark",
            subtitle = "Stamp diagonal text mark",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.TextFields,
            route = "tool/pdf_watermark",
            keywords = listOf("watermark", "stamp", "text", "confidential", "pdf"),
            iconColor = Color(0xFF6366F1)
        ),
        ToolItem(
            id = "pdf_redact",
            title = "Redact / Mask PDF",
            subtitle = "Hide Aadhaar & private info",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.Security,
            route = "tool/pdf_redact",
            keywords = listOf("redact", "mask", "hide", "aadhaar", "sensitive", "privacy", "pdf"),
            iconColor = Color(0xFF334155)
        ),
        ToolItem(
            id = "pdf_reader",
            title = "Fast PDF Reader",
            subtitle = "Open & flip PDF pages",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.MenuBook,
            route = "tool/pdf_reader",
            keywords = listOf("read", "view", "reader", "viewer", "open", "pdf"),
            iconColor = Color(0xFF2B3481)
        ),

        // 25–30: Smart Image & Quick Daily Utilities
        ToolItem(
            id = "img_converter",
            title = "Format Converter",
            subtitle = "Convert JPG, PNG & WebP",
            category = ToolCategory.UTILITIES,
            icon = Icons.Outlined.Transform,
            route = "tool/img_converter",
            keywords = listOf("convert", "jpg", "png", "webp", "format", "image"),
            iconColor = Color(0xFF9333EA)
        ),
        ToolItem(
            id = "batch_compress",
            title = "Batch Compressor",
            subtitle = "Shrink multiple photos fast",
            category = ToolCategory.UTILITIES,
            icon = Icons.Outlined.HideImage,
            route = "tool/batch_compress",
            keywords = listOf("batch", "bulk", "compress", "multiple", "images", "shrink"),
            iconColor = Color(0xFF7C3AED)
        ),
        ToolItem(
            id = "exif_stripper",
            title = "EXIF Stripper",
            subtitle = "Remove GPS & camera info",
            category = ToolCategory.UTILITIES,
            icon = Icons.Outlined.LayersClear,
            route = "tool/exif_stripper",
            keywords = listOf("exif", "metadata", "gps", "location", "strip", "privacy"),
            iconColor = Color(0xFF4F46E5)
        ),
        ToolItem(
            id = "crop_rotate",
            title = "Free Crop & Rotate",
            subtitle = "Pinch zoom, ratios & tone",
            category = ToolCategory.UTILITIES,
            icon = Icons.Outlined.CropRotate,
            route = "tool/crop_rotate",
            keywords = listOf("crop", "rotate", "flip", "aspect", "ratio", "image", "photo"),
            iconColor = Color(0xFF06B6D4)
        ),
        ToolItem(
            id = "qr_studio",
            title = "QR & Barcode Studio",
            subtitle = "Generate & scan live codes",
            category = ToolCategory.UTILITIES,
            icon = Icons.Outlined.QrCode2,
            route = "tool/qr_studio",
            keywords = listOf("qr", "barcode", "code128", "ean", "generate", "scan", "scanner", "upi"),
            iconColor = Color(0xFF8B5CF6)
        ),
        ToolItem(
            id = "receipt_maker",
            title = "GST Invoice / Receipt",
            subtitle = "Build clean A4 bill PDFs",
            category = ToolCategory.UTILITIES,
            icon = Icons.Outlined.ReceiptLong,
            route = "tool/receipt_maker",
            keywords = listOf("invoice", "receipt", "bill", "gst", "maker", "pdf", "shop"),
            iconColor = AccentGreen
        )
    )

    private val extraRegisteredTools = mutableListOf<ToolItem>()

    fun registerPluginTools(tools: List<ToolItem>) {
        extraRegisteredTools.addAll(tools)
    }

    fun allTools(): List<ToolItem> = phase1Tools + HybridToolsData.allHybridTools + extraRegisteredTools

    fun toolsByCategory(category: ToolCategory): List<ToolItem> =
        allTools().filter { it.category == category }

    fun findById(id: String): ToolItem? = allTools().find { it.id == id }

    fun search(query: String): List<ToolItem> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return allTools()
        return allTools().filter { item ->
            item.title.lowercase().contains(q) ||
                item.subtitle.lowercase().contains(q) ||
                item.category.title.lowercase().contains(q) ||
                item.keywords.any { it.contains(q) }
        }
    }

    val defaultFrequentIds = listOf(
        "eaadhaar_slicer",
        "passport_photo",
        "pdf_compress",
        "pdf_sign",
        "kb_resizer",
        "pdf_unlock"
    )
}
