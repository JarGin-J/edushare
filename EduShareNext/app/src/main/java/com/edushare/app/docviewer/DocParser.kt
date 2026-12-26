package com.edushare.app.docviewer

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

/**
 * 文档解析器：把后端返回的字节内容转成可内嵌展示的形式。
 * - PDF：用系统 PdfRenderer 逐页渲染为 Bitmap（限制页数防 OOM）
 * - 图片：原样写缓存文件，交给 Coil 显示
 * - docx/pptx：用标准库解包 OOXML，提取 <w:t>/<a:t> 文本节点
 * - txt/md：直接 UTF-8 解码
 */
object DocParser {

    data class ParsedDoc(
        val kind: Kind,
        val text: String? = null,
        val imageFile: File? = null,
        val pdfPages: List<Bitmap> = emptyList(),
        val pageCount: Int = 0
    )

    enum class Kind { PDF, IMAGE, TEXT, UNSUPPORTED }

    private const val MAX_PDF_PAGES = 30

    fun parse(bytes: ByteArray, name: String, cacheDir: File): ParsedDoc {
        val lower = name.lowercase()
        return when {
            lower.endsWith(".pdf") -> parsePdf(bytes, cacheDir)
            lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
                lower.endsWith(".gif") || lower.endsWith(".webp") -> {
                val file = File(cacheDir, "preview_${System.currentTimeMillis()}.${lower.substringAfterLast('.')}")
                FileOutputStream(file).use { it.write(bytes) }
                ParsedDoc(Kind.IMAGE, imageFile = file)
            }
            lower.endsWith(".docx") -> ParsedDoc(Kind.TEXT, text = extractDocx(bytes))
            lower.endsWith(".pptx") -> ParsedDoc(Kind.TEXT, text = extractPptx(bytes))
            lower.endsWith(".txt") || lower.endsWith(".md") || lower.endsWith(".csv") ||
                lower.endsWith(".json") || lower.endsWith(".java") || lower.endsWith(".kt") ->
                ParsedDoc(Kind.TEXT, text = bytes.toString(Charsets.UTF_8))
            else -> ParsedDoc(Kind.UNSUPPORTED, text = "暂不支持直接预览该文件类型（${lower.substringAfterLast('.')}），请下载后用其他应用打开。")
        }
    }

    private fun parsePdf(bytes: ByteArray, cacheDir: File): ParsedDoc {
        val file = File(cacheDir, "preview_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { it.write(bytes) }
        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        return try {
            val renderer = PdfRenderer(pfd)
            val pages = mutableListOf<Bitmap>()
            val count = renderer.pageCount
            val limit = minOf(count, MAX_PDF_PAGES)
            for (i in 0 until limit) {
                val page = renderer.openPage(i)
                // 以 1200px 宽为基准等比缩放，兼顾清晰度与内存
                val scale = 1200f / page.width
                val w = (page.width * scale).toInt()
                val h = (page.height * scale).toInt()
                val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(android.graphics.Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                pages.add(bitmap)
                page.close()
            }
            renderer.close()
            ParsedDoc(Kind.PDF, pdfPages = pages, pageCount = count)
        } catch (e: Exception) {
            ParsedDoc(Kind.UNSUPPORTED, text = "PDF 解析失败：${e.message}")
        } finally {
            try { pfd.close() } catch (_: Exception) {}
        }
    }

    /** 解包 docx，提取 word/document.xml 中的 <w:t> 文本，段落间换行。 */
    private fun extractDocx(bytes: ByteArray): String {
        val sb = StringBuilder()
        zipText(bytes) { entry, content ->
            if (entry == "word/document.xml") {
                // 段落标签转换行
                val withBreaks = content.replace("</w:p>", "\n")
                appendXmlText(withBreaks, "w:t", sb)
            }
        }
        return sb.toString().ifBlank { "（文档无可提取文本）" }
    }

    /** 解包 pptx，按幻灯片顺序提取 ppt/slides/slideN.xml 中的 <a:t> 文本。 */
    private fun extractPptx(bytes: ByteArray): String {
        val slideTexts = mutableListOf<Pair<Int, String>>()
        zipText(bytes) { entry, content ->
            val m = Regex("ppt/slides/slide(\\d+)\\.xml").matchEntire(entry)
            if (m != null) {
                val idx = m.groupValues[1].toIntOrNull() ?: 0
                val sb = StringBuilder()
                appendXmlText(content.replace("</a:p>", "\n"), "a:t", sb)
                slideTexts.add(idx to sb.toString())
            }
        }
        val result = StringBuilder()
        slideTexts.sortedBy { it.first }.forEachIndexed { i, (_, text) ->
            if (i > 0) result.append("\n——— 第${i + 1}页 ———\n")
            result.append(text)
        }
        return result.toString().ifBlank { "（演示文稿无可提取文本）" }
    }

    /** 遍历 zip 内每个文本条目，回调 条目名 + UTF-8 内容。 */
    private inline fun zipText(bytes: ByteArray, crossinline onEntry: (String, String) -> Unit) {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name.endsWith(".xml")) {
                    val buf = zis.readBytes()
                    onEntry(entry.name, String(buf, Charsets.UTF_8))
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }

    /** 提取 XML 中指定标签的文本并做基本实体转义还原。 */
    private fun appendXmlText(xml: String, tag: String, out: StringBuilder) {
        val regex = Regex("<$tag(?:\\s[^>]*)?>(.*?)</$tag>", RegexOption.DOT_MATCHES_ALL)
        regex.findAll(xml).forEach { match ->
            val value = match.groupValues[1]
                .replace("&lt;", "<").replace("&gt;", ">")
                .replace("&amp;", "&").replace("&quot;", "\"").replace("&apos;", "'")
            out.append(value)
        }
    }
}
