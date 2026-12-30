package com.vse.files

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Generates authentic binary fixtures (PDF, DOCX, XLSX, PPTX, CSV, MD, RTF, ZIP, PNG, BIN,
 * plus planted defective inputs) without external libraries.
 */
object FixtureFactory {

    fun buildValidPng(width: Int = 16, height: Int = 16): ByteArray {
        val baos = ByteArrayOutputStream()
        // PNG signature
        baos.write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
        fun writeChunk(type: String, data: ByteArray) {
            val len = byteArrayOf(
                ((data.size shr 24) and 0xFF).toByte(),
                ((data.size shr 16) and 0xFF).toByte(),
                ((data.size shr 8) and 0xFF).toByte(),
                (data.size and 0xFF).toByte()
            )
            val typeBytes = type.toByteArray(Charsets.US_ASCII)
            val crc = CRC32().apply {
                update(typeBytes)
                update(data)
            }.value.toInt()
            val crcBytes = byteArrayOf(
                ((crc shr 24) and 0xFF).toByte(),
                ((crc shr 16) and 0xFF).toByte(),
                ((crc shr 8) and 0xFF).toByte(),
                (crc and 0xFF).toByte()
            )
            baos.write(len)
            baos.write(typeBytes)
            baos.write(data)
            baos.write(crcBytes)
        }

        // IHDR
        val ihdr = byteArrayOf(
            ((width shr 24) and 0xFF).toByte(), ((width shr 16) and 0xFF).toByte(),
            ((width shr 8) and 0xFF).toByte(), (width and 0xFF).toByte(),
            ((height shr 24) and 0xFF).toByte(), ((height shr 16) and 0xFF).toByte(),
            ((height shr 8) and 0xFF).toByte(), (height and 0xFF).toByte(),
            8, 2, 0, 0, 0 // 8-bit RGB
        )
        writeChunk("IHDR", ihdr)

        // IDAT raw scanlines (filter 0 + RGB pixels)
        val raw = ByteArrayOutputStream()
        for (y in 0 until height) {
            raw.write(0)
            for (x in 0 until width) {
                raw.write(if ((x + y) % 4 == 0) 184 else 245) // subtle vermilion/paper check
                raw.write(if ((x + y) % 4 == 0) 50 else 240)
                raw.write(if ((x + y) % 4 == 0) 34 else 232)
            }
        }
        val rawBytes = raw.toByteArray()
        val deflater = Deflater()
        deflater.setInput(rawBytes)
        deflater.finish()
        val compressed = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (!deflater.finished()) {
            val n = deflater.deflate(buf)
            compressed.write(buf, 0, n)
        }
        deflater.end()
        writeChunk("IDAT", compressed.toByteArray())
        writeChunk("IEND", ByteArray(0))
        return baos.toByteArray()
    }

    fun buildValidPdf(pages: Int = 2): ByteArray {
        val sb = StringBuilder()
        val offsets = ArrayList<Int>()
        fun addObj(id: Int, body: String) {
            offsets.add(sb.length)
            sb.append("$id 0 obj\n$body\nendobj\n")
        }

        sb.append("%PDF-1.4\n")
        val kidsRefs = (1..pages).joinToString(" ") { "${2 + it * 2 - 1} 0 R" }
        addObj(1, "<< /Type /Catalog /Pages 2 0 R >>")
        addObj(2, "<< /Type /Pages /Count $pages /Kids [$kidsRefs] >>")

        val fontObjId = 3 + pages * 2
        for (p in 1..pages) {
            val pageObjId = 2 + p * 2 - 1
            val contentObjId = pageObjId + 1
            addObj(
                pageObjId,
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents $contentObjId 0 R /Resources << /Font << /F1 $fontObjId 0 R >> >> >>"
            )
            val streamText = "BT /F1 18 Tf 72 720 Td (VSE Files Report - Page $p of $pages) Tj 0 -32 Td /F1 12 Tf (Verified PDF structure rendered natively on Android.) Tj ET"
            addObj(contentObjId, "<< /Length ${streamText.length} >>\nstream\n$streamText\nendstream")
        }
        addObj(fontObjId, "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>")

        val xrefStart = sb.length
        sb.append("xref\n0 ${offsets.size + 1}\n")
        sb.append("0000000000 65535 f \n")
        for (off in offsets) {
            sb.append(String.format("%010d 00000 n \n", off))
        }
        sb.append("trailer\n<< /Size ${offsets.size + 1} /Root 1 0 R >>\nstartxref\n$xrefStart\n%%EOF\n")
        return sb.toString().toByteArray(Charsets.US_ASCII)
    }

