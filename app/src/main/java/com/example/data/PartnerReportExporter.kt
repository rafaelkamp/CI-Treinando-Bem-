package com.example.data

import android.content.ActivityNotFoundException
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

data class PartnerServiceBreakdown(
    val serviceType: PartnerServiceType,
    val count: Int,
    val grossCents: Long,
    val studioFeeCents: Long,
    val providerNetCents: Long,
    val sharePercentOfAttendances: Int
)

data class PartnerProviderBreakdown(
    val providerName: String,
    val primaryService: PartnerServiceType,
    val count: Int,
    val grossCents: Long,
    val studioFeeCents: Long,
    val providerNetCents: Long,
    val pendingCount: Int,
    val pendingFeeCents: Long,
    val settledFeeCents: Long
)

data class PartnerMonthlyDashboardSummary(
    val totalAttendances: Int,
    val uniqueProviders: Int,
    val uniqueClients: Int,
    val totalGrossCents: Long,
    val totalStudioFeeCents: Long,
    val totalProviderNetCents: Long,
    val pendingStudioFeeCents: Long,
    val settledStudioFeeCents: Long,
    val pendingAttendancesCount: Int,
    val settledAttendancesCount: Int,
    val byService: List<PartnerServiceBreakdown>,
    val byProvider: List<PartnerProviderBreakdown>
)

fun summarizePartnerAttendances(
    attendances: List<PartnerServiceAttendance>
): PartnerMonthlyDashboardSummary {
    val totalCount = attendances.size
    val totalGross = attendances.sumOf { it.grossAmountCents }
    val totalStudioFee = attendances.sumOf { it.studioFeeCents }
    val totalProviderNet = attendances.sumOf { it.providerNetCents }

    val pendingItems = attendances.filter { it.settlementStatus == PartnerSettlementStatus.PENDENTE.name }
    val settledItems = attendances.filter { it.settlementStatus == PartnerSettlementStatus.ACERTADO.name }

    val byService = PartnerServiceType.entries.map { service ->
        val group = attendances.filter { it.serviceType == service.name }
        val pct = if (totalCount > 0) ((group.size * 100) / totalCount).coerceIn(0, 100) else 0
        PartnerServiceBreakdown(
            serviceType = service,
            count = group.size,
            grossCents = group.sumOf { it.grossAmountCents },
            studioFeeCents = group.sumOf { it.studioFeeCents },
            providerNetCents = group.sumOf { it.providerNetCents },
            sharePercentOfAttendances = pct
        )
    }.filter { it.count > 0 }.sortedByDescending { it.count }

    val byProvider = attendances
        .groupBy { it.providerName.trim().lowercase() }
        .values
        .map { items ->
            val displayProvider = items.first().providerName.trim()
            val primaryService = items
                .groupingBy { PartnerServiceType.fromRaw(it.serviceType) }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key ?: PartnerServiceType.MASSOTERAPIA
            val pending = items.filter { it.settlementStatus == PartnerSettlementStatus.PENDENTE.name }
            val settled = items.filter { it.settlementStatus == PartnerSettlementStatus.ACERTADO.name }
            PartnerProviderBreakdown(
                providerName = displayProvider,
                primaryService = primaryService,
                count = items.size,
                grossCents = items.sumOf { it.grossAmountCents },
                studioFeeCents = items.sumOf { it.studioFeeCents },
                providerNetCents = items.sumOf { it.providerNetCents },
                pendingCount = pending.size,
                pendingFeeCents = pending.sumOf { it.studioFeeCents },
                settledFeeCents = settled.sumOf { it.studioFeeCents }
            )
        }
        .sortedWith(compareByDescending<PartnerProviderBreakdown> { it.count }.thenBy { it.providerName })

    val uniqueProviders = byProvider.size
    val uniqueClients = attendances.map { it.clientName.trim().lowercase() }.filter { it.isNotEmpty() }.distinct().size

    return PartnerMonthlyDashboardSummary(
        totalAttendances = totalCount,
        uniqueProviders = uniqueProviders,
        uniqueClients = uniqueClients,
        totalGrossCents = totalGross,
        totalStudioFeeCents = totalStudioFee,
        totalProviderNetCents = totalProviderNet,
        pendingStudioFeeCents = pendingItems.sumOf { it.studioFeeCents },
        settledStudioFeeCents = settledItems.sumOf { it.studioFeeCents },
        pendingAttendancesCount = pendingItems.size,
        settledAttendancesCount = settledItems.size,
        byService = byService,
        byProvider = byProvider
    )
}

