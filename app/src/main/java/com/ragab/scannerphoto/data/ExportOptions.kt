package com.ragab.scannerphoto.data

/** How hard the export squeezes each page. Lower means a smaller file and softer edges. */
enum class OutputQuality(val label: String, val jpeg: Int) {
    LOW("منخفض", 70),
    MEDIUM("متوسط", 86),
    HIGH("عالي", 95)
}

/** The paper the PDF is laid out on. FIT keeps each page's own shape. */
enum class PdfPageSize(val label: String) {
    A4("A4"),
    LETTER("Letter"),
    FIT("حسب الصورة")
}
