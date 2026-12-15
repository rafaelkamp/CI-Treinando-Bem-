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

data class CashFlowSummary(
    val realizedIncomeCents: Long,
    val realizedExpenseCents: Long,
    val pendingReceivableCents: Long,
    val pendingPayableCents: Long
) {
    val realizedNetCents: Long get() = realizedIncomeCents - realizedExpenseCents
    val projectedNetCents: Long get() = (realizedIncomeCents + pendingReceivableCents) - (realizedExpenseCents + pendingPayableCents)
    val marginPercent: Int
        get() = if (realizedIncomeCents > 0L) {
            ((realizedNetCents * 100L) / realizedIncomeCents).toInt().coerceIn(-100, 100)
        } else 0
}

fun summarizeCashFlow(transactions: List<FinancialTransaction>): CashFlowSummary {
    val realizedIn = transactions
        .filter { it.type == TransactionType.RECEITA.name && it.status == TransactionStatus.PAGO.name }
        .sumOf { it.amountCents }
    val realizedOut = transactions
        .filter { it.type == TransactionType.DESPESA.name && it.status == TransactionStatus.PAGO.name }
        .sumOf { it.amountCents }
    val pendingIn = transactions
        .filter { it.type == TransactionType.RECEITA.name && it.status == TransactionStatus.PENDENTE.name }
        .sumOf { it.amountCents }
    val pendingOut = transactions
        .filter { it.type == TransactionType.DESPESA.name && it.status == TransactionStatus.PENDENTE.name }
        .sumOf { it.amountCents }
    return CashFlowSummary(
        realizedIncomeCents = realizedIn,
        realizedExpenseCents = realizedOut,
        pendingReceivableCents = pendingIn,
        pendingPayableCents = pendingOut
    )
}

object FinanceReportExporter {

    private fun nowFormatted(): String =
        SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt", "BR")).format(Date())

