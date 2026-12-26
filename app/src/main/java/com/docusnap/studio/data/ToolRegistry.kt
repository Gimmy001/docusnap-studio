package com.docusnap.studio.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CallMerge
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.CropRotate
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.FaceRetouchingNatural
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.HideImage
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LayersClear
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PhotoSizeSelectLarge
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Transform
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.docusnap.studio.ui.theme.AccentIdPrint
import com.docusnap.studio.ui.theme.AccentPdfSuite
import com.docusnap.studio.ui.theme.AccentPhotoForm
import com.docusnap.studio.ui.theme.AccentUtilities

enum class ToolCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val accent: Color
) {
    ID_PRINT(
        id = "id_print",
        title = "ID & Print Studio",
        subtitle = "Aadhaar print sheets, slicing & Xerox cleanup",
        accent = AccentIdPrint
    ),
    PHOTO_FORM(
        id = "photo_form",
        title = "Passport Photo & Form Studio",
        subtitle = "AI BG removal, Sarkari combiner & KB resizer",
        accent = AccentPhotoForm
    ),
    PDF_SUITE(
        id = "pdf_suite",
        title = "Complete iLovePDF Suite",
        subtitle = "12 native offline PDF editing & security tools",
        accent = AccentPdfSuite
    ),
    UTILITIES(
        id = "utilities",
        title = "Smart Image & Quick Utilities",
        subtitle = "Converters, EXIF privacy, QR & receipt maker",
        accent = AccentUtilities
    )
}

enum class ToolPhase { PHASE_1, PHASE_2, PHASE_3 }

data class ToolItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: ToolCategory,
    val icon: ImageVector,
    val route: String,
    val phase: ToolPhase = ToolPhase.PHASE_1,
    val keywords: List<String> = emptyList(),
    val badge: String? = null
)

/**
 * Scalable data-driven ToolRegistry.
 * Adding 75+ future Jellykit-style Text, Image, Barcode, Unit, Finance & Utility tools
 * in Phase 2/3 only requires registering new ToolItem entries here without refactoring UI.
 */
object ToolRegistry {