    fun buildValidDocx(): ByteArray {
        val png = buildValidPng(24, 24)
        return zipOf(
            "[Content_Types].xml" to """<?xml version="1.0" encoding="UTF-8"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="xml" ContentType="application/xml"/><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="png" ContentType="image/png"/></Types>""".toByteArray(),
            "_rels/.rels" to """<?xml version="1.0" encoding="UTF-8"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/></Relationships>""".toByteArray(),
            "word/_rels/document.xml.rels" to """<?xml version="1.0" encoding="UTF-8"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rImg1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/logo.png"/></Relationships>""".toByteArray(),
            "word/media/logo.png" to png,
            "word/document.xml" to """<?xml version="1.0" encoding="UTF-8"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
  <w:body>
    <w:p><w:pPr><w:pStyle w:val="Heading1"/></w:pPr><w:r><w:t>Architecture Proposal</w:t></w:r></w:p>
    <w:p><w:r><w:t>This </w:t></w:r><w:r><w:rPr><w:b/></w:rPr><w:t>lightweight</w:t></w:r><w:r><w:t> document uses </w:t></w:r><w:r><w:rPr><w:i/></w:rPr><w:t>pure Kotlin</w:t></w:r><w:r><w:t> parsing.</w:t></w:r></w:p>
    <w:p><w:pPr><w:numPr><w:ilvl w:val="0"/><w:numId w:val="1"/></w:numPr></w:pPr><w:r><w:t>Offline PDF &amp; Office viewing</w:t></w:r></w:p>
    <w:p><w:pPr><w:numPr><w:ilvl w:val="0"/><w:numId w:val="1"/></w:numPr></w:pPr><w:r><w:t>4-corner perspective crop</w:t></w:r></w:p>
    <w:p><w:r><w:drawing><a:blip r:embed="rImg1"/></w:drawing></w:r></w:p>
    <w:tbl>
      <w:tr><w:tc><w:p><w:r><w:t>Format</w:t></w:r></w:p></w:tc><w:tc><w:p><w:r><w:t>Engine</w:t></w:r></w:p></w:tc><w:tc><w:p><w:r><w:t>Status</w:t></w:r></w:p></w:tc></w:tr>
      <w:tr><w:tc><w:p><w:r><w:t>DOCX</w:t></w:r></w:p></w:tc><w:tc><w:p><w:r><w:t>MiniXmlPull</w:t></w:r></w:p></w:tc><w:tc><w:p><w:r><w:t>Ready</w:t></w:r></w:p></w:tc></w:tr>
    </w:tbl>
  </w:body>
</w:document>""".toByteArray()
        )
    }