    private fun fileStamp(): String =
        SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())

    fun defaultFileName(format: ReportFormat): String =
        "fluxo_caixa_treinando_bem_${fileStamp()}.${format.extension}"

    private fun csvEscape(value: String): String {
        val clean = value.replace("\r\n", " ").replace("\n", " ").trim()
        return "\"${clean.replace("\"", "\"\"")}\""
    }

    fun buildCashFlowCsv(
        transactions: List<FinancialTransaction>,
        scopeLabel: String,
        managerName: String
    ): String {
        val summary = summarizeCashFlow(transactions)
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine("Centro Integrado Treinando Bem;Relatório Gerencial de Fluxo de Caixa")
        sb.appendLine("Gestor;${csvEscape(managerName)};Filtro;${csvEscape(scopeLabel)};Gerado em;${csvEscape(nowFormatted())}")
        sb.appendLine(
            "Entradas Realizadas;${csvEscape(formatCentsBrl(summary.realizedIncomeCents))};" +
                "Saídas Realizadas;${csvEscape(formatCentsBrl(summary.realizedExpenseCents))};" +
                "Saldo Realizado;${csvEscape(formatCentsBrl(summary.realizedNetCents))}"
        )
        sb.appendLine(
            "A Receber;${csvEscape(formatCentsBrl(summary.pendingReceivableCents))};" +
                "A Pagar;${csvEscape(formatCentsBrl(summary.pendingPayableCents))};" +
                "Saldo Projetado;${csvEscape(formatCentsBrl(summary.projectedNetCents))}"
        )
        sb.appendLine()
        sb.appendLine(
            listOf(
                "Tipo",
                "Status",
                "Categoria",
                "Descrição",
                "Aluno / Fornecedor",
                "Competência",
                "Vencimento",
                "Forma de Pagamento",
                "Valor",
                "Observações"
            ).joinToString(";") { csvEscape(it) }
        )

        transactions.forEach { tx ->
            val signedAmount = (if (tx.type == TransactionType.RECEITA.name) "" else "-") +
                formatCentsBrl(tx.amountCents)
            val row = listOf(
                TransactionType.fromRaw(tx.type).label,
                TransactionStatus.fromRaw(tx.status).label,
                TransactionCategory.fromRaw(tx.category).label,
                tx.title,
                tx.studentName.ifBlank { "-" },
                tx.competenceMonth.ifBlank { "-" },
                tx.dueDate.ifBlank { "-" },
                PaymentMethod.fromRaw(tx.paymentMethod).label,
                signedAmount,
                tx.notes.ifBlank { "-" }
            )
            sb.appendLine(row.joinToString(";") { csvEscape(it) })
        }
        return sb.toString()
    }

    fun writeCsvToUri(
        context: Context,
        uri: Uri,
        transactions: List<FinancialTransaction>,
        scopeLabel: String,
        managerName: String
    ): Result<Unit> = runCatching {
        val csv = buildCashFlowCsv(transactions, scopeLabel, managerName)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(csv.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Não foi possível gravar a planilha CSV.")
    }

    fun writePdfToUri(
        context: Context,
        uri: Uri,
        transactions: List<FinancialTransaction>,
        scopeLabel: String,
        managerName: String
    ): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            writeCashFlowPdfToStream(out, transactions, scopeLabel, managerName)
        } ?: error("Não foi possível gravar o relatório PDF.")
    }

    fun createShareableReportFile(
        context: Context,
        transactions: List<FinancialTransaction>,
        format: ReportFormat,
        scopeLabel: String,
        managerName: String
    ): Result<File> = runCatching {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(reportsDir, defaultFileName(format))
        FileOutputStream(file).use { out ->
            when (format) {
                ReportFormat.CSV -> {
                    out.write(buildCashFlowCsv(transactions, scopeLabel, managerName).toByteArray(Charsets.UTF_8))
                }
                ReportFormat.PDF -> {
                    writeCashFlowPdfToStream(out, transactions, scopeLabel, managerName)
                }
            }
            out.flush()
        }
        file
    }

    fun launchShareIntent(
        context: Context,
        file: File,
        format: ReportFormat
    ) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = format.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Fluxo de Caixa — Centro Integrado Treinando Bem")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Compartilhar Fluxo de Caixa"))
    }

    private fun writeCashFlowPdfToStream(
        outputStream: OutputStream,
        transactions: List<FinancialTransaction>,
        scopeLabel: String,
        managerName: String
    ) {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 32f
        val contentWidth = pageWidth - margin * 2
        val summary = summarizeCashFlow(transactions)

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
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 9f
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
            val evenRowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F8FAFC")
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E2E8F0")
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }

            var pageNumber = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas: Canvas = page.canvas

            fun drawHeader(c: Canvas, isFirstPage: Boolean): Float {
                c.drawRoundRect(RectF(margin, 24f, pageWidth - margin, 94f), 12f, 12f, bgHeaderPaint)
                c.drawRoundRect(RectF(margin, 24f, margin + 6f, 94f), 4f, 4f, emeraldBarPaint)
                c.drawText("CENTRO INTEGRADO TREINANDO BEM", margin + 18f, 44f, brandBadgePaint)
                c.drawText("Relatório Gerencial de Fluxo de Caixa", margin + 18f, 62f, titlePaint)
                c.drawText(
                    "Gestor: $managerName  •  Escopo: $scopeLabel  •  Emissão: ${nowFormatted()}",
                    margin + 18f,
                    80f,
                    subTitlePaint
                )

                var y = 110f
                if (isFirstPage) {
                    c.drawRoundRect(RectF(margin, y, pageWidth - margin, y + 76f), 10f, 10f, summaryBoxPaint)
                    c.drawRoundRect(RectF(margin, y, pageWidth - margin, y + 76f), 10f, 10f, borderPaint)

                    c.drawText("Resumo Executivo do Caixa (${transactions.size} lançamentos)", margin + 12f, y + 17f, sectionPaint)
                    c.drawText(
                        "Entradas Pagas: ${formatCentsBrl(summary.realizedIncomeCents)}   |   Saídas Pagas: ${formatCentsBrl(summary.realizedExpenseCents)}   |   Saldo Realizado: ${formatCentsBrl(summary.realizedNetCents)}",
                        margin + 12f,
                        y + 34f,
                        bodyBoldPaint
                    )
                    c.drawText(
                        "A Receber (Pendente): ${formatCentsBrl(summary.pendingReceivableCents)}   |   A Pagar (Pendente): ${formatCentsBrl(summary.pendingPayableCents)}",
                        margin + 12f,
                        y + 49f,
                        bodyPaint
                    )
                    c.drawText(
                        "Saldo Projetado Total: ${formatCentsBrl(summary.projectedNetCents)}   |   Margem Operacional Realizada: ${summary.marginPercent}%",
                        margin + 12f,
                        y + 64f,
                        bodyBoldPaint
                    )

                    y += 90f

                    // Breakdown by payment method
                    val paidTxs = transactions.filter { it.status == TransactionStatus.PAGO.name }
                    val methodSummary = PaymentMethod.entries.joinToString("   •   ") { method ->
                        val net = paidTxs.filter { it.paymentMethod == method.name }.sumOf {
                            if (it.type == TransactionType.RECEITA.name) it.amountCents else -it.amountCents
                        }
                        "${method.label}: ${formatCentsBrl(net)}"
                    }
                    c.drawText("Líquido por forma de pagamento:", margin, y + 10f, bodyBoldPaint)
                    c.drawText(methodSummary, margin, y + 23f, mutedPaint)
                    y += 38f
                }
                return y
            }

            fun drawFooter(c: Canvas, pageNum: Int) {
                c.drawText(
                    "Centro Integrado Treinando Bem — Fluxo de Caixa & Contas • Página $pageNum",
                    margin,
                    pageHeight - 20f,
                    mutedPaint
                )
            }

            var cursorY = drawHeader(canvas, isFirstPage = true)

            if (transactions.isEmpty()) {
                canvas.drawText("Nenhuma movimentação financeira encontrada para o escopo selecionado.", margin, cursorY + 18f, bodyPaint)
                drawFooter(canvas, pageNumber)
                pdf.finishPage(page)
            } else {
                transactions.forEachIndexed { index, tx ->
                    val rowHeight = if (tx.notes.isNotBlank()) 56f else 44f
                    if (cursorY + rowHeight > pageHeight - 40f) {
                        drawFooter(canvas, pageNumber)
                        pdf.finishPage(page)
                        pageNumber += 1
                        page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                        canvas = page.canvas
                        cursorY = drawHeader(canvas, isFirstPage = false)
                    }

                    val rect = RectF(margin, cursorY, pageWidth - margin, cursorY + rowHeight - 5f)
                    if (index % 2 == 0) {
                        canvas.drawRoundRect(rect, 8f, 8f, evenRowPaint)
                    }
                    canvas.drawRoundRect(rect, 8f, 8f, borderPaint)

                    val isIncome = tx.type == TransactionType.RECEITA.name
                    val isPaid = tx.status == TransactionStatus.PAGO.name
                    val amountColor = if (isIncome) Color.parseColor("#059669") else Color.parseColor("#DC2626")
                    val amountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = amountColor
                        textSize = 9.5f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }

                    val statusTag = if (isPaid) "PAGO" else "PENDENTE"
                    val amountStr = (if (isIncome) "+ " else "- ") + formatCentsBrl(tx.amountCents) + " ($statusTag)"
                    val amountWidth = amountPaint.measureText(amountStr)

                    canvas.drawText(tx.title.take(44), margin + 10f, cursorY + 15f, bodyBoldPaint)
                    canvas.drawText(amountStr, margin + contentWidth - amountWidth - 10f, cursorY + 15f, amountPaint)

                    val metaParts = buildList {
                        add(TransactionCategory.fromRaw(tx.category).label)
                        add(PaymentMethod.fromRaw(tx.paymentMethod).label)
                        if (tx.studentName.isNotBlank()) add(tx.studentName)
                        if (tx.competenceMonth.isNotBlank()) add("Comp.: ${tx.competenceMonth}")
                        if (tx.dueDate.isNotBlank()) add("Venc.: ${tx.dueDate}")
                    }
                    canvas.drawText(metaParts.joinToString("  •  ").take(95), margin + 10f, cursorY + 29f, mutedPaint)

                    if (tx.notes.isNotBlank()) {
                        canvas.drawText("Obs.: ${tx.notes}".take(95), margin + 10f, cursorY + 42f, bodyPaint)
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