    val phase1Tools: List<ToolItem> = listOf(
        // Category 1 — ID & Print Studio
        ToolItem(
            id = "id_card_a4",
            title = "ID Card A4 Print",
            subtitle = "Front & back 85.6×54mm with cut lines",
            category = ToolCategory.ID_PRINT,
            icon = Icons.Outlined.Badge,
            route = "tool/id_card_a4",
            keywords = listOf("aadhaar", "pan", "voter", "driving", "card", "print", "a4", "id"),
            badge = "Popular"
        ),
        ToolItem(
            id = "eaadhaar_slicer",
            title = "e-Aadhaar Card Slicer",
            subtitle = "Extract bottom card & arrange on A4",
            category = ToolCategory.ID_PRINT,
            icon = Icons.Outlined.ContentCut,
            route = "tool/eaadhaar_slicer",
            keywords = listOf("eaadhaar", "aadhaar", "slice", "crop", "cut", "pdf", "bottom")
        ),
        ToolItem(
            id = "xerox_cleaner",
            title = "Xerox Doc Cleaner",
            subtitle = "High-contrast B&W enhance for faded docs",
            category = ToolCategory.ID_PRINT,
            icon = Icons.Outlined.AutoFixHigh,
            route = "tool/xerox_cleaner",
            keywords = listOf("xerox", "scan", "clean", "bw", "black", "white", "contrast", "document")
        ),

        // Category 2 — Passport Photo & Form Studio
        ToolItem(
            id = "passport_photo",
            title = "Passport Photo + BG",
            subtitle = "ML Kit BG removal & A4/4×6 print sheet",
            category = ToolCategory.PHOTO_FORM,
            icon = Icons.Outlined.FaceRetouchingNatural,
            route = "tool/passport_photo",
            keywords = listOf("passport", "photo", "background", "bg", "remove", "blue", "white", "red", "stamp"),
            badge = "AI"
        ),
        ToolItem(
            id = "sarkari_combiner",
            title = "Photo + Sign Combiner",
            subtitle = "Vertical merge & auto 20KB–50KB output",
            category = ToolCategory.PHOTO_FORM,
            icon = Icons.Outlined.FilterNone,
            route = "tool/sarkari_combiner",
            keywords = listOf("sarkari", "ssc", "upsc", "form", "signature", "photo", "combine", "merge", "20kb", "50kb"),
            badge = "CSC"
        ),
        ToolItem(
            id = "kb_resizer",
            title = "Exact KB Resizer",
            subtitle = "Compress image to 20KB, 50KB, 100KB",
            category = ToolCategory.PHOTO_FORM,
            icon = Icons.Outlined.PhotoSizeSelectLarge,
            route = "tool/kb_resizer",
            keywords = listOf("kb", "resize", "size", "compress", "target", "20kb", "50kb", "100kb", "form")
        ),

        // Category 3 — Complete iLovePDF Suite
        ToolItem(
            id = "pdf_unlock",
            title = "PDF Unlock",
            subtitle = "Remove e-Aadhaar & bank passwords",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.LockOpen,
            route = "tool/pdf_unlock",
            keywords = listOf("unlock", "password", "remove", "decrypt", "aadhaar", "bank", "pdf"),
            badge = "Hot"
        ),
        ToolItem(
            id = "pdf_lock",
            title = "Protect PDF",
            subtitle = "Encrypt & lock PDF with password",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.Lock,
            route = "tool/pdf_lock",
            keywords = listOf("lock", "protect", "password", "encrypt", "secure", "pdf")
        ),
        ToolItem(
            id = "pdf_merge",
            title = "Merge PDFs",
            subtitle = "Combine multiple PDFs into one file",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.CallMerge,
            route = "tool/pdf_merge",
            keywords = listOf("merge", "combine", "join", "pdf")
        ),
        ToolItem(
            id = "pdf_split",
            title = "Split / Extract Pages",
            subtitle = "Extract selected pages or ranges",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.CallSplit,
            route = "tool/pdf_split",
            keywords = listOf("split", "extract", "pages", "range", "pdf")
        ),
        ToolItem(
            id = "pdf_compress",
            title = "Compress PDF",
            subtitle = "Shrink PDF file size offline",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.Compress,
            route = "tool/pdf_compress",
            keywords = listOf("compress", "shrink", "reduce", "size", "pdf")
        ),
        ToolItem(
            id = "img_to_pdf",
            title = "Image to PDF",
            subtitle = "Convert gallery photos to A4 PDF",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.PictureAsPdf,
            route = "tool/img_to_pdf",
            keywords = listOf("image", "photo", "jpg", "png", "pdf", "convert")
        ),
        ToolItem(
            id = "pdf_to_img",
            title = "PDF to HD Images",
            subtitle = "Export PDF pages as crisp PNG/JPG",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.Image,
            route = "tool/pdf_to_img",
            keywords = listOf("pdf", "image", "png", "jpg", "export", "hd")
        ),
        ToolItem(
            id = "pdf_rotate",
            title = "Rotate & Reorder",
            subtitle = "Turn & rearrange PDF page order",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.RotateRight,
            route = "tool/pdf_rotate",
            keywords = listOf("rotate", "reorder", "order", "sort", "pages", "pdf")
        ),
        ToolItem(
            id = "pdf_watermark",
            title = "Watermark & Pages",
            subtitle = "Stamp text watermark & page numbers",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.TextFields,
            route = "tool/pdf_watermark",
            keywords = listOf("watermark", "page", "number", "stamp", "text", "pdf")
        ),
        ToolItem(
            id = "pdf_sign",
            title = "E-Signature on PDF",
            subtitle = "Draw signature & stamp onto PDF",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.Draw,
            route = "tool/pdf_sign",
            keywords = listOf("sign", "signature", "esign", "stamp", "draw", "pdf")
        ),
        ToolItem(
            id = "pdf_redact",
            title = "Redact / Mask PDF",
            subtitle = "Black out sensitive info like Aadhaar no.",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.Security,
            route = "tool/pdf_redact",
            keywords = listOf("redact", "mask", "hide", "aadhaar", "sensitive", "privacy", "pdf")
        ),
        ToolItem(
            id = "pdf_reader",
            title = "Fast PDF Reader",
            subtitle = "Open, zoom & inspect PDFs offline",
            category = ToolCategory.PDF_SUITE,
            icon = Icons.Outlined.MenuBook,
            route = "tool/pdf_reader",
            keywords = listOf("read", "view", "reader", "viewer", "open", "pdf")
        ),

        // Category 4 — Smart Image & Quick Utilities
        ToolItem(
            id = "img_converter",
            title = "Format Converter",
            subtitle = "Convert JPG, PNG & WebP offline",
            category = ToolCategory.UTILITIES,
            icon = Icons.Outlined.Transform,
            route = "tool/img_converter",
            keywords = listOf("convert", "jpg", "png", "webp", "format", "image")
        ),
        ToolItem(
            id = "exif_stripper",
            title = "EXIF Stripper",
            subtitle = "Remove GPS & camera metadata",
            category = ToolCategory.UTILITIES,
            icon = Icons.Outlined.LayersClear,
            route = "tool/exif_stripper",
            keywords = listOf("exif", "metadata", "gps", "location", "strip", "privacy", "remove")
        ),
        ToolItem(
            id = "batch_compress",
            title = "Batch Compressor",
            subtitle = "Compress multiple images at once",
            category = ToolCategory.UTILITIES,
            icon = Icons.Outlined.HideImage,
            route = "tool/batch_compress",
            keywords = listOf("batch", "bulk", "compress", "multiple", "images", "shrink")
        ),
        ToolItem(
            id = "crop_rotate",
            title = "Crop & Rotate",
            subtitle = "Quick preset aspect crop & 90° rotate",
            category = ToolCategory.UTILITIES,
            icon = Icons.Outlined.CropRotate,
            route = "tool/crop_rotate",
            keywords = listOf("crop", "rotate", "flip", "aspect", "image", "photo")
        ),
        ToolItem(
            id = "qr_generator",
            title = "QR & Barcode Maker",
            subtitle = "Create QR, Code128, EAN-13 offline",
            category = ToolCategory.UTILITIES,
            icon = Icons.Outlined.QrCode2,
            route = "tool/qr_generator",
            keywords = listOf("qr", "barcode", "code128", "ean", "generate", "upi")
        ),
        ToolItem(
            id = "qr_scanner",
            title = "Live QR Scanner",
            subtitle = "Instant camera scan via ML Kit",
            category = ToolCategory.UTILITIES,
            icon = Icons.Outlined.QrCodeScanner,
            route = "tool/qr_scanner",
            keywords = listOf("qr", "barcode", "scan", "scanner", "camera", "read")
        ),
        ToolItem(
            id = "receipt_maker",
            title = "Invoice / Receipt PDF",
            subtitle = "Build clean A4 bill & receipt PDFs",
            category = ToolCategory.UTILITIES,
            icon = Icons.Outlined.ReceiptLong,
            route = "tool/receipt_maker",
            keywords = listOf("invoice", "receipt", "bill", "gst", "maker", "pdf", "shop")
        )
    )

    // Extension point for future Phase 2 & 3 plugins (75+ Jellykit-style utility tools)
    private val extraRegisteredTools = mutableListOf<ToolItem>()

    fun registerPluginTools(tools: List<ToolItem>) {
        extraRegisteredTools.addAll(tools)
    }

    fun allTools(): List<ToolItem> = phase1Tools + extraRegisteredTools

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
        "id_card_a4",
        "passport_photo",
        "pdf_unlock",
        "img_to_pdf",
        "sarkari_combiner",
        "kb_resizer"
    )
}
