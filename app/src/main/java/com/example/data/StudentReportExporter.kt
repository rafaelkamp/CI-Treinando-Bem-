package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ReportFormat(val label: String, val mimeType: String, val extension: String) {
    PDF("Relatório PDF (Imprimir / Enviar)", "application/pdf", "pdf"),
    CSV("Planilha CSV (Excel / Sheets)", "text/csv", "csv")
}

object StudentReportExporter {

    private fun nowFormatted(): String =
        SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt", "BR")).format(Date())

    private fun fileStamp(): String =
        SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())

    fun defaultFileName(prefix: String, format: ReportFormat): String =
        "${prefix}_${fileStamp()}.${format.extension}"

    private fun csvEscape(value: String): String {
        val clean = value.replace("\r\n", " ").replace("\n", " ").trim()
        return "\"${clean.replace("\"", "\"\"")}\""
    }

    fun buildStudentsCsv(
        students: List<Student>,
        filterLabel: String,
        managerName: String
    ): String {
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM para Excel em português
        sb.appendLine("Centro Integrado Treinando Bem;Relatório de Alunos, Matrículas e Contatos")
        sb.appendLine("Gestor;${csvEscape(managerName)};Filtro;${csvEscape(filterLabel)};Gerado em;${csvEscape(nowFormatted())}")
        sb.appendLine()
        sb.appendLine(
            listOf(
                "Matrícula",
                "Nome Completo",
                "Status Matrícula",
                "Modalidade",
                "Plano",
                "Mensalidade",
                "Dia Vencimento",
                "Check-ins",
                "Telefone / WhatsApp",
                "E-mail",
                "CPF",
                "Data Nascimento",
                "Data Matrícula",
                "Endereço",
                "Contato de Emergência",
                "Observações"
            ).joinToString(";") { csvEscape(it) }
        )

        students.forEach { st ->
            val code = st.enrollmentCode.ifBlank {
                if (st.id.isNotBlank()) "TB-${st.id.take(5).uppercase()}" else "-"
            }
            val row = listOf(
                code,
                st.name,
                StudentStatus.fromRaw(st.status).label,
                Modality.fromRaw(st.modality).label,
                st.planName,
                formatCentsBrl(st.monthlyFeeCents),
                "Dia ${st.dueDay}",
                st.checkInsCount.toString(),
                st.phone.ifBlank { "-" },
                st.email.ifBlank { "-" },
                st.cpf.ifBlank { "-" },
                st.birthDate.ifBlank { "-" },
                st.enrollmentDate.ifBlank { "-" },
                st.address.ifBlank { "-" },
                st.emergencyContact.ifBlank { "-" },
                st.notes.ifBlank { "-" }
            )
            sb.appendLine(row.joinToString(";") { csvEscape(it) })
        }
        return sb.toString()
    }

    fun writeCsvToUri(
        context: Context,
        uri: Uri,
        students: List<Student>,
        filterLabel: String,
        managerName: String
    ): Result<Unit> = runCatching {
        val csv = buildStudentsCsv(students, filterLabel, managerName)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(csv.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Não foi possível abrir o arquivo selecionado.")
    }

    fun writePdfToUri(
        context: Context,
        uri: Uri,
        students: List<Student>,
        filterLabel: String,
        managerName: String
    ): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            writeStudentsPdfToStream(out, students, filterLabel, managerName)
        } ?: error("Não foi possível gravar o arquivo PDF.")
    }

    fun createShareableReportFile(
        context: Context,
        students: List<Student>,
        format: ReportFormat,
        filterLabel: String,
        managerName: String,
        prefix: String = "relatorio_alunos_treinando_bem"
    ): Result<File> = runCatching {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(reportsDir, defaultFileName(prefix, format))
        FileOutputStream(file).use { out ->
            when (format) {
                ReportFormat.CSV -> {
                    out.write(buildStudentsCsv(students, filterLabel, managerName).toByteArray(Charsets.UTF_8))
                }
                ReportFormat.PDF -> {
                    writeStudentsPdfToStream(out, students, filterLabel, managerName)
                }
            }
            out.flush()
        }
        file
    }

    fun launchShareIntent(
        context: Context,
        file: File,
        format: ReportFormat,
        chooserTitle: String = "Compartilhar Relatório Treinando Bem"
    ) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = format.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Relatório de Alunos — Centro Integrado Treinando Bem")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    private fun writeStudentsPdfToStream(
        outputStream: OutputStream,
        students: List<Student>,
        filterLabel: String,
        managerName: String
    ) {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 32f
        val contentWidth = pageWidth - margin * 2

        val pdf = PdfDocument()
        try {
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 16f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                textSize = 9.5f
            }
            val brandBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#34D399")
                textSize = 9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 11.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#334155")
                textSize = 8.5f
            }
            val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = 8f
            }
            val bgHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
            }
            val emeraldBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#10B981")
            }
            val summaryBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F1F5F9")
            }
            val cardBgEvenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F8FAFC")
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E2E8F0")
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }

            fun statusColor(statusRaw: String): Int = when (StudentStatus.fromRaw(statusRaw)) {
                StudentStatus.ATIVO -> Color.parseColor("#059669")
                StudentStatus.PENDENTE -> Color.parseColor("#D97706")
                StudentStatus.SUSPENSO -> Color.parseColor("#DC2626")
                StudentStatus.INATIVO -> Color.parseColor("#64748B")
            }

            var pageNumber = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas: Canvas = page.canvas

            fun drawHeader(c: Canvas, isFirstPage: Boolean): Float {
                c.drawRoundRect(
                    RectF(margin, 24f, pageWidth - margin, 94f),
                    12f,
                    12f,
                    bgHeaderPaint
                )
                c.drawRoundRect(
                    RectF(margin, 24f, margin + 6f, 94f),
                    4f,
                    4f,
                    emeraldBarPaint
                )
                c.drawText("CENTRO INTEGRADO TREINANDO BEM", margin + 18f, 44f, brandBadgePaint)
                c.drawText("Relatório de Alunos, Matrículas e Contatos", margin + 18f, 62f, titlePaint)
                c.drawText(
                    "Gestor: $managerName  •  Filtro: $filterLabel  •  Emissão: ${nowFormatted()}",
                    margin + 18f,
                    80f,
                    subTitlePaint
                )

                var y = 110f
                if (isFirstPage) {
                    val activeCount = students.count { it.status == StudentStatus.ATIVO.name }
                    val pendingCount = students.count { it.status == StudentStatus.PENDENTE.name }
                    val suspendedCount = students.count { it.status == StudentStatus.SUSPENSO.name }
                    val inactiveCount = students.count { it.status == StudentStatus.INATIVO.name }
                    val totalCheckIns = students.sumOf { it.checkInsCount }
                    val monthlyProjectedCents = students
                        .filter { it.status == StudentStatus.ATIVO.name }
                        .sumOf { it.monthlyFeeCents }

                    c.drawRoundRect(
                        RectF(margin, y, pageWidth - margin, y + 54f),
                        10f,
                        10f,
                        summaryBoxPaint
                    )
                    c.drawRoundRect(
                        RectF(margin, y, pageWidth - margin, y + 54f),
                        10f,
                        10f,
                        borderPaint
                    )

                    c.drawText("Resumo da Matrícula", margin + 12f, y + 17f, sectionPaint)
                    c.drawText(
                        "Total: ${students.size} alunos   |   Ativos: $activeCount   |   Pendentes: $pendingCount   |   Suspensos: $suspendedCount   |   Inativos: $inactiveCount",
                        margin + 12f,
                        y + 33f,
                        bodyPaint
                    )
                    c.drawText(
                        "Receita recorrente prevista (Ativos): ${formatCentsBrl(monthlyProjectedCents)}   |   Check-ins acumulados: $totalCheckIns",
                        margin + 12f,
                        y + 46f,
                        bodyBoldPaint
                    )
                    y += 70f
                }
                return y
            }

            fun drawFooter(c: Canvas, pageNum: Int) {
                c.drawText(
                    "Centro Integrado Treinando Bem — Documento confidencial de gestão • Página $pageNum",
                    margin,
                    pageHeight - 20f,
                    mutedPaint
                )
            }

            var cursorY = drawHeader(canvas, isFirstPage = true)

            if (students.isEmpty()) {
                canvas.drawText("Nenhum aluno encontrado para os critérios selecionados.", margin, cursorY + 20f, bodyPaint)
                drawFooter(canvas, pageNumber)
                pdf.finishPage(page)
            } else {
                students.forEachIndexed { index, st ->
                    val hasAddressOrEmergency = st.address.isNotBlank() || st.emergencyContact.isNotBlank() || st.cpf.isNotBlank()
                    val rowHeight = if (hasAddressOrEmergency) 72f else 56f

                    if (cursorY + rowHeight > pageHeight - 40f) {
                        drawFooter(canvas, pageNumber)
                        pdf.finishPage(page)
                        pageNumber += 1
                        page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                        canvas = page.canvas
                        cursorY = drawHeader(canvas, isFirstPage = false)
                    }

                    val cardRect = RectF(margin, cursorY, pageWidth - margin, cursorY + rowHeight - 6f)
                    if (index % 2 == 0) {
                        canvas.drawRoundRect(cardRect, 8f, 8f, cardBgEvenPaint)
                    }
                    canvas.drawRoundRect(cardRect, 8f, 8f, borderPaint)

                    val code = st.enrollmentCode.ifBlank {
                        if (st.id.isNotBlank()) "TB-${st.id.take(5).uppercase()}" else "S/N"
                    }
                    val statusEnum = StudentStatus.fromRaw(st.status)
                    val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = statusColor(st.status)
                        textSize = 8.5f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }

                    // Line 1: Code + Name + Status on right
                    canvas.drawText("[$code] ${st.name.take(46)}", margin + 10f, cursorY + 16f, bodyBoldPaint)
                    val statusText = statusEnum.label.uppercase()
                    val statusWidth = statusPaint.measureText(statusText)
                    canvas.drawText(statusText, margin + contentWidth - statusWidth - 10f, cursorY + 16f, statusPaint)

                    // Line 2: Modality, Plan, Fee, Check-ins
                    val planLine = "${Modality.fromRaw(st.modality).label}  •  ${st.planName}  •  ${formatCentsBrl(st.monthlyFeeCents)} (Venc. dia ${st.dueDay})  •  ${st.checkInsCount} check-ins"
                    canvas.drawText(planLine.take(92), margin + 10f, cursorY + 30f, bodyPaint)

                    // Line 3: Phone & Email
                    val phoneTxt = st.phone.ifBlank { "Não informado" }
                    val emailTxt = st.email.ifBlank { "Não informado" }
                    val contactLine = "Tel/WhatsApp: $phoneTxt   |   E-mail: $emailTxt"
                    canvas.drawText(contactLine.take(94), margin + 10f, cursorY + 43f, mutedPaint)

                    // Optional Line 4: CPF / Enrollment Date / Address / Emergency
                    if (hasAddressOrEmergency) {
                        val extraParts = buildList {
                            if (st.cpf.isNotBlank()) add("CPF: ${st.cpf}")
                            if (st.enrollmentDate.isNotBlank()) add("Matrícula: ${st.enrollmentDate}")
                            if (st.emergencyContact.isNotBlank()) add("Emergência: ${st.emergencyContact}")
                            if (st.address.isNotBlank()) add("End.: ${st.address}")
                        }
                        canvas.drawText(extraParts.joinToString("  •  ").take(98), margin + 10f, cursorY + 56f, mutedPaint)
                    }

                    cursorY += rowHeight
                }
                drawFooter(canvas, pageNumber)
                pdf.finishPage(page)
            }

            pdf.writeTo(outputStream)
        } finally {
            pdf.close()
        }
    }
}