object PartnerReportExporter {

    private fun nowFormatted(): String =
        SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt", "BR")).format(Date())

    private fun fileStamp(): String =
        SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())

    fun defaultFileName(competenceMonth: String, format: ReportFormat): String {
        val safeMonth = competenceMonth.replace("/", "-").replace(" ", "_").ifBlank { "geral" }
        return "terceiros_treinando_bem_${safeMonth}_${fileStamp()}.${format.extension}"
    }

    private fun csvEscape(value: String): String {
        val clean = value.replace("\r\n", " ").replace("\n", " ").trim()
        return "\"${clean.replace("\"", "\"\"")}\""
    }

    fun buildStructuredShareMessage(
        attendances: List<PartnerServiceAttendance>,
        competenceMonth: String,
        scopeLabel: String,
        managerName: String,
        includeFinance: Boolean,
        forWhatsApp: Boolean
    ): String {
        val summary = summarizePartnerAttendances(attendances)
        val b = if (forWhatsApp) "*" else ""
        val sb = StringBuilder()
        sb.appendLine("${b}CENTRO INTEGRADO TREINANDO BEM${b}")
        sb.appendLine("Relatório Mensal de Serviços Terceiros — $competenceMonth")
        sb.appendLine("Escopo: $scopeLabel | Gestor: $managerName")
        sb.appendLine("--------------------------------")
        sb.appendLine("${b}RESUMO DO DASHBOARD${b}")
        sb.appendLine("• Atendimentos: ${summary.totalAttendances}")
        sb.appendLine("• Profissionais ativos: ${summary.uniqueProviders} | Clientes atendidos: ${summary.uniqueClients}")
        if (includeFinance) {
            sb.appendLine("• Faturamento Bruto: ${formatCentsBrl(summary.totalGrossCents)}")
            sb.appendLine("• Repasse Treinando Bem: ${formatCentsBrl(summary.totalStudioFeeCents)}")
            sb.appendLine("• Líquido Parceiros: ${formatCentsBrl(summary.totalProviderNetCents)}")
            sb.appendLine("• Status Repasse: ${formatCentsBrl(summary.settledStudioFeeCents)} acertado | ${formatCentsBrl(summary.pendingStudioFeeCents)} pendente")
        }

        if (summary.byService.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("${b}POR MODALIDADE / ESPAÇO${b}")
            summary.byService.forEach { svc ->
                if (includeFinance) {
                    sb.appendLine(
                        "• ${svc.serviceType.label}: ${svc.count} atend. (${svc.sharePercentOfAttendances}%) | Bruto ${formatCentsBrl(svc.grossCents)} | Repasse ${formatCentsBrl(svc.studioFeeCents)}"
                    )
                } else {
                    sb.appendLine("• ${svc.serviceType.label}: ${svc.count} atend. (${svc.sharePercentOfAttendances}%)")
                }
            }
        }

        if (summary.byProvider.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("${b}CONSOLIDAÇÃO POR PARCEIRO${b}")
            summary.byProvider.forEach { prov ->
                if (includeFinance) {
                    val statusHint = if (prov.pendingCount == 0) "Tudo acertado" else "${prov.pendingCount} pendente(s)"
                    sb.appendLine(
                        "• ${prov.providerName} (${prov.primaryService.shortLabel}): ${prov.count}x | Bruto ${formatCentsBrl(prov.grossCents)} | Espaço ${formatCentsBrl(prov.studioFeeCents)} | Líq. ${formatCentsBrl(prov.providerNetCents)} [$statusHint]"
                    )
                } else {
                    sb.appendLine("• ${prov.providerName} (${prov.primaryService.shortLabel}): ${prov.count} atendimento(s)")
                }
            }
        }

        sb.appendLine()
        sb.append("Segue anexo o arquivo completo para conferência. Gerado em ${nowFormatted()}.")
        return sb.toString()
    }

    fun buildPartnerCsv(
        attendances: List<PartnerServiceAttendance>,
        competenceMonth: String,
        scopeLabel: String,
        managerName: String,
        includeFinance: Boolean
    ): String {
        val summary = summarizePartnerAttendances(attendances)
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine("Centro Integrado Treinando Bem;Dashboard & Planilha Mensal de Serviços Terceiros")
        sb.appendLine(
            "Competência;${csvEscape(competenceMonth)};Escopo;${csvEscape(scopeLabel)};Gestor;${csvEscape(managerName)};Gerado em;${csvEscape(nowFormatted())}"
        )
        sb.appendLine(
            buildList {
                add("Total Atendimentos")
                add(summary.totalAttendances.toString())
                add("Profissionais")
                add(summary.uniqueProviders.toString())
                add("Clientes")
                add(summary.uniqueClients.toString())
                if (includeFinance) {
                    add("Faturamento Bruto")
                    add(formatCentsBrl(summary.totalGrossCents))
                    add("Repasse Treinando Bem")
                    add(formatCentsBrl(summary.totalStudioFeeCents))
                    add("Líquido Parceiros")
                    add(formatCentsBrl(summary.totalProviderNetCents))
                    add("Repasse Acertado")
                    add(formatCentsBrl(summary.settledStudioFeeCents))
                    add("Repasse Pendente")
                    add(formatCentsBrl(summary.pendingStudioFeeCents))
                }
            }.joinToString(";") { csvEscape(it) }
        )

        sb.appendLine()
        sb.appendLine("RESUMO POR SERVIÇO / MODALIDADE")
        val serviceHeaders = buildList {
            add("Serviço")
            add("Atendimentos")
            add("Participação (%)")
            if (includeFinance) {
                add("Valor Bruto")
                add("Repasse Treinando Bem")
                add("Líquido Parceiro")
            }
        }
        sb.appendLine(serviceHeaders.joinToString(";") { csvEscape(it) })
        summary.byService.forEach { svc ->
            val row = buildList {
                add(svc.serviceType.label)
                add(svc.count.toString())
                add("${svc.sharePercentOfAttendances}%")
                if (includeFinance) {
                    add(formatCentsBrl(svc.grossCents))
                    add(formatCentsBrl(svc.studioFeeCents))
                    add(formatCentsBrl(svc.providerNetCents))
                }
            }
            sb.appendLine(row.joinToString(";") { csvEscape(it) })
        }

        sb.appendLine()
        sb.appendLine("CONSOLIDAÇÃO POR PROFISSIONAL TERCEIRO")
        val providerHeaders = buildList {
            add("Profissional / Parceiro")
            add("Serviço Principal")
            add("Atendimentos")
            if (includeFinance) {
                add("Valor Bruto")
                add("Repasse Treinando Bem")
                add("Líquido Parceiro")
                add("Pendente Espaço")
                add("Acertado Espaço")
            }
        }
        sb.appendLine(providerHeaders.joinToString(";") { csvEscape(it) })
        summary.byProvider.forEach { prov ->
            val row = buildList {
                add(prov.providerName)
                add(prov.primaryService.label)
                add(prov.count.toString())
                if (includeFinance) {
                    add(formatCentsBrl(prov.grossCents))
                    add(formatCentsBrl(prov.studioFeeCents))
                    add(formatCentsBrl(prov.providerNetCents))
                    add(formatCentsBrl(prov.pendingFeeCents))
                    add(formatCentsBrl(prov.settledFeeCents))
                }
            }
            sb.appendLine(row.joinToString(";") { csvEscape(it) })
        }

        sb.appendLine()
        sb.appendLine("DETALHAMENTO DOS ATENDIMENTOS")
        val detailHeaders = buildList {
            add("Data")
            add("Horário")
            add("Competência")
            add("Serviço")
            add("Profissional / Parceiro")
            add("Cliente / Aluno")
            add("Espaço / Sala")
            if (includeFinance) {
                add("Valor Bruto")
                add("% Espaço")
                add("Repasse Treinando Bem")
                add("Líquido Parceiro")
                add("Status Acerto")
            }
            add("Observações")
        }
        sb.appendLine(detailHeaders.joinToString(";") { csvEscape(it) })
        attendances.forEach { item ->
            val row = buildList {
                add(item.serviceDate.ifBlank { "-" })
                add(item.timeSlot.ifBlank { "-" })
                add(item.competenceMonth.ifBlank { "-" })
                add(PartnerServiceType.fromRaw(item.serviceType).label)
                add(item.providerName)
                add(item.clientName)
                add(item.roomOrSpace.ifBlank { "-" })
                if (includeFinance) {
                    add(formatCentsBrl(item.grossAmountCents))
                    add("${item.studioSharePercent}%")
                    add(formatCentsBrl(item.studioFeeCents))
                    add(formatCentsBrl(item.providerNetCents))
                    add(PartnerSettlementStatus.fromRaw(item.settlementStatus).label)
                }
                add(item.notes.ifBlank { "-" })
            }
            sb.appendLine(row.joinToString(";") { csvEscape(it) })
        }
        return sb.toString()
    }

    fun writeCsvToUri(
        context: Context,
        uri: Uri,
        attendances: List<PartnerServiceAttendance>,
        competenceMonth: String,
        scopeLabel: String,
        managerName: String,
        includeFinance: Boolean
    ): Result<Unit> = runCatching {
        val csv = buildPartnerCsv(attendances, competenceMonth, scopeLabel, managerName, includeFinance)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(csv.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Não foi possível gravar a planilha CSV.")
    }

    fun writePdfToUri(
        context: Context,
        uri: Uri,
        attendances: List<PartnerServiceAttendance>,
        competenceMonth: String,
        scopeLabel: String,
        managerName: String,
        includeFinance: Boolean
    ): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            writePartnerPdfToStream(out, attendances, competenceMonth, scopeLabel, managerName, includeFinance)
        } ?: error("Não foi possível gravar o relatório PDF.")
    }

    fun createShareableReportFile(
        context: Context,
        attendances: List<PartnerServiceAttendance>,
        format: ReportFormat,
        competenceMonth: String,
        scopeLabel: String,
        managerName: String,
        includeFinance: Boolean
    ): Result<File> = runCatching {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(reportsDir, defaultFileName(competenceMonth, format))
        FileOutputStream(file).use { out ->
            when (format) {
                ReportFormat.CSV -> {
                    out.write(
                        buildPartnerCsv(attendances, competenceMonth, scopeLabel, managerName, includeFinance)
                            .toByteArray(Charsets.UTF_8)
                    )
                }
                ReportFormat.PDF -> {
                    writePartnerPdfToStream(out, attendances, competenceMonth, scopeLabel, managerName, includeFinance)
                }
            }
            out.flush()
        }
        file
    }

    fun launchWhatsAppShare(
        context: Context,
        file: File,
        format: ReportFormat,
        messageText: String
    ) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val whatsappIntent = Intent(Intent.ACTION_SEND).apply {
            type = format.mimeType
            setPackage("com.whatsapp")
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, messageText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(whatsappIntent)
        } catch (_: ActivityNotFoundException) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = format.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, messageText)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(fallback, "Enviar via WhatsApp / Mensagem"))
        }
    }

    fun launchEmailShare(
        context: Context,
        file: File,
        format: ReportFormat,
        subject: String,
        messageText: String,
        recipientEmail: String = ""
    ) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val emailIntent = Intent(Intent.ACTION_SEND).apply {
            type = format.mimeType
            if (recipientEmail.isNotBlank()) {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(recipientEmail.trim()))
            }
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, messageText)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(emailIntent, "Enviar Relatório por E-mail"))
    }

    fun launchGeneralShare(
        context: Context,
        file: File,
        format: ReportFormat,
        subject: String,
        messageText: String
    ) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = format.mimeType
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, messageText)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Compartilhar Relatório de Terceiros"))
    }

    private fun writePartnerPdfToStream(
        outputStream: OutputStream,
        attendances: List<PartnerServiceAttendance>,
        competenceMonth: String,
        scopeLabel: String,
        managerName: String,
        includeFinance: Boolean
    ) {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 32f
        val contentWidth = pageWidth - margin * 2
        val summary = summarizePartnerAttendances(attendances)

        val pdf = PdfDocument()
        try {
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 15.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                textSize = 9.2f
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
            val bgHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
            val emeraldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#10B981") }
            val cobaltPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2563EB") }
            val amberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D97706") }
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0") }
            val summaryBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F1F5F9") }
            val evenRowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC") }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }

            var pageNumber = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas: Canvas = page.canvas

            fun drawHeader(c: Canvas, isFirstPage: Boolean): Float {
                c.drawRoundRect(RectF(margin, 24f, pageWidth - margin, 94f), 12f, 12f, bgHeaderPaint)
                c.drawRoundRect(RectF(margin, 24f, margin + 6f, 94f), 4f, 4f, emeraldPaint)
                c.drawText("CENTRO INTEGRADO TREINANDO BEM", margin + 18f, 44f, brandBadgePaint)
                c.drawText("Dashboard Mensal — Serviços Terceiros ($competenceMonth)", margin + 18f, 62f, titlePaint)
                c.drawText(
                    "Gestor: $managerName  •  Filtro: $scopeLabel  •  Emissão: ${nowFormatted()}".take(88),
                    margin + 18f,
                    80f,
                    subTitlePaint
                )

                var y = 108f
                if (isFirstPage) {
                    val boxH = if (includeFinance) 76f else 52f
                    c.drawRoundRect(RectF(margin, y, pageWidth - margin, y + boxH), 10f, 10f, summaryBoxPaint)
                    c.drawRoundRect(RectF(margin, y, pageWidth - margin, y + boxH), 10f, 10f, borderPaint)

                    c.drawText("Indicadores Consolidados do Período", margin + 12f, y + 17f, sectionPaint)
                    c.drawText(
                        "Atendimentos: ${summary.totalAttendances}   |   Profissionais Parceiros: ${summary.uniqueProviders}   |   Clientes Atendidos: ${summary.uniqueClients}",
                        margin + 12f,
                        y + 34f,
                        bodyBoldPaint
                    )
                    if (includeFinance) {
                        c.drawText(
                            "Bruto Gerado: ${formatCentsBrl(summary.totalGrossCents)}   |   Repasse Treinando Bem: ${formatCentsBrl(summary.totalStudioFeeCents)}   |   Líquido Parceiros: ${formatCentsBrl(summary.totalProviderNetCents)}",
                            margin + 12f,
                            y + 50f,
                            bodyBoldPaint
                        )
                        c.drawText(
                            "Acertado: ${formatCentsBrl(summary.settledStudioFeeCents)} (${summary.settledAttendancesCount})   |   Pendente de Acerto: ${formatCentsBrl(summary.pendingStudioFeeCents)} (${summary.pendingAttendancesCount})",
                            margin + 12f,
                            y + 65f,
                            bodyPaint
                        )
                    }
                    y += boxH + 14f

                    if (summary.byService.isNotEmpty()) {
                        c.drawText("Distribuição por Serviço (Uso do Espaço)", margin, y + 10f, sectionPaint)
                        y += 18f
                        val maxSvcCount = summary.byService.maxOf { it.count }.coerceAtLeast(1).toFloat()
                        summary.byService.forEachIndexed { idx, svc ->
                            val barFill = when (svc.serviceType) {
                                PartnerServiceType.MASSOTERAPIA -> emeraldPaint
                                PartnerServiceType.TREINO_FUNCIONAL -> cobaltPaint
                                PartnerServiceType.MUSCULACAO -> amberPaint
                                PartnerServiceType.OUTROS -> bgHeaderPaint
                            }
                            val lineInfo = if (includeFinance) {
                                "${svc.serviceType.label}: ${svc.count} atend. (${svc.sharePercentOfAttendances}%)  •  Bruto ${formatCentsBrl(svc.grossCents)}  •  Repasse ${formatCentsBrl(svc.studioFeeCents)}"
                            } else {
                                "${svc.serviceType.label}: ${svc.count} atendimento(s) (${svc.sharePercentOfAttendances}%)"
                            }
                            c.drawText(lineInfo.take(92), margin, y + 10f, bodyPaint)
                            val barTop = y + 14f
                            c.drawRoundRect(RectF(margin, barTop, pageWidth - margin, barTop + 7f), 3.5f, 3.5f, trackPaint)
                            val fillWidth = (contentWidth * (svc.count / maxSvcCount)).coerceAtLeast(10f)
                            c.drawRoundRect(RectF(margin, barTop, margin + fillWidth, barTop + 7f), 3.5f, 3.5f, barFill)
                            y += 28f
                            if (idx == summary.byService.lastIndex) y += 6f
                        }
                    }
                }
                return y
            }

            fun drawFooter(c: Canvas, pageNum: Int) {
                c.drawText(
                    "Centro Integrado Treinando Bem — Serviços Terceiros ($competenceMonth) • Página $pageNum",
                    margin,
                    pageHeight - 20f,
                    mutedPaint
                )
            }

            fun startNewPage(): Float {
                drawFooter(canvas, pageNumber)
                pdf.finishPage(page)
                pageNumber += 1
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                return drawHeader(canvas, isFirstPage = false)
            }

            var cursorY = drawHeader(canvas, isFirstPage = true)

            if (summary.byProvider.isNotEmpty()) {
                if (cursorY + 34f > pageHeight - 40f) cursorY = startNewPage()
                canvas.drawText("Consolidação Mensal por Profissional Parceiro", margin, cursorY + 12f, sectionPaint)
                cursorY += 20f

                summary.byProvider.forEachIndexed { idx, prov ->
                    val rowH = 34f
                    if (cursorY + rowH > pageHeight - 40f) cursorY = startNewPage()
                    val rect = RectF(margin, cursorY, pageWidth - margin, cursorY + rowH - 4f)
                    if (idx % 2 == 0) canvas.drawRoundRect(rect, 6f, 6f, evenRowPaint)
                    canvas.drawRoundRect(rect, 6f, 6f, borderPaint)

                    canvas.drawText(
                        "${prov.providerName.take(32)}  •  ${prov.primaryService.label} (${prov.count} atend.)",
                        margin + 10f,
                        cursorY + 13f,
                        bodyBoldPaint
                    )
                    if (includeFinance) {
                        val rightStat = if (prov.pendingCount == 0) "ACERTADO" else "${prov.pendingCount} PENDENTE(S)"
                        val statColor = if (prov.pendingCount == 0) Color.parseColor("#059669") else Color.parseColor("#D97706")
                        val statPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = statColor
                            textSize = 8f
                            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        }
                        val w = statPaint.measureText(rightStat)
                        canvas.drawText(rightStat, margin + contentWidth - w - 10f, cursorY + 13f, statPaint)
                        canvas.drawText(
                            "Bruto: ${formatCentsBrl(prov.grossCents)}   |   Repasse Espaço: ${formatCentsBrl(prov.studioFeeCents)}   |   Líquido Parceiro: ${formatCentsBrl(prov.providerNetCents)}",
                            margin + 10f,
                            cursorY + 25f,
                            mutedPaint
                        )
                    }
                    cursorY += rowH
                }
                cursorY += 10f
            }

            if (cursorY + 30f > pageHeight - 40f) cursorY = startNewPage()
            canvas.drawText("Detalhamento dos Atendimentos (${attendances.size})", margin, cursorY + 12f, sectionPaint)
            cursorY += 20f

            if (attendances.isEmpty()) {
                canvas.drawText("Nenhum atendimento registrado para o filtro selecionado.", margin, cursorY + 14f, bodyPaint)
            } else {
                attendances.forEachIndexed { index, item ->
                    val rowH = if (item.notes.isNotBlank()) 46f else 36f
                    if (cursorY + rowH > pageHeight - 40f) cursorY = startNewPage()

                    val rect = RectF(margin, cursorY, pageWidth - margin, cursorY + rowH - 4f)
                    if (index % 2 == 0) canvas.drawRoundRect(rect, 6f, 6f, evenRowPaint)
                    canvas.drawRoundRect(rect, 6f, 6f, borderPaint)

                    val svcLabel = PartnerServiceType.fromRaw(item.serviceType).label
                    val datePart = listOf(item.serviceDate, item.timeSlot).filter { it.isNotBlank() }.joinToString(" ")
                    canvas.drawText(
                        "$datePart  •  $svcLabel  •  Prof.: ${item.providerName}".take(62),
                        margin + 10f,
                        cursorY + 13f,
                        bodyBoldPaint
                    )
                    if (includeFinance) {
                        val isSettled = item.settlementStatus == PartnerSettlementStatus.ACERTADO.name
                        val statusTag = if (isSettled) "ACERTADO" else "PENDENTE"
                        val feeText = "Espaço: ${formatCentsBrl(item.studioFeeCents)} ($statusTag)"
                        val feePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = if (isSettled) Color.parseColor("#059669") else Color.parseColor("#D97706")
                            textSize = 8.5f
                            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        }
                        val feeW = feePaint.measureText(feeText)
                        canvas.drawText(feeText, margin + contentWidth - feeW - 10f, cursorY + 13f, feePaint)
                    }

                    val line2 = if (includeFinance) {
                        "Cliente: ${item.clientName}  •  Local: ${item.roomOrSpace.ifBlank { "-" }}  •  Bruto: ${formatCentsBrl(item.grossAmountCents)} (${item.studioSharePercent}%)"
                    } else {
                        "Cliente: ${item.clientName}  •  Local: ${item.roomOrSpace.ifBlank { "-" }}"
                    }
                    canvas.drawText(line2.take(94), margin + 10f, cursorY + 25f, mutedPaint)

                    if (item.notes.isNotBlank()) {
                        canvas.drawText("Obs.: ${item.notes}".take(94), margin + 10f, cursorY + 36f, bodyPaint)
                    }
                    cursorY += rowH
                }
            }

            drawFooter(canvas, pageNumber)
            pdf.finishPage(page)
            pdf.writeTo(outputStream)
        } finally {
            pdf.close()
        }
    }
}
