import {
  addDoc,
  collection,
  doc,
  serverTimestamp,
  updateDoc,
  writeBatch,
} from 'firebase/firestore'
import { requireFirestore } from '../firebase'
import {
  formatBRL,
  PARTNER_SERVICES,
  PAYMENT_METHODS,
  partnerServiceInfo,
  partnerServiceLabel,
} from '../types'
import type {
  PartnerServiceAttendance,
  PartnerServiceCode,
} from '../types'

export type PaymentMethodCode = (typeof PAYMENT_METHODS)[number][0]
export type PartnerReportFormat = 'pdf' | 'csv'

export interface PartnerServiceBreakdown {
  serviceType: PartnerServiceCode
  label: string
  shortLabel: string
  count: number
  grossCents: number
  studioFeeCents: number
  providerNetCents: number
  sharePercentOfAttendances: number
}

export interface PartnerProviderBreakdown {
  providerName: string
  primaryService: PartnerServiceCode
  primaryServiceLabel: string
  primaryServiceShortLabel: string
  count: number
  grossCents: number
  studioFeeCents: number
  providerNetCents: number
  pendingCount: number
  pendingFeeCents: number
  settledFeeCents: number
}

export interface PartnerMonthlySummary {
  totalAttendances: number
  uniqueProviders: number
  uniqueClients: number
  totalGrossCents: number
  totalStudioFeeCents: number
  totalProviderNetCents: number
  pendingStudioFeeCents: number
  settledStudioFeeCents: number
  pendingAttendancesCount: number
  settledAttendancesCount: number
  byService: PartnerServiceBreakdown[]
  byProvider: PartnerProviderBreakdown[]
}

export interface PartnerAttendanceInput {
  providerName: string
  serviceType: PartnerServiceCode
  clientName: string
  serviceDate: string
  competenceMonth: string
  timeSlot: string
  roomOrSpace: string
  grossAmountCents: number
  studioSharePercent: number
  studioFeeCents: number
  settlementStatus: string
  notes: string
}

export function providerNetCents(item: Pick<PartnerServiceAttendance, 'grossAmountCents' | 'studioFeeCents'>): number {
  return Math.max(0, item.grossAmountCents - item.studioFeeCents)
}

export function isSettled(item: Pick<PartnerServiceAttendance, 'settlementStatus'>): boolean {
  return item.settlementStatus === 'ACERTADO'
}

