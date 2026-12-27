package com.docusnap.studio.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * 95 verified offline bundled utility tools across Phases 2, 3, and 4.
 * Combined with the 30 native Phase 1 tools -> 125+ total offline tools!
 */
object HybridToolsData {

    private fun hybrid(
        slug: String,
        title: String,
        subtitle: String,
        category: ToolCategory,
        icon: ImageVector,
        phase: ToolPhase,
        color: Color,
        vararg kw: String
    ) = ToolItem(
        id = "h_$slug",
        title = title,
        subtitle = subtitle,
        category = category,
        icon = icon,
        route = "hybrid/$slug",
        phase = phase,
        keywords = kw.toList() + slug.split("-"),
        iconColor = color
    )

    val phase2Tools: List<ToolItem> = listOf(
        // Finance, Calculators & Converters (30)
        hybrid("age-calculator", "Age Calculator", "Exact years, months & days", ToolCategory.UTILITIES, Icons.Outlined.Calculate, ToolPhase.PHASE_2, Color(0xFF0284C7), "dob", "birthday"),
        hybrid("amount-in-words", "Amount in Words", "Convert numbers to currency text", ToolCategory.UTILITIES, Icons.Outlined.TextFields, ToolPhase.PHASE_2, Color(0xFF0D9488), "cheque", "rupees"),
        hybrid("emi-calculator", "EMI Calculator", "Monthly loan EMI & schedule", ToolCategory.UTILITIES, Icons.Outlined.Calculate, ToolPhase.PHASE_2, Color(0xFF2B3481), "loan", "bank"),
        hybrid("sip-calculator", "SIP Calculator", "Mutual fund wealth estimate", ToolCategory.UTILITIES, Icons.Outlined.Calculate, ToolPhase.PHASE_2, Color(0xFF10B981), "investment", "returns"),
        hybrid("compound-interest", "Compound Interest", "Growth & interest projection", ToolCategory.UTILITIES, Icons.Outlined.Calculate, ToolPhase.PHASE_2, Color(0xFF059669), "finance"),
        hybrid("simple-interest", "Simple Interest", "Quick principal & rate calc", ToolCategory.UTILITIES, Icons.Outlined.Calculate, ToolPhase.PHASE_2, Color(0xFF16A34A), "finance"),
        hybrid("loan-calculator", "Loan Calculator", "Total interest & repayment", ToolCategory.UTILITIES, Icons.Outlined.Calculate, ToolPhase.PHASE_2, Color(0xFF2563EB), "emi"),
        hybrid("mortgage-calculator", "Mortgage Calc", "Home loan monthly planner", ToolCategory.UTILITIES, Icons.Outlined.Calculate, ToolPhase.PHASE_2, Color(0xFF4F46E5), "home"),
        hybrid("percentage-calculator", "Percentage Calc", "Percent increase, off & ratio", ToolCategory.UTILITIES, Icons.Outlined.Calculate, ToolPhase.PHASE_2, Color(0xFF7C3AED), "math"),
        hybrid("discount-calculator", "Discount Calc", "Sale price & savings finder", ToolCategory.UTILITIES, Icons.Outlined.Calculate, ToolPhase.PHASE_2, Color(0xFF9333EA), "sale"),
        hybrid("salary-calculator", "Salary Calculator", "Hourly to annual pay breakdown", ToolCategory.UTILITIES, Icons.Outlined.Calculate, ToolPhase.PHASE_2, Color(0xFF0891B2), "pay"),
        hybrid("unit-price", "Unit Price Calc", "Compare price per kg/liter", ToolCategory.UTILITIES, Icons.Outlined.Calculate, ToolPhase.PHASE_2, Color(0xFF0E7490), "shop"),
        hybrid("tip-calculator", "Tip & Split Bill", "Split restaurant bills evenly", ToolCategory.UTILITIES, Icons.Outlined.Calculate, ToolPhase.PHASE_2, Color(0xFFEA580C), "bill"),
        hybrid("bmi-calculator", "BMI Calculator", "Body mass index & category", ToolCategory.UTILITIES, Icons.Outlined.Calculate, ToolPhase.PHASE_2, Color(0xFFF43F5E), "health"),
        hybrid("average-calculator", "Average Calc", "Mean, median, mode & sum", ToolCategory.UTILITIES, Icons.Outlined.Calculate, ToolPhase.PHASE_2, Color(0xFF6366F1), "stats"),
        hybrid("ratio-calculator", "Ratio Calculator", "Simplify & scale ratios", ToolCategory.UTILITIES, Icons.Outlined.Calculate, ToolPhase.PHASE_2, Color(0xFF3B49DF), "aspect"),
        hybrid("scientific-calculator", "Scientific Calc", "Trig, log, power & roots", ToolCategory.UTILITIES, Icons.Outlined.Calculate, ToolPhase.PHASE_2, Color(0xFF334155), "math"),
        hybrid("fuel-cost-calculator", "Fuel Cost Calc", "Trip distance & petrol cost", ToolCategory.UTILITIES, Icons.Outlined.Calculate, ToolPhase.PHASE_2, Color(0xFFD97706), "mileage"),
        hybrid("unit-converter", "Unit Converter", "All-in-one metric/imperial", ToolCategory.UTILITIES, Icons.Outlined.SwapHoriz, ToolPhase.PHASE_2, Color(0xFF06B6D4), "convert"),
        hybrid("length-converter", "Length Converter", "mm, cm, m, km, inch & ft", ToolCategory.UTILITIES, Icons.Outlined.SwapHoriz, ToolPhase.PHASE_2, Color(0xFF0284C7), "distance"),
        hybrid("weight-converter", "Weight Converter", "mg, g, kg, lb & oz", ToolCategory.UTILITIES, Icons.Outlined.SwapHoriz, ToolPhase.PHASE_2, Color(0xFF0D9488), "mass"),
        hybrid("area-converter", "Area Converter", "sq ft, sq m, acre & hectare", ToolCategory.UTILITIES, Icons.Outlined.SwapHoriz, ToolPhase.PHASE_2, Color(0xFF059669), "land"),
        hybrid("temperature-converter", "Temp Converter", "Celsius, Fahrenheit & Kelvin", ToolCategory.UTILITIES, Icons.Outlined.SwapHoriz, ToolPhase.PHASE_2, Color(0xFFDC2626), "weather"),
        hybrid("speed-converter", "Speed Converter", "km/h, mph & m/s", ToolCategory.UTILITIES, Icons.Outlined.SwapHoriz, ToolPhase.PHASE_2, Color(0xFF7C3AED), "velocity"),
        hybrid("date-difference", "Date Difference", "Days between two dates", ToolCategory.UTILITIES, Icons.Outlined.Timer, ToolPhase.PHASE_2, Color(0xFF2563EB), "calendar"),
        hybrid("add-days", "Add / Subtract Days", "Find future or past dates", ToolCategory.UTILITIES, Icons.Outlined.Timer, ToolPhase.PHASE_2, Color(0xFF4F46E5), "calendar"),
        hybrid("countdown-timer", "Countdown Timer", "Set offline task timers", ToolCategory.UTILITIES, Icons.Outlined.Timer, ToolPhase.PHASE_2, Color(0xFFF59E0B), "alarm"),
        hybrid("pomodoro-timer", "Pomodoro Timer", "25/5 focus study timer", ToolCategory.UTILITIES, Icons.Outlined.Timer, ToolPhase.PHASE_2, Color(0xFFEF4444), "study"),
        hybrid("stopwatch", "Stopwatch", "Lap stopwatch with splits", ToolCategory.UTILITIES, Icons.Outlined.Timer, ToolPhase.PHASE_2, Color(0xFF10B981), "time"),
        hybrid("profit-margin", "Profit Margin", "Margin, markup & cost calc", ToolCategory.UTILITIES, Icons.Outlined.ReceiptLong, ToolPhase.PHASE_2, Color(0xFF15803D), "business")
    )