    fun buildValidXlsx(): ByteArray {
        return zipOf(
            "xl/workbook.xml" to """<?xml version="1.0" encoding="UTF-8"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Q4 Budget" sheetId="1" r:id="rId1"/>
    <sheet name="Summary" sheetId="2" r:id="rId2"/>
  </sheets>
</workbook>""".toByteArray(),
            "xl/_rels/workbook.xml.rels" to """<?xml version="1.0" encoding="UTF-8"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Target="worksheets/sheet2.xml"/>
</Relationships>""".toByteArray(),
            "xl/sharedStrings.xml" to """<?xml version="1.0" encoding="UTF-8"?>
<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="5" uniqueCount="5">
  <si><t>Category</t></si>
  <si><t>Date</t></si>
  <si><t>Amount</t></si>
  <si><t>Hardware</t></si>
  <si><t>Total</t></si>
</sst>""".toByteArray(),
            "xl/styles.xml" to """<?xml version="1.0" encoding="UTF-8"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <cellXfs count="2">
    <xf numFmtId="0"/>
    <xf numFmtId="14"/>
  </cellXfs>
</styleSheet>""".toByteArray(),
            "xl/worksheets/sheet1.xml" to """<?xml version="1.0" encoding="UTF-8"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetData>
    <row r="1"><c r="A1" t="s"><v>0</v></c><c r="B1" t="s"><v>1</v></c><c r="C1" t="s"><v>2</v></c></row>
    <row r="2"><c r="A2" t="s"><v>3</v></c><c r="B2" s="1"><v>45658</v></c><c r="C2"><v>1250.5</v></c></row>
    <row r="3"><c r="A3" t="s"><v>4</v></c><c r="C3"><f>SUM(C2:C2)</f><v>1250.5</v></c></row>
  </sheetData>
</worksheet>""".toByteArray(),
            "xl/worksheets/sheet2.xml" to """<?xml version="1.0" encoding="UTF-8"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetData>
    <row r="1"><c r="A1" t="inlineStr"><is><t>Status</t></is></c><c r="B1" t="b"><v>1</v></c></row>
  </sheetData>
</worksheet>""".toByteArray()
        )
    }