export function summarizePartnerAttendances(
  attendances: PartnerServiceAttendance[],
): PartnerMonthlySummary {
  const totalCount = attendances.length
  const totalGross = attendances.reduce((sum, item) => sum + item.grossAmountCents, 0)
  const totalStudioFee = attendances.reduce((sum, item) => sum + item.studioFeeCents, 0)
  const totalProviderNet = attendances.reduce((sum, item) => sum + providerNetCents(item), 0)

  const pendingItems = attendances.filter((item) => !isSettled(item))
  const settledItems = attendances.filter((item) => isSettled(item))

  const byService = PARTNER_SERVICES.map(([code, label, shortLabel]) => {
    const group = attendances.filter((item) => item.serviceType === code)
    const pct = totalCount > 0 ? Math.min(100, Math.max(0, Math.floor((group.length * 100) / totalCount))) : 0
    return {
      serviceType: code,
      label,
      shortLabel,
      count: group.length,
      grossCents: group.reduce((sum, item) => sum + item.grossAmountCents, 0),
      studioFeeCents: group.reduce((sum, item) => sum + item.studioFeeCents, 0),
      providerNetCents: group.reduce((sum, item) => sum + providerNetCents(item), 0),
      sharePercentOfAttendances: pct,
    }
  })
    .filter((item) => item.count > 0)
    .sort((a, b) => b.count - a.count)

  const providerGroups = new Map<string, PartnerServiceAttendance[]>()
  for (const item of attendances) {
    const key = item.providerName.trim().toLowerCase()
    const group = providerGroups.get(key)
    if (group) group.push(item)
    else providerGroups.set(key, [item])
  }

  const byProvider: PartnerProviderBreakdown[] = Array.from(providerGroups.values())
    .map((items) => {
      const displayProvider = items[0]?.providerName.trim() ?? ''
      const serviceCounts = new Map<PartnerServiceCode, number>()
      for (const item of items) {
        const code = partnerServiceInfo(item.serviceType)[0]
        serviceCounts.set(code, (serviceCounts.get(code) ?? 0) + 1)
      }
      let primaryService: PartnerServiceCode = PARTNER_SERVICES[0][0]
      let primaryCount = -1
      for (const [code, count] of serviceCounts) {
        if (count > primaryCount) {
          primaryService = code
          primaryCount = count
        }
      }
      const pending = items.filter((item) => !isSettled(item))
      const settled = items.filter((item) => isSettled(item))
      const info = partnerServiceInfo(primaryService)
      return {
        providerName: displayProvider,
        primaryService,
        primaryServiceLabel: info[1],
        primaryServiceShortLabel: info[2],
        count: items.length,
        grossCents: items.reduce((sum, item) => sum + item.grossAmountCents, 0),
        studioFeeCents: items.reduce((sum, item) => sum + item.studioFeeCents, 0),
        providerNetCents: items.reduce((sum, item) => sum + providerNetCents(item), 0),
        pendingCount: pending.length,
        pendingFeeCents: pending.reduce((sum, item) => sum + item.studioFeeCents, 0),
        settledFeeCents: settled.reduce((sum, item) => sum + item.studioFeeCents, 0),
      }
    })
    .sort((a, b) => b.count - a.count || a.providerName.localeCompare(b.providerName, 'pt-BR'))

  const uniqueClients = new Set(
    attendances
      .map((item) => item.clientName.trim().toLowerCase())
      .filter(Boolean),
  ).size

  return {
    totalAttendances: totalCount,
    uniqueProviders: byProvider.length,
    uniqueClients,
    totalGrossCents: totalGross,
    totalStudioFeeCents: totalStudioFee,
    totalProviderNetCents: totalProviderNet,
    pendingStudioFeeCents: pendingItems.reduce((sum, item) => sum + item.studioFeeCents, 0),
    settledStudioFeeCents: settledItems.reduce((sum, item) => sum + item.studioFeeCents, 0),
    pendingAttendancesCount: pendingItems.length,
    settledAttendancesCount: settledItems.length,
    byService,
    byProvider,
  }
}

export function currentCompetenceMonth(date = new Date()): string {
  return `${String(date.getMonth() + 1).padStart(2, '0')}/${date.getFullYear()}`
}

export function currentBrDate(date = new Date()): string {
  return `${String(date.getDate()).padStart(2, '0')}/${String(date.getMonth() + 1).padStart(2, '0')}/${date.getFullYear()}`
}

export function deriveCompetenceMonth(dateStr: string): string {
  const match = dateStr.trim().match(/^(\d{1,2})\/(\d{1,2})\/(\d{4})$/)
  return match ? `${match[2].padStart(2, '0')}/${match[3]}` : ''
}

export function formatCentsInput(cents: number): string {
  return cents > 0 ? (cents / 100).toFixed(2).replace('.', ',') : ''
}

export function parseBrlInputToCents(raw: string): number | null {
  const sanitized = raw.trim().replace(/R\$/g, '').replace(/\s/g, '')
  if (!sanitized) return null
  const text = sanitized.includes(',') && sanitized.includes('.')
    ? sanitized.replace(/\./g, '').replace(',', '.')
    : sanitized.replace(',', '.')
  const value = Number(text)
  if (!Number.isFinite(value) || value < 0) return null
  return Math.round(value * 100)
}

export function clampInt(value: number, min: number, max: number): number {
  if (!Number.isFinite(value)) return min
  return Math.min(max, Math.max(min, Math.round(value)))
}

export function feeFromPercent(grossCents: number, sharePercent: number): number {
  return Math.round((grossCents * sharePercent) / 100)
}

export function percentFromFee(grossCents: number, feeCents: number): number {
  if (grossCents <= 0) return 0
  return clampInt((feeCents * 100) / grossCents, 0, 100)
}