    val phase3Tools: List<ToolItem> = listOf(
        // PDF, Image Converters, Business & ZIP/Files (30)
        hybrid("pdf-to-text", "PDF to Text", "Extract selectable text from PDF", ToolCategory.PDF_SUITE, Icons.Outlined.PictureAsPdf, ToolPhase.PHASE_3, Color(0xFFD97706), "extract"),
        hybrid("pdf-flatten", "Flatten PDF", "Lock forms & annotations", ToolCategory.PDF_SUITE, Icons.Outlined.PictureAsPdf, ToolPhase.PHASE_3, Color(0xFFEA580C), "lock"),
        hybrid("pdf-crop", "Crop PDF Margins", "Trim extra white PDF borders", ToolCategory.PDF_SUITE, Icons.Outlined.PictureAsPdf, ToolPhase.PHASE_3, Color(0xFFDC2626), "trim"),
        hybrid("pdf-header-footer", "PDF Header & Footer", "Stamp custom headers & footers", ToolCategory.PDF_SUITE, Icons.Outlined.PictureAsPdf, ToolPhase.PHASE_3, Color(0xFFB45309), "label"),
        hybrid("markdown-to-pdf", "Markdown to PDF", "Export formatted MD to PDF", ToolCategory.PDF_SUITE, Icons.Outlined.PictureAsPdf, ToolPhase.PHASE_3, Color(0xFF475569), "md"),
        hybrid("html-to-pdf", "HTML to PDF", "Render HTML pages to PDF", ToolCategory.PDF_SUITE, Icons.Outlined.PictureAsPdf, ToolPhase.PHASE_3, Color(0xFF2B3481), "web"),
        hybrid("text-to-pdf", "Text to PDF", "Convert plain notes to A4 PDF", ToolCategory.PDF_SUITE, Icons.Outlined.PictureAsPdf, ToolPhase.PHASE_3, Color(0xFF0284C7), "txt"),
        hybrid("pdf-color-space", "PDF Color Mode", "Convert PDF color / gray", ToolCategory.PDF_SUITE, Icons.Outlined.PictureAsPdf, ToolPhase.PHASE_3, Color(0xFF64748B), "bw"),
        hybrid("avif-to-jpg", "AVIF to JPG", "Convert AVIF images to JPG", ToolCategory.UTILITIES, Icons.Outlined.Image, ToolPhase.PHASE_3, Color(0xFF9333EA), "format"),
        hybrid("avif-to-png", "AVIF to PNG", "Convert AVIF images to PNG", ToolCategory.UTILITIES, Icons.Outlined.Image, ToolPhase.PHASE_3, Color(0xFF7C3AED), "format"),
        hybrid("webp-to-jpg", "WebP to JPG", "Convert WebP photos to JPG", ToolCategory.UTILITIES, Icons.Outlined.Image, ToolPhase.PHASE_3, Color(0xFF6366F1), "format"),
        hybrid("webp-to-png", "WebP to PNG", "Convert WebP images to PNG", ToolCategory.UTILITIES, Icons.Outlined.Image, ToolPhase.PHASE_3, Color(0xFF4F46E5), "format"),
        hybrid("png-to-jpg", "PNG to JPG", "Convert PNG to lighter JPG", ToolCategory.UTILITIES, Icons.Outlined.Image, ToolPhase.PHASE_3, Color(0xFF2563EB), "format"),
        hybrid("jpg-to-png", "JPG to PNG", "Convert JPG to lossless PNG", ToolCategory.UTILITIES, Icons.Outlined.Image, ToolPhase.PHASE_3, Color(0xFF0284C7), "format"),
        hybrid("svg-to-png", "SVG to PNG", "Render vector SVG as HD PNG", ToolCategory.UTILITIES, Icons.Outlined.Image, ToolPhase.PHASE_3, Color(0xFF06B6D4), "vector"),
        hybrid("add-text-to-image", "Add Text to Photo", "Stamp styled text on images", ToolCategory.UTILITIES, Icons.Outlined.Image, ToolPhase.PHASE_3, Color(0xFFEC4899), "caption"),
        hybrid("add-caption", "Photo Caption", "Add clean caption bar to photo", ToolCategory.UTILITIES, Icons.Outlined.Image, ToolPhase.PHASE_3, Color(0xFFF43F5E), "meme"),
        hybrid("meme-generator", "Meme Maker", "Top/bottom text meme studio", ToolCategory.UTILITIES, Icons.Outlined.Image, ToolPhase.PHASE_3, Color(0xFFE11D48), "funny"),
        hybrid("blur-image", "Blur Image", "Hide faces or private spots", ToolCategory.UTILITIES, Icons.Outlined.Image, ToolPhase.PHASE_3, Color(0xFF334155), "privacy"),
        hybrid("grayscale-image", "Grayscale Photo", "Clean B&W monochrome filter", ToolCategory.UTILITIES, Icons.Outlined.Image, ToolPhase.PHASE_3, Color(0xFF475569), "bw"),
        hybrid("invert-image", "Invert Colors", "Create negative image effect", ToolCategory.UTILITIES, Icons.Outlined.Image, ToolPhase.PHASE_3, Color(0xFF52525B), "negative"),
        hybrid("image-watermark", "Image Watermark", "Add logo/text mark to photo", ToolCategory.UTILITIES, Icons.Outlined.Image, ToolPhase.PHASE_3, Color(0xFF0D9488), "stamp"),
        hybrid("image-to-base64", "Image to Base64", "Encode photo as data URI", ToolCategory.UTILITIES, Icons.Outlined.Code, ToolPhase.PHASE_3, Color(0xFF7E22CE), "dev"),
        hybrid("image-metadata", "Image Info Viewer", "Inspect dimensions & EXIF", ToolCategory.UTILITIES, Icons.Outlined.Image, ToolPhase.PHASE_3, Color(0xFF0891B2), "exif"),
        hybrid("zip-create", "ZIP Archive Maker", "Bundle multiple files to ZIP", ToolCategory.UTILITIES, Icons.Outlined.Archive, ToolPhase.PHASE_3, Color(0xFFCA8A04), "compress"),
        hybrid("zip-browser", "ZIP Extractor", "Browse & unzip files offline", ToolCategory.UTILITIES, Icons.Outlined.Archive, ToolPhase.PHASE_3, Color(0xFFB45309), "unzip"),
        hybrid("proforma-invoice", "Proforma Invoice", "Draft business proforma bills", ToolCategory.UTILITIES, Icons.Outlined.ReceiptLong, ToolPhase.PHASE_3, Color(0xFF15803D), "gst"),
        hybrid("purchase-order", "Purchase Order", "Create clean supplier POs", ToolCategory.UTILITIES, Icons.Outlined.ReceiptLong, ToolPhase.PHASE_3, Color(0xFF166534), "business"),
        hybrid("quote-generator", "Quotation Maker", "Send clean price quotes", ToolCategory.UTILITIES, Icons.Outlined.ReceiptLong, ToolPhase.PHASE_3, Color(0xFF0F766E), "estimate"),
        hybrid("expense-report", "Expense Report", "Track & export expense sheets", ToolCategory.UTILITIES, Icons.Outlined.ReceiptLong, ToolPhase.PHASE_3, Color(0xFF047857), "finance")
    )