    fun buildValidPptx(): ByteArray {
        val png = buildValidPng(32, 32)
        return zipOf(
            "ppt/presentation.xml" to """<?xml version="1.0" encoding="UTF-8"?>
<p:presentation xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <p:sldSz cx="12192000" cy="6858000"/>
  <p:sldIdLst>
    <p:sldId id="256" r:id="rId1"/>
    <p:sldId id="257" r:id="rId2"/>
  </p:sldIdLst>
</p:presentation>""".toByteArray(),
            "ppt/_rels/presentation.xml.rels" to """<?xml version="1.0" encoding="UTF-8"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Target="slides/slide1.xml"/>
  <Relationship Id="rId2" Target="slides/slide2.xml"/>
</Relationships>""".toByteArray(),
            "ppt/media/diagram.png" to png,
            "ppt/slides/_rels/slide1.xml.rels" to """<?xml version="1.0" encoding="UTF-8"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rNotes1" Target="../notesSlides/notesSlide1.xml"/>
</Relationships>""".toByteArray(),
            "ppt/slides/_rels/slide2.xml.rels" to """<?xml version="1.0" encoding="UTF-8"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rImg1" Target="../media/diagram.png"/>
</Relationships>""".toByteArray(),
            "ppt/notesSlides/notesSlide1.xml" to """<?xml version="1.0" encoding="UTF-8"?>
<p:notes xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
  <p:cSld><p:spTree><p:sp><p:txBody><a:p><a:r><a:t>Explain offline scanner performance first.</a:t></a:r></a:p></p:txBody></p:sp></p:spTree></p:cSld>
</p:notes>""".toByteArray(),
            "ppt/slides/slide1.xml" to """<?xml version="1.0" encoding="UTF-8"?>
<p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
  <p:cSld>
    <p:bg><p:bgPr><a:solidFill><a:srgbClr val="F7F5F0"/></a:solidFill></p:bgPr></p:bg>
    <p:spTree>
      <p:sp>
        <p:nvSpPr><p:nvPr><p:ph type="title"/></p:nvPr></p:nvSpPr>
        <p:spPr><a:xfrm><a:off x="914400" y="700000"/><a:ext cx="10363200" cy="1200000"/></a:xfrm></p:spPr>
        <p:txBody><a:p><a:pPr algn="ctr"/><a:r><a:rPr b="1" sz="3600"/><a:t>VSE Files Overview</a:t></a:r></a:p></p:txBody>
      </p:sp>
      <p:sp>
        <p:spPr><a:xfrm><a:off x="914400" y="2300000"/><a:ext cx="10363200" cy="3000000"/></a:xfrm><a:solidFill><a:srgbClr val="FFFFFF"/></a:solidFill></p:spPr>
        <p:txBody>
          <a:p><a:pPr><a:buChar/></a:pPr><a:r><a:rPr sz="2000"/><a:t>Pure Kotlin Scanner &amp; Universal Viewer</a:t></a:r></a:p>
          <a:p><a:pPr><a:buChar/></a:pPr><a:r><a:rPr sz="2000"/><a:t>Under 15 MB APK size</a:t></a:r></a:p>
        </p:txBody>
      </p:sp>
    </p:spTree>
  </p:cSld>
</p:sld>""".toByteArray(),
            "ppt/slides/slide2.xml" to """<?xml version="1.0" encoding="UTF-8"?>
<p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <p:cSld><p:spTree>
    <p:sp><p:nvSpPr><p:nvPr><p:ph type="title"/></p:nvPr></p:nvSpPr><p:spPr><a:xfrm><a:off x="914400" y="500000"/><a:ext cx="10363200" cy="900000"/></a:xfrm></p:spPr><p:txBody><a:p><a:r><a:t>Visual Architecture</a:t></a:r></a:p></p:txBody></p:sp>
    <p:sp><p:spPr><a:xfrm><a:off x="914400" y="1600000"/><a:ext cx="4000000" cy="2200000"/></a:xfrm></p:spPr><p:txBody><a:p><a:pPr><a:buAutoNum type="arabicPeriod"/></a:pPr><a:r><a:rPr sz="1600"/><a:t>Detect paper edges</a:t></a:r></a:p><a:p><a:pPr><a:buAutoNum type="arabicPeriod"/></a:pPr><a:r><a:rPr sz="1600"/><a:t>Export multi-page PDF</a:t></a:r></a:p></p:txBody></p:sp>
    <p:pic><p:blipFill><a:blip r:embed="rImg1"/></p:blipFill><p:spPr><a:xfrm><a:off x="5300000" y="1600000"/><a:ext cx="4200000" cy="3500000"/></a:xfrm></p:spPr></p:pic>
  </p:spTree></p:cSld>
</p:sld>""".toByteArray()
        )
    }

    fun buildZipWithTraversal(): ByteArray = zipOf(
        "safe/readme.txt" to "Safe entry".toByteArray(),
        "../../etc/evil.txt" to "Traversal attack".toByteArray()
    )

    fun buildSampleArchive(): ByteArray = zipOf(
        "docs/hello.txt" to "Hello from inside ZIP archive!".toByteArray(),
        "data/items.csv" to "Item,Qty\nPaper,500\nInk,12\n".toByteArray(),
        "preview.png" to buildValidPng(20, 20)
    )

    fun buildBinaryBlob(): ByteArray {
        val header = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
        val extra = ByteArray(128) { idx -> (idx * 7 and 0xFF).toByte() }
        val payload = "\u0000VSE_FILES_BINARY_MARKER\u0000".toByteArray(Charsets.US_ASCII)
        return header + extra + payload
    }

