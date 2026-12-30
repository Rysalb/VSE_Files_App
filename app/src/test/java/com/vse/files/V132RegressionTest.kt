package com.vse.files

import com.vse.files.domain.DetectedFormat
import com.vse.files.domain.OutlineNodeSpec
import com.vse.files.domain.PdfOutlineRemapRules
import com.vse.files.parser.DocumentMeta
import com.vse.files.parser.MailMergeDataSet
import com.vse.files.parser.OoxmlParsers
import com.vse.files.parser.ParsedDocument
import com.vse.files.parser.TextRun
import com.vse.files.parser.WordBlock
import com.vse.files.parser.WordExtraMeta
import com.vse.files.parser.WordMailMergeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class V132RegressionTest {

    @Test
    fun mailMergeSingleDocxEmitsRealOoxmlPageBreakAndRoundTrips() {
        val template = listOf(
            WordBlock.Heading(1, listOf(TextRun("Letter for {{Name}}"))),
            WordBlock.Paragraph(listOf(TextRun("City: {{City}}")))
        )
        val ds = MailMergeDataSet(
            sourceName = "rows.csv",
            headers = listOf("Name", "City"),
            rows = listOf(
                mapOf("Name" to "Alya", "City" to "Bandung"),
                mapOf("Name" to "Raka", "City" to "Surabaya")
            )
        )
        val docxBytes = WordMailMergeEngine.mergeToSingleDocx(template, WordExtraMeta(), ds)
        val zip = OoxmlParsers.readSafeZip(ByteArrayInputStream(docxBytes)).getOrThrow()
        val docXml = zip.entries["word/document.xml"]!!.decodeToString()
        assertTrue(docXml.contains("<w:br w:type=\"page\"/>"))

        val parsed = OoxmlParsers.parseDocx(
            DocumentMeta("merged.docx", DetectedFormat.DOCX, docxBytes.size.toLong()),
            zip
        ) as ParsedDocument.WordDoc
        val breaks = parsed.blocks.filterIsInstance<WordBlock.Paragraph>().count { it.pageBreakBefore }
        assertEquals(1, breaks)
        val headings = parsed.blocks.filterIsInstance<WordBlock.Heading>().map { it.runs.joinToString("") { r -> r.text } }
        assertEquals(listOf("Letter for Alya", "Letter for Raka"), headings)
    }

    @Test
    fun outlineRemapPreservesValidHierarchyDropsOobAndCapsDepth() {
        val deep = OutlineNodeSpec(
            title = "L1",
            pageIndex = 0,
            children = listOf(
                OutlineNodeSpec(
                    title = "L2",
                    pageIndex = 1,
                    children = listOf(
                        OutlineNodeSpec("L3", pageIndex = 2, children = listOf(OutlineNodeSpec("L4", pageIndex = 2)))
                    )
                ),
                OutlineNodeSpec("OOB", pageIndex = 9),
                OutlineNodeSpec("   ", pageIndex = 0)
            )
        )
        val cleaned = PdfOutlineRemapRules.sanitizeOutlineTree(listOf(deep), totalPages = 3, maxDepth = 2, maxNodes = 10)
        assertEquals(1, cleaned.size)
        assertEquals(1, cleaned[0].children.size)
        assertEquals("L2", cleaned[0].children[0].title)
        assertTrue(cleaned[0].children[0].children.isEmpty())
        assertEquals(2, PdfOutlineRemapRules.countNodes(cleaned))
    }
}