function requireCleanAttendance(input: PartnerAttendanceInput): {
  cleanProvider: string
  cleanClient: string
  cleanDate: string
  cleanMonth: string
  cleanTime: string
  cleanRoom: string
  cleanNotes: string
  serviceType: PartnerServiceCode
} {
  const info = partnerServiceInfo(input.serviceType)
  const cleanProvider = input.providerName.trim().slice(0, 80)
  const cleanClient = input.clientName.trim().slice(0, 80)
  const cleanDate = input.serviceDate.trim().slice(0, 20)
  const cleanMonth = input.competenceMonth.trim().slice(0, 16)
  if (!cleanProvider) throw new Error('Informe o profissional/parceiro terceiro.')
  if (!cleanClient) throw new Error('Informe o cliente ou aluno atendido.')
  if (cleanDate.length < 4) throw new Error('Informe a data do atendimento.')
  if (cleanMonth.length < 4) throw new Error('Informe a competência (mm/aaaa).')
  return {
    cleanProvider,
    cleanClient,
    cleanDate,
    cleanMonth,
    cleanTime: input.timeSlot.trim().slice(0, 20),
    cleanRoom: (input.roomOrSpace.trim() || info[3]).slice(0, 40),
    cleanNotes: input.notes.trim().slice(0, 300),
    serviceType: info[0],
  }
}