    /**
     * Builds a minimal valid MS-CFB (OLE2) container holding a single 4096+ byte stream.
     */
    fun buildOle2(streamName: String, rawStream: ByteArray): ByteArray {
        val sectorSize = 512
        val paddedStreamSize = maxOf(4096, ((rawStream.size + sectorSize - 1) / sectorSize) * sectorSize)
        val streamSectors = paddedStreamSize / sectorSize
        // Sector layout: 0 = FAT, 1 = Directory, 2..(2+streamSectors-1) = stream data
        val totalSectors = 2 + streamSectors
        val out = ByteArray(512 + totalSectors * sectorSize)
        val buf = java.nio.ByteBuffer.wrap(out).order(java.nio.ByteOrder.LITTLE_ENDIAN)

        // Header magic
        val magic = byteArrayOf(
            0xD0.toByte(), 0xCF.toByte(), 0x11.toByte(), 0xE0.toByte(),
            0xA1.toByte(), 0xB1.toByte(), 0x1A.toByte(), 0xE1.toByte()
        )
        System.arraycopy(magic, 0, out, 0, 8)
        buf.putShort(24, 0x003E) // minor version
        buf.putShort(26, 0x0003) // major version 3
        buf.putShort(28, 0xFFFE.toShort()) // little-endian
        buf.putShort(30, 9) // sector shift = 512
        buf.putShort(32, 6) // mini sector shift = 64
        buf.putInt(44, 1) // 1 FAT sector
        buf.putInt(48, 1) // first dir sector = 1
        buf.putInt(56, 4096) // mini stream cutoff
        buf.putInt(60, -2) // no minifat
        buf.putInt(68, -2) // no difat
        buf.putInt(72, 0)
        for (i in 0 until 109) buf.putInt(76 + i * 4, if (i == 0) 0 else -1)

        // Sector 0: FAT
        val fatOff = 512
        buf.putInt(fatOff + 0 * 4, -3) // FATSECT
        buf.putInt(fatOff + 1 * 4, -2) // Dir ENDOFCHAIN
        for (s in 0 until streamSectors) {
            val secIdx = 2 + s
            buf.putInt(fatOff + secIdx * 4, if (s == streamSectors - 1) -2 else secIdx + 1)
        }
        for (j in totalSectors until 128) {
            buf.putInt(fatOff + j * 4, -1)
        }

        // Sector 1: Directory (Root Entry + Stream Entry)
        val dirOff = 512 + sectorSize
        val rootName = "Root Entry".toByteArray(Charsets.UTF_16LE)
        System.arraycopy(rootName, 0, out, dirOff, rootName.size)
        buf.putShort(dirOff + 64, (rootName.size + 2).toShort())
        out[dirOff + 66] = 5 // Root Storage
        buf.putInt(dirOff + 76, 1) // child = entry 1
        buf.putInt(dirOff + 116, -2)

        val eOff = dirOff + 128
        val nameBytes = streamName.toByteArray(Charsets.UTF_16LE)
        System.arraycopy(nameBytes, 0, out, eOff, nameBytes.size)
        buf.putShort(eOff + 64, (nameBytes.size + 2).toShort())
        out[eOff + 66] = 2 // Stream Object
        buf.putInt(eOff + 116, 2) // start sector = 2
        buf.putInt(eOff + 120, rawStream.size)

        // Stream data starting at sector 2
        System.arraycopy(rawStream, 0, out, 512 + 2 * sectorSize, rawStream.size)
        return out
    }

    fun buildLegacyDoc(): ByteArray {
        val header = ByteArray(512)
        val body = "\nLegacy Word 97-2003 Proposal\nLightweight offline parsing works cleanly.\n".toByteArray(Charsets.US_ASCII)
        return buildOle2("WordDocument", header + body)
    }

    fun buildLegacyPpt(): ByteArray {
        val text = "Legacy PowerPoint Title\rSecond bullet point".toByteArray(Charsets.UTF_16LE)
        val baos = ByteArrayOutputStream()
        val buf = java.nio.ByteBuffer.allocate(8 + text.size).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        buf.putShort(0) // ver=0, inst=0
        buf.putShort(0x0FA0.toShort()) // TextCharsAtom
        buf.putInt(text.size)
        buf.put(text)
        baos.write(buf.array())
        return buildOle2("PowerPoint Document", baos.toByteArray())
    }

