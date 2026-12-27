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
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.FaceRetouchingNatural
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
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

enum class ToolCategory(
    val id: String,
    val title: String,
    val shortSubtitle: String,
    val accent: Color
) {
    PDF_SUITE(
        id = "pdf_suite",
        title = "Complete PDF Suite",
        shortSubtitle = "Unlock, compress, merge & sign",
        accent = AccentPdfSuite
    ),
    CSC_PRINT(
        id = "csc_print",
        title = "CSC & Print Studio",
        shortSubtitle = "Aadhaar, PAN, Voter to A4",
        accent = AccentIdPrint
    ),
    PHOTO_FORM(
        id = "photo_form",
        title = "Student, Form & Photo Studio",
        shortSubtitle = "Passport, DOP, KB & QR",
        accent = AccentPhotoForm
    )
}

data class ToolItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: ToolCategory,
    val icon: ImageVector,
    val route: String,
    val keywords: List<String> = emptyList(),
    val badge: String? = null,
    val iconColor: Color = category.accent
)

/**
 * Focused 25-tool registry for DocuSnap Studio — 100% native, offline, and high quality.
 */
object ToolRegistry {

    val coreTools: List<ToolItem> = listOf(
        // Category 1 — Complete PDF Suite (12 Tools)
        ToolItem(
            id = "pdf_unlock",
            title = "Unlock PDF",
            subtitle = "Remove e-Aadhaar/Bank password",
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
            id = "pdf_compress",
            title = "Compress PDF",
            subtitle = "Shrink size, keep text sharp",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.Compress,
            route = "tool/pdf_compress",
            keywords = listOf("compress", "shrink", "reduce", "size", "kb", "pdf"),
            badge = "HD",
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
            id = "pdf_sign",
            title = "Sign PDF",
            subtitle = "1:1 pad, drag, resize & rotate",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.Draw,
            route = "tool/pdf_sign",
            keywords = listOf("sign", "signature", "esign", "stamp", "draw", "pdf", "pad"),
            badge = "Studio",
            iconColor = Color(0xFF2563EB)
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
            id = "pdf_rotate_reorder",
            title = "Rotate & Reorder PDF",
            subtitle = "Rotate, sort or delete pages",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.RotateRight,
            route = "tool/pdf_rotate_reorder",
            keywords = listOf("rotate", "reorder", "delete", "remove", "sort", "pages", "pdf"),
            iconColor = Color(0xFFB45309)
        ),
        ToolItem(
            id = "pdf_watermark",
            title = "Page No. & Watermark",
            subtitle = "Number pages & text mark",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.TextFields,
            route = "tool/pdf_watermark",
            keywords = listOf("watermark", "stamp", "text", "page", "number", "confidential", "pdf"),
            iconColor = Color(0xFF6366F1)
        ),
        ToolItem(
            id = "pdf_reader",
            title = "Fast PDF Reader",
            subtitle = "Open, zoom & flip PDF pages",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.MenuBook,
            route = "tool/pdf_reader",
            keywords = listOf("read", "view", "reader", "viewer", "open", "pdf"),
            iconColor = Color(0xFF2B3481)
        ),

        // Category 2 — CSC & Print Studio (6 Tools)
        ToolItem(
            id = "id_card_a4",
            title = "ID Card A4 Print",
            subtitle = "Front & Back 85.6×54mm A4",
            category = ToolCategory.CSC_PRINT,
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
            category = ToolCategory.CSC_PRINT,
            icon = Icons.Outlined.ContentCut,
            route = "tool/eaadhaar_slicer",
            keywords = listOf("eaadhaar", "aadhaar", "slice", "crop", "cut", "pdf", "card"),
            badge = "300 DPI",
            iconColor = Color(0xFF06B6D4)
        ),
        ToolItem(
            id = "epan_evoter_slicer",
            title = "e-PAN & e-Voter Slicer",
            subtitle = "Auto-snap PAN & e-EPIC cards",
            category = ToolCategory.CSC_PRINT,
            icon = Icons.Outlined.CreditCard,
            route = "tool/epan_evoter_slicer",
            keywords = listOf("epan", "pan", "evoter", "voter", "epic", "election", "card", "slice"),
            badge = "300 DPI",
            iconColor = Color(0xFF0284C7)
        ),
        ToolItem(
            id = "multi_card_a4",
            title = "Multi-Card A4 Sheet",
            subtitle = "1 to 4 ID copies on A4",
            category = ToolCategory.CSC_PRINT,
            icon = Icons.Outlined.GridView,
            route = "tool/multi_card_a4",
            keywords = listOf("multi", "copies", "4", "sheet", "a4", "print", "id", "card"),
            iconColor = Color(0xFF3B49DF)
        ),
        ToolItem(
            id = "xerox_cleaner",
            title = "Xerox B&W Cleaner",
            subtitle = "Restore faded docs & erase",
            category = ToolCategory.CSC_PRINT,
            icon = Icons.Outlined.AutoFixHigh,
            route = "tool/xerox_cleaner",
            keywords = listOf("xerox", "scan", "clean", "bw", "black", "white", "contrast", "eraser"),
            iconColor = Color(0xFF475569)
        ),
        ToolItem(
            id = "receipt_maker",
            title = "Bill / Receipt Maker",
            subtitle = "Build clean A4 bill PDFs",
            category = ToolCategory.CSC_PRINT,
            icon = Icons.Outlined.ReceiptLong,
            route = "tool/receipt_maker",
            keywords = listOf("invoice", "receipt", "bill", "cash", "gst", "maker", "pdf", "shop"),
            iconColor = AccentGreen
        ),

        // Category 3 — Student, Form & Photo Studio (8 Tools)
        ToolItem(
            id = "pro_bg_eraser",
            title = "Pro Background Eraser",
            subtitle = "Auto • Magic • Manual Cutout",
            category = ToolCategory.PHOTO_FORM,
            icon = Icons.Outlined.AutoFixHigh,
            route = "tool/pro_bg_eraser",
            keywords = listOf("background", "eraser", "bg", "remove", "cutout", "magic", "auto", "transparent", "png"),
            badge = "🔥 HOT",
            iconColor = Color(0xFFFF6B35)
        ),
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
            id = "photo_dop",
            title = "Photo + Name & DOP",
            subtitle = "Add exam name & date strip",
            category = ToolCategory.PHOTO_FORM,
            icon = Icons.Outlined.PersonPin,
            route = "tool/photo_dop",
            keywords = listOf("name", "date", "dop", "photo", "ssc", "upsc", "railway", "exam", "form"),
            iconColor = Color(0xFFEC4899)
        ),
        ToolItem(
            id = "crop_rotate",
            title = "Free Crop & Rotate",
            subtitle = "Pinch zoom, flip & ratios",
            category = ToolCategory.PHOTO_FORM,
            icon = Icons.Outlined.CropRotate,
            route = "tool/crop_rotate",
            keywords = listOf("crop", "rotate", "flip", "aspect", "ratio", "image", "photo"),
            iconColor = Color(0xFF0EA5E9)
        ),
        ToolItem(
            id = "img_converter",
            title = "Convert & EXIF Clean",
            subtitle = "JPG, PNG, WebP & strip GPS",
            category = ToolCategory.PHOTO_FORM,
            icon = Icons.Outlined.Transform,
            route = "tool/img_converter",
            keywords = listOf("convert", "jpg", "png", "webp", "format", "exif", "metadata", "gps", "strip", "clean"),
            iconColor = Color(0xFF9333EA)
        ),
        ToolItem(
            id = "qr_studio",
            title = "QR Code Studio",
            subtitle = "Generate & live camera scan",
            category = ToolCategory.PHOTO_FORM,
            icon = Icons.Outlined.QrCode2,
            route = "tool/qr_studio",
            keywords = listOf("qr", "barcode", "code128", "ean", "generate", "scan", "scanner", "upi"),
            iconColor = Color(0xFF8B5CF6)
        )
    )

    fun allTools(): List<ToolItem> = coreTools

    fun toolsByCategory(category: ToolCategory): List<ToolItem> =
        coreTools.filter { it.category == category }

    fun findById(id: String): ToolItem? = coreTools.find { it.id == id }

    fun search(query: String): List<ToolItem> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return coreTools
        return coreTools.filter { item ->
            item.title.lowercase().contains(q) ||
                item.subtitle.lowercase().contains(q) ||
                item.category.title.lowercase().contains(q) ||
                item.keywords.any { it.contains(q) }
        }
    }

    val defaultFrequentIds = listOf(
        "pro_bg_eraser",
        "id_card_a4",
        "eaadhaar_slicer",
        "passport_photo",
        "pdf_compress",
        "pdf_sign"
    )
}