    val phase4Tools: List<ToolItem> = listOf(
        // Text, Security, Data, Developer & Design (35)
        hybrid("word-counter", "Word Counter", "Words, chars & reading time", ToolCategory.UTILITIES, Icons.Outlined.Description, ToolPhase.PHASE_4, Color(0xFF2563EB), "count"),
        hybrid("case-converter", "Case Converter", "UPPER, lower & Title Case", ToolCategory.UTILITIES, Icons.Outlined.TextFields, ToolPhase.PHASE_4, Color(0xFF4F46E5), "text"),
        hybrid("remove-duplicate-lines", "Remove Duplicates", "Deduplicate pasted text lists", ToolCategory.UTILITIES, Icons.Outlined.Description, ToolPhase.PHASE_4, Color(0xFF6366F1), "clean"),
        hybrid("sort-lines", "Sort Text Lines", "A-Z, Z-A & numeric line sort", ToolCategory.UTILITIES, Icons.Outlined.Description, ToolPhase.PHASE_4, Color(0xFF7C3AED), "order"),
        hybrid("text-diff", "Text Diff Checker", "Compare two texts side by side", ToolCategory.UTILITIES, Icons.Outlined.Description, ToolPhase.PHASE_4, Color(0xFF9333EA), "compare"),
        hybrid("find-replace", "Find & Replace", "Bulk text search and replace", ToolCategory.UTILITIES, Icons.Outlined.Description, ToolPhase.PHASE_4, Color(0xFFA855F7), "edit"),
        hybrid("lorem-ipsum", "Lorem Ipsum", "Generate placeholder paragraphs", ToolCategory.UTILITIES, Icons.Outlined.Description, ToolPhase.PHASE_4, Color(0xFF64748B), "dummy"),
        hybrid("markdown-editor", "Markdown Editor", "Live preview MD notes editor", ToolCategory.UTILITIES, Icons.Outlined.Description, ToolPhase.PHASE_4, Color(0xFF334155), "md"),
        hybrid("password-generator", "Password Generator", "Strong random passwords", ToolCategory.UTILITIES, Icons.Outlined.Security, ToolPhase.PHASE_4, Color(0xFF10B981), "secure"),
        hybrid("encrypt-file", "Encrypt File (AES)", "AES-256 local file encryption", ToolCategory.UTILITIES, Icons.Outlined.Lock, ToolPhase.PHASE_4, Color(0xFF059669), "security"),
        hybrid("decrypt-file", "Decrypt File (AES)", "Unlock AES-256 encrypted file", ToolCategory.UTILITIES, Icons.Outlined.Lock, ToolPhase.PHASE_4, Color(0xFF0D9488), "security"),
        hybrid("encrypt-text", "Encrypt Text", "Lock secret messages offline", ToolCategory.UTILITIES, Icons.Outlined.Security, ToolPhase.PHASE_4, Color(0xFF047857), "aes"),
        hybrid("decrypt-text", "Decrypt Text", "Decode locked secret text", ToolCategory.UTILITIES, Icons.Outlined.Security, ToolPhase.PHASE_4, Color(0xFF0F766E), "aes"),
        hybrid("hash-generator", "Hash Generator", "SHA-256, SHA-512 & MD5", ToolCategory.UTILITIES, Icons.Outlined.Security, ToolPhase.PHASE_4, Color(0xFF1E293B), "checksum"),
        hybrid("file-hash", "File Checksum", "Verify file integrity offline", ToolCategory.UTILITIES, Icons.Outlined.Security, ToolPhase.PHASE_4, Color(0xFF475569), "sha256"),
        hybrid("totp-generator", "2FA TOTP Generator", "Offline authenticator codes", ToolCategory.UTILITIES, Icons.Outlined.Security, ToolPhase.PHASE_4, Color(0xFF2B3481), "otp"),
        hybrid("uuid-generator", "UUID Generator", "Bulk v4 unique IDs", ToolCategory.UTILITIES, Icons.Outlined.Code, ToolPhase.PHASE_4, Color(0xFF0284C7), "guid"),
        hybrid("base64", "Base64 Encode", "Convert text to/from Base64", ToolCategory.UTILITIES, Icons.Outlined.Code, ToolPhase.PHASE_4, Color(0xFF0891B2), "encode"),
        hybrid("base64-decode", "Base64 Decoder", "Decode Base64 strings safely", ToolCategory.UTILITIES, Icons.Outlined.Code, ToolPhase.PHASE_4, Color(0xFF06B6D4), "decode"),
        hybrid("url-encoder", "URL Encoder", "Encode/decode query strings", ToolCategory.UTILITIES, Icons.Outlined.Code, ToolPhase.PHASE_4, Color(0xFF2563EB), "link"),
        hybrid("jwt-decoder", "JWT Decoder", "Inspect token header & payload", ToolCategory.UTILITIES, Icons.Outlined.Code, ToolPhase.PHASE_4, Color(0xFF7C3AED), "token"),
        hybrid("json-formatter", "JSON Formatter", "Beautify & minify JSON", ToolCategory.UTILITIES, Icons.Outlined.Code, ToolPhase.PHASE_4, Color(0xFFF59E0B), "format"),
        hybrid("json-validator", "JSON Validator", "Check JSON syntax & errors", ToolCategory.UTILITIES, Icons.Outlined.Code, ToolPhase.PHASE_4, Color(0xFFD97706), "lint"),
        hybrid("json-to-csv", "JSON to CSV", "Export JSON arrays to CSV", ToolCategory.UTILITIES, Icons.Outlined.SwapHoriz, ToolPhase.PHASE_4, Color(0xFFEA580C), "data"),
        hybrid("csv-to-json", "CSV to JSON", "Convert spreadsheets to JSON", ToolCategory.UTILITIES, Icons.Outlined.SwapHoriz, ToolPhase.PHASE_4, Color(0xFFDC2626), "data"),
        hybrid("xml-formatter", "XML Formatter", "Format & validate XML data", ToolCategory.UTILITIES, Icons.Outlined.Code, ToolPhase.PHASE_4, Color(0xFF0D9488), "xml"),
        hybrid("sql-formatter", "SQL Formatter", "Clean & indent SQL queries", ToolCategory.UTILITIES, Icons.Outlined.Code, ToolPhase.PHASE_4, Color(0xFF3B49DF), "db"),
        hybrid("regex-tester", "Regex Tester", "Test patterns with live match", ToolCategory.UTILITIES, Icons.Outlined.Code, ToolPhase.PHASE_4, Color(0xFF9333EA), "pattern"),
        hybrid("color-tools", "Color Converter", "Hex, RGB, HSL & CMYK", ToolCategory.UTILITIES, Icons.Outlined.ColorLens, ToolPhase.PHASE_4, Color(0xFFEC4899), "palette"),
        hybrid("color-extractor", "Color Extractor", "Pull palette from any photo", ToolCategory.UTILITIES, Icons.Outlined.ColorLens, ToolPhase.PHASE_4, Color(0xFFF43F5E), "eyedropper"),
        hybrid("gradient-generator", "CSS Gradient Maker", "Build smooth linear gradients", ToolCategory.UTILITIES, Icons.Outlined.ColorLens, ToolPhase.PHASE_4, Color(0xFF8B5CF6), "design"),
        hybrid("contrast-checker", "Contrast Checker", "WCAG AA/AAA readability", ToolCategory.UTILITIES, Icons.Outlined.ColorLens, ToolPhase.PHASE_4, Color(0xFF10B981), "accessibility"),
        hybrid("wifi-qr", "Wi-Fi QR Code", "Share Wi-Fi via scannable QR", ToolCategory.UTILITIES, Icons.Outlined.QrCode2, ToolPhase.PHASE_4, Color(0xFF06B6D4), "network"),
        hybrid("vcard-qr", "Contact vCard QR", "Save contact card via QR", ToolCategory.UTILITIES, Icons.Outlined.QrCode2, ToolPhase.PHASE_4, Color(0xFF2B3481), "card"),
        hybrid("roi-calculator", "ROI Calculator", "Return on investment %", ToolCategory.UTILITIES, Icons.Outlined.Calculate, ToolPhase.PHASE_4, Color(0xFF15803D), "profit"),
        hybrid("break-even-calculator", "Break-Even Calc", "Units & revenue break-even", ToolCategory.UTILITIES, Icons.Outlined.Calculate, ToolPhase.PHASE_4, Color(0xFF0F766E), "business", "profit")
    )

    val allHybridTools: List<ToolItem> = phase2Tools + phase3Tools + phase4Tools
}