    fun buildLegacyXls(): ByteArray {
        val baos = ByteArrayOutputStream()
        fun rec(type: Int, data: ByteArray) {
            val h = java.nio.ByteBuffer.allocate(4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            h.putShort(type.toShort())
            h.putShort(data.size.toShort())
            baos.write(h.array())
            baos.write(data)
        }
        // BOUNDSHEET pointing to offset 200 (updated after computing exact offset)
        val sheetNameBytes = "Sales".toByteArray(Charsets.US_ASCII)
        val bsData = ByteArray(8 + sheetNameBytes.size)
        bsData[6] = sheetNameBytes.size.toByte()
        bsData[7] = 0
        System.arraycopy(sheetNameBytes, 0, bsData, 8, sheetNameBytes.size)
        val bsRecSize = 4 + bsData.size

        // BOF offset = bsRecSize
        java.nio.ByteBuffer.wrap(bsData).order(java.nio.ByteOrder.LITTLE_ENDIAN).putInt(0, bsRecSize)
        rec(0x0085, bsData)
        rec(0x0809, ByteArray(16)) // BOF
        // LABEL at (0, 0) = "Item"
        val lbl = "Item".toByteArray(Charsets.US_ASCII)
        val lblData = ByteArray(8 + lbl.size)
        java.nio.ByteBuffer.wrap(lblData).order(java.nio.ByteOrder.LITTLE_ENDIAN).apply {
            putShort(0, 0); putShort(2, 0); putShort(6, lbl.size.toShort())
        }
        System.arraycopy(lbl, 0, lblData, 8, lbl.size)
        rec(0x0204, lblData)
        // NUMBER at (1, 0) = 42.5
        val numData = ByteArray(14)
        java.nio.ByteBuffer.wrap(numData).order(java.nio.ByteOrder.LITTLE_ENDIAN).apply {
            putShort(0, 1); putShort(2, 0); putDouble(6, 42.5)
        }
        rec(0x0203, numData)
        return buildOle2("Workbook", baos.toByteArray())
    }

    fun writeAllFixturesTo(dir: File) {
        dir.mkdirs()
        File(dir, "sample-report.pdf").writeBytes(buildValidPdf(3))
        File(dir, "sample-proposal.docx").writeBytes(buildValidDocx())
        File(dir, "sample-budget.xlsx").writeBytes(buildValidXlsx())
        File(dir, "sample-deck.pptx").writeBytes(buildValidPptx())
        File(dir, "sample-legacy.doc").writeBytes(buildLegacyDoc())
        File(dir, "sample-legacy.xls").writeBytes(buildLegacyXls())
        File(dir, "sample-legacy.ppt").writeBytes(buildLegacyPpt())
        File(dir, "sample-metrics.csv").writeText("Region,Quarter,Revenue,\"Notes, Extra\"\nJakarta,Q4,42000,\"Top performer, verified\"\nBandung,Q4,28500,\"Steady growth\"\n")
        File(dir, "sample-notes.md").writeText("# Field Scanner Notes\n\n- **Crisp** edge detection\n- `Multi-page` PDF export\n\n> Built in pure Kotlin.\n")
        File(dir, "sample-page.html").writeText("<!DOCTYPE html><html><body><h1>VSE Files Report</h1><p>Offline HTML viewer.</p></body></html>")
        File(dir, "sample-bundle.zip").writeBytes(buildSampleArchive())
        File(dir, "sample-photo.png").writeBytes(buildValidPng(160, 120))
        File(dir, "sample-binary.bin").writeBytes(buildBinaryBlob())
        File(dir, "planted-corrupt.docx").writeBytes("NOT_A_ZIP_HEADER".toByteArray())
        File(dir, "planted-empty.pdf").writeBytes(ByteArray(0))
    }

    private fun zipOf(vararg entries: Pair<String, ByteArray>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((path, data) in entries) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(data)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }
}