export async function savePartnerAttendance(
  ownerUid: string,
  id: string | undefined,
  input: PartnerAttendanceInput,
  canEditFinance: boolean,
): Promise<void> {
  const clean = requireCleanAttendance(input)
  const info = partnerServiceInfo(clean.serviceType)
  const records = collection(requireFirestore(), 'users', ownerUid, 'partner_attendances')

  if (!id) {
    const grossCents = canEditFinance ? clampInt(input.grossAmountCents, 0, 100_000_000) : 0
    const sharePercent = canEditFinance
      ? clampInt(input.studioSharePercent, 0, 100)
      : info[4]
    const feeCents = canEditFinance ? clampInt(input.studioFeeCents, 0, 100_000_000) : 0
    const settlement = canEditFinance && input.settlementStatus === 'ACERTADO'
      ? 'ACERTADO'
      : 'PENDENTE'
    await addDoc(records, {
      userId: ownerUid,
      providerName: clean.cleanProvider,
      serviceType: clean.serviceType,
      clientName: clean.cleanClient,
      serviceDate: clean.cleanDate,
      competenceMonth: clean.cleanMonth,
      timeSlot: clean.cleanTime,
      roomOrSpace: clean.cleanRoom,
      grossAmountCents: grossCents,
      studioSharePercent: sharePercent,
      studioFeeCents: feeCents,
      settlementStatus: settlement,
      notes: clean.cleanNotes,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
    return
  }

  const basePayload = {
    providerName: clean.cleanProvider,
    serviceType: clean.serviceType,
    clientName: clean.cleanClient,
    serviceDate: clean.cleanDate,
    competenceMonth: clean.cleanMonth,
    timeSlot: clean.cleanTime,
    roomOrSpace: clean.cleanRoom,
    notes: clean.cleanNotes,
    updatedAt: serverTimestamp(),
  }
  const payload = canEditFinance
    ? {
        ...basePayload,
        grossAmountCents: clampInt(input.grossAmountCents, 0, 100_000_000),
        studioSharePercent: clampInt(input.studioSharePercent, 0, 100),
        studioFeeCents: clampInt(input.studioFeeCents, 0, 100_000_000),
        settlementStatus: input.settlementStatus === 'ACERTADO' ? 'ACERTADO' : 'PENDENTE',
      }
    : basePayload
  await updateDoc(doc(records, id), payload)
}

export async function togglePartnerSettlement(
  ownerUid: string,
  attendance: PartnerServiceAttendance,
): Promise<string> {
  const next = isSettled(attendance) ? 'PENDENTE' : 'ACERTADO'
  await updateDoc(doc(requireFirestore(), 'users', ownerUid, 'partner_attendances', attendance.id), {
    settlementStatus: next,
    updatedAt: serverTimestamp(),
  })
  return next
}

export async function settlePartnerMonthBatch(
  ownerUid: string,
  attendances: PartnerServiceAttendance[],
  competenceMonth: string,
  providerFilter: string | null,
  recordInCashFlow: boolean,
  paymentMethod: PaymentMethodCode,
): Promise<number> {
  const month = competenceMonth.trim().slice(0, 16)
  const providerKey = providerFilter?.trim().toLowerCase() ?? ''
  const targets = attendances
    .filter((item) =>
      Boolean(item.id) &&
      item.competenceMonth.trim().toLowerCase() === month.toLowerCase() &&
      item.settlementStatus === 'PENDENTE' &&
      (!providerKey || item.providerName.trim().toLowerCase() === providerKey),
    )
    .slice(0, 400)
  if (!targets.length) return 0

  const db = requireFirestore()
  const batch = writeBatch(db)
  const records = collection(db, 'users', ownerUid, 'partner_attendances')
  for (const item of targets) {
    batch.update(doc(records, item.id), {
      settlementStatus: 'ACERTADO',
      updatedAt: serverTimestamp(),
    })
  }

  const totalStudioFee = Math.min(
    targets.reduce((sum, item) => sum + item.studioFeeCents, 0),
    100_000_000,
  )
  if (recordInCashFlow && totalStudioFee > 0) {
    const labelTarget = providerFilter?.trim() || 'Parceiros Terceiros'
    const validMethod = PAYMENT_METHODS.some(([code]) => code === paymentMethod)
      ? paymentMethod
      : 'PIX'
    const txRef = doc(collection(db, 'users', ownerUid, 'transactions'))
    batch.set(txRef, {
      userId: ownerUid,
      title: `Repasse ${month} - ${labelTarget}`.slice(0, 100),
      category: 'OUTRO',
      type: 'RECEITA',
      amountCents: totalStudioFee,
      status: 'PAGO',
      paymentMethod: validMethod,
      studentName: labelTarget.slice(0, 80),
      dueDate: '',
      competenceMonth: month,
      notes: `Fechamento de ${targets.length} atendimento(s) de terceiros`.slice(0, 300),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  }

  await batch.commit()
  return targets.length
}

function reportNowFormatted(date = new Date()): string {
  const day = String(date.getDate()).padStart(2, '0')
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const hours = String(date.getHours()).padStart(2, '0')
  const minutes = String(date.getMinutes()).padStart(2, '0')
  return `${day}/${month}/${date.getFullYear()} às ${hours}:${minutes}`
}

function csvEscape(value: string): string {
  const clean = value.replace(/\r\n/g, ' ').replace(/\n/g, ' ').trim()
  return `"${clean.replace(/"/g, '""')}"`
}

export function buildStructuredShareMessage(
  attendances: PartnerServiceAttendance[],
  competenceMonth: string,
  scopeLabel: string,
  managerName: string,
  includeFinance: boolean,
  forWhatsApp: boolean,
): string {
  const summary = summarizePartnerAttendances(attendances)
  const b = forWhatsApp ? '*' : ''
  const lines: string[] = []
  lines.push(`${b}CENTRO INTEGRADO TREINANDO BEM${b}`)
  lines.push(`Relatório Mensal de Serviços Terceiros — ${competenceMonth}`)
  lines.push(`Escopo: ${scopeLabel} | Gestor: ${managerName}`)
  lines.push('--------------------------------')
  lines.push(`${b}RESUMO DO DASHBOARD${b}`)
  lines.push(`• Atendimentos: ${summary.totalAttendances}`)
  lines.push(`• Profissionais ativos: ${summary.uniqueProviders} | Clientes atendidos: ${summary.uniqueClients}`)
  if (includeFinance) {
    lines.push(`• Faturamento Bruto: ${formatBRL(summary.totalGrossCents)}`)
    lines.push(`• Repasse Treinando Bem: ${formatBRL(summary.totalStudioFeeCents)}`)
    lines.push(`• Líquido Parceiros: ${formatBRL(summary.totalProviderNetCents)}`)
    lines.push(`• Status Repasse: ${formatBRL(summary.settledStudioFeeCents)} acertado | ${formatBRL(summary.pendingStudioFeeCents)} pendente`)
  }

  if (summary.byService.length) {
    lines.push('')
    lines.push(`${b}POR MODALIDADE / ESPAÇO${b}`)
    for (const svc of summary.byService) {
      if (includeFinance) {
        lines.push(`• ${svc.label}: ${svc.count} atend. (${svc.sharePercentOfAttendances}%) | Bruto ${formatBRL(svc.grossCents)} | Repasse ${formatBRL(svc.studioFeeCents)}`)
      } else {
        lines.push(`• ${svc.label}: ${svc.count} atend. (${svc.sharePercentOfAttendances}%)`)
      }
    }
  }

  if (summary.byProvider.length) {
    lines.push('')
    lines.push(`${b}CONSOLIDAÇÃO POR PARCEIRO${b}`)
    for (const prov of summary.byProvider) {
      if (includeFinance) {
        const statusHint = prov.pendingCount === 0 ? 'Tudo acertado' : `${prov.pendingCount} pendente(s)`
        lines.push(`• ${prov.providerName} (${prov.primaryServiceShortLabel}): ${prov.count}x | Bruto ${formatBRL(prov.grossCents)} | Espaço ${formatBRL(prov.studioFeeCents)} | Líq. ${formatBRL(prov.providerNetCents)} [${statusHint}]`)
      } else {
        lines.push(`• ${prov.providerName} (${prov.primaryServiceShortLabel}): ${prov.count} atendimento(s)`)
      }
    }
  }

  lines.push('')
  lines.push(`Segue anexo o arquivo completo para conferência. Gerado em ${reportNowFormatted()}.`)
  return lines.join('\n')
}

export function buildPartnerCsv(
  attendances: PartnerServiceAttendance[],
  competenceMonth: string,
  scopeLabel: string,
  managerName: string,
  includeFinance: boolean,
): string {
  const summary = summarizePartnerAttendances(attendances)
  const rows: string[] = []
  const addRow = (...cells: (string | number)[]) => {
    rows.push(cells.map((cell) => csvEscape(String(cell))).join(';'))
  }

  rows.push('Centro Integrado Treinando Bem;Dashboard & Planilha Mensal de Serviços Terceiros')
  addRow('Competência', competenceMonth, 'Escopo', scopeLabel, 'Gestor', managerName, 'Gerado em', reportNowFormatted())
  addRow(
    'Total Atendimentos', summary.totalAttendances,
    'Profissionais', summary.uniqueProviders,
    'Clientes', summary.uniqueClients,
  )
  if (includeFinance) {
    addRow(
      'Faturamento Bruto', formatBRL(summary.totalGrossCents),
      'Repasse Treinando Bem', formatBRL(summary.totalStudioFeeCents),
      'Líquido Parceiros', formatBRL(summary.totalProviderNetCents),
      'Repasse Acertado', formatBRL(summary.settledStudioFeeCents),
      'Repasse Pendente', formatBRL(summary.pendingStudioFeeCents),
    )
  }

  rows.push('')
  rows.push('RESUMO POR SERVIÇO / MODALIDADE')
  if (includeFinance) {
    addRow('Serviço', 'Atendimentos', 'Participação (%)', 'Valor Bruto', 'Repasse Treinando Bem', 'Líquido Parceiro')
  } else {
    addRow('Serviço', 'Atendimentos', 'Participação (%)')
  }
  for (const svc of summary.byService) {
    if (includeFinance) {
      addRow(svc.label, svc.count, `${svc.sharePercentOfAttendances}%`, formatBRL(svc.grossCents), formatBRL(svc.studioFeeCents), formatBRL(svc.providerNetCents))
    } else {
      addRow(svc.label, svc.count, `${svc.sharePercentOfAttendances}%`)
    }
  }

  rows.push('')
  rows.push('CONSOLIDAÇÃO POR PROFISSIONAL TERCEIRO')
  if (includeFinance) {
    addRow('Profissional / Parceiro', 'Serviço Principal', 'Atendimentos', 'Valor Bruto', 'Repasse Treinando Bem', 'Líquido Parceiro', 'Pendente Espaço', 'Acertado Espaço')
  } else {
    addRow('Profissional / Parceiro', 'Serviço Principal', 'Atendimentos')
  }
  for (const prov of summary.byProvider) {
    if (includeFinance) {
      addRow(prov.providerName, prov.primaryServiceLabel, prov.count, formatBRL(prov.grossCents), formatBRL(prov.studioFeeCents), formatBRL(prov.providerNetCents), formatBRL(prov.pendingFeeCents), formatBRL(prov.settledFeeCents))
    } else {
      addRow(prov.providerName, prov.primaryServiceLabel, prov.count)
    }
  }

  rows.push('')
  rows.push('DETALHAMENTO DOS ATENDIMENTOS')
  if (includeFinance) {
    addRow('Data', 'Horário', 'Competência', 'Serviço', 'Profissional / Parceiro', 'Cliente / Aluno', 'Espaço / Sala', 'Valor Bruto', '% Espaço', 'Repasse Treinando Bem', 'Líquido Parceiro', 'Status Acerto', 'Observações')
  } else {
    addRow('Data', 'Horário', 'Competência', 'Serviço', 'Profissional / Parceiro', 'Cliente / Aluno', 'Espaço / Sala', 'Observações')
  }
  for (const item of attendances) {
    const base = [
      item.serviceDate || '-',
      item.timeSlot || '-',
      item.competenceMonth || '-',
      partnerServiceLabel(item.serviceType),
      item.providerName,
      item.clientName,
      item.roomOrSpace || '-',
    ]
    if (includeFinance) {
      addRow(
        ...base,
        formatBRL(item.grossAmountCents),
        `${item.studioSharePercent}%`,
        formatBRL(item.studioFeeCents),
        formatBRL(providerNetCents(item)),
        isSettled(item) ? 'Acertado' : 'Pendente',
        item.notes || '-',
      )
    } else {
      addRow(...base, item.notes || '-')
    }
  }
  return `\uFEFF${rows.join('\r\n')}\r\n`
}

export function defaultPartnerReportFileName(
  competenceMonth: string,
  format: PartnerReportFormat,
): string {
  const safeMonth = competenceMonth.replace(/\//g, '-').replace(/\s/g, '_') || 'geral'
  const now = new Date()
  const stamp = `${now.getFullYear()}${String(now.getMonth() + 1).padStart(2, '0')}${String(now.getDate()).padStart(2, '0')}_${String(now.getHours()).padStart(2, '0')}${String(now.getMinutes()).padStart(2, '0')}`
  return `terceiros_treinando_bem_${safeMonth}_${stamp}.${format}`
}

function htmlEscape(value: string): string {
  return value
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
}

export function buildPartnerReportHtml(
  attendances: PartnerServiceAttendance[],
  competenceMonth: string,
  scopeLabel: string,
  managerName: string,
  includeFinance: boolean,
): string {
  const summary = summarizePartnerAttendances(attendances)
  const serviceRows = summary.byService.map((svc) => `
    <tr>
      <td>${htmlEscape(svc.label)}</td>
      <td>${svc.count}</td>
      <td>${svc.sharePercentOfAttendances}%</td>
      ${includeFinance ? `<td>${htmlEscape(formatBRL(svc.grossCents))}</td><td>${htmlEscape(formatBRL(svc.studioFeeCents))}</td><td>${htmlEscape(formatBRL(svc.providerNetCents))}</td>` : ''}
    </tr>`).join('')
  const providerRows = summary.byProvider.map((prov) => `
    <tr>
      <td>${htmlEscape(prov.providerName)}</td>
      <td>${htmlEscape(prov.primaryServiceLabel)}</td>
      <td>${prov.count}</td>
      ${includeFinance ? `<td>${htmlEscape(formatBRL(prov.grossCents))}</td><td>${htmlEscape(formatBRL(prov.studioFeeCents))}</td><td>${htmlEscape(formatBRL(prov.providerNetCents))}</td><td>${prov.pendingCount === 0 ? 'Acertado' : `${prov.pendingCount} pendente(s)`}</td>` : ''}
    </tr>`).join('')
  const detailRows = attendances.map((item) => `
    <tr>
      <td>${htmlEscape(item.serviceDate || '-')}${item.timeSlot ? ` • ${htmlEscape(item.timeSlot)}` : ''}</td>
      <td>${htmlEscape(item.competenceMonth || '-')}</td>
      <td>${htmlEscape(partnerServiceLabel(item.serviceType))}</td>
      <td>${htmlEscape(item.providerName)}</td>
      <td>${htmlEscape(item.clientName)}</td>
      <td>${htmlEscape(item.roomOrSpace || '-')}</td>
      ${includeFinance ? `<td>${htmlEscape(formatBRL(item.grossAmountCents))}</td><td>${item.studioSharePercent}%</td><td>${htmlEscape(formatBRL(item.studioFeeCents))}</td><td>${htmlEscape(formatBRL(providerNetCents(item)))}</td><td>${isSettled(item) ? 'Acertado' : 'Pendente'}</td>` : ''}
    </tr>`).join('')

  return `<!doctype html>
<html lang="pt-BR">
<head>
<meta charset="utf-8" />
<title>Fechamento Mensal Treinando Bem (${htmlEscape(competenceMonth)}) — Serviços Terceiros</title>
<style>
  body { font-family: 'Segoe UI', Arial, sans-serif; color: #23332d; margin: 32px; }
  h1 { font-size: 20px; margin: 0 0 4px; }
  h2 { font-size: 14px; margin: 24px 0 8px; color: #205f43; }
  p { margin: 4px 0; font-size: 12px; }
  table { width: 100%; border-collapse: collapse; margin-top: 8px; font-size: 11px; }
  th, td { border: 1px solid #dfe7df; padding: 6px 8px; text-align: left; }
  th { background: #eef5ee; }
  .summary { display: flex; flex-wrap: wrap; gap: 12px; margin-top: 16px; }
  .summary div { border: 1px solid #dfe7df; border-radius: 8px; padding: 10px 14px; min-width: 140px; }
  .summary span { display: block; font-size: 10px; color: #65756d; }
  .summary strong { font-size: 15px; }
</style>
</head>
<body>
  <p style="font-size:10px;letter-spacing:1.4px;color:#65756d;">CENTRO INTEGRADO TREINANDO BEM</p>
  <h1>Relatório Mensal de Serviços Terceiros — ${htmlEscape(competenceMonth)}</h1>
  <p>Escopo: ${htmlEscape(scopeLabel)} | Gestor: ${htmlEscape(managerName)} | Gerado em ${htmlEscape(reportNowFormatted())}</p>
  <div class="summary">
    <div><span>Atendimentos</span><strong>${summary.totalAttendances}</strong></div>
    <div><span>Profissionais ativos</span><strong>${summary.uniqueProviders}</strong></div>
    <div><span>Clientes atendidos</span><strong>${summary.uniqueClients}</strong></div>
    ${includeFinance ? `<div><span>Faturamento bruto</span><strong>${htmlEscape(formatBRL(summary.totalGrossCents))}</strong></div>
    <div><span>Repasse Treinando Bem</span><strong>${htmlEscape(formatBRL(summary.totalStudioFeeCents))}</strong></div>
    <div><span>Líquido parceiros</span><strong>${htmlEscape(formatBRL(summary.totalProviderNetCents))}</strong></div>
    <div><span>Pendente acerto</span><strong>${htmlEscape(formatBRL(summary.pendingStudioFeeCents))}</strong></div>` : ''}
  </div>
  <h2>Resumo por serviço / modalidade</h2>
  <table>
    <thead><tr><th>Serviço</th><th>Atendimentos</th><th>Participação</th>${includeFinance ? '<th>Valor bruto</th><th>Repasse Treinando Bem</th><th>Líquido parceiro</th>' : ''}</tr></thead>
    <tbody>${serviceRows || `<tr><td colspan="${includeFinance ? 6 : 3}">Nenhum atendimento.</td></tr>`}</tbody>
  </table>
  <h2>Consolidação por profissional terceiro</h2>
  <table>
    <thead><tr><th>Profissional / Parceiro</th><th>Serviço principal</th><th>Atendimentos</th>${includeFinance ? '<th>Bruto</th><th>Repasse Treinando Bem</th><th>Líquido parceiro</th><th>Status</th>' : ''}</tr></thead>
    <tbody>${providerRows || `<tr><td colspan="${includeFinance ? 7 : 3}">Nenhum atendimento.</td></tr>`}</tbody>
  </table>
  <h2>Detalhamento dos atendimentos</h2>
  <table>
    <thead><tr><th>Data / horário</th><th>Competência</th><th>Serviço</th><th>Profissional</th><th>Cliente</th><th>Espaço</th>${includeFinance ? '<th>Bruto</th><th>% Espaço</th><th>Repasse Treinando Bem</th><th>Líquido parceiro</th><th>Status</th>' : ''}</tr></thead>
    <tbody>${detailRows || `<tr><td colspan="${includeFinance ? 11 : 6}">Nenhum atendimento.</td></tr>`}</tbody>
  </table>
</body>
</html>`
}

export function downloadTextFile(fileName: string, content: string, mimeType: string): void {
  const blob = new Blob([content], { type: mimeType })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  document.body.appendChild(link)
  link.click()
  link.remove()
  window.setTimeout(() => URL.revokeObjectURL(url), 1000)
}

export function openPrintWindow(html: string): void {
  const win = window.open('', '_blank', 'width=900,height=700')
  if (!win) {
    throw new Error('Permita janelas pop-up para gerar o PDF.')
  }
  win.document.open()
  win.document.write(html)
  win.document.close()
  win.focus()
  window.setTimeout(() => win.print(), 350)
}
