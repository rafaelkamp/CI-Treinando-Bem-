import { useState } from 'react'
import type { FormEvent } from 'react'
import { ErrorBanner, FormField, Modal } from '../components/ui'
import {
  buildPartnerCsv,
  buildPartnerReportHtml,
  buildStructuredShareMessage,
  currentBrDate,
  defaultPartnerReportFileName,
  deriveCompetenceMonth,
  downloadTextFile,
  feeFromPercent,
  formatCentsInput,
  openPrintWindow,
  parseBrlInputToCents,
  percentFromFee,
  summarizePartnerAttendances,
} from '../lib/partners'
import type { PartnerAttendanceInput, PaymentMethodCode } from '../lib/partners'
import {
  formatBRL,
  PARTNER_SERVICES,
  PARTNER_SETTLEMENT_STATUSES,
  PAYMENT_METHODS,
  partnerServiceInfo,
} from '../types'
import type {
  PartnerServiceAttendance,
  PartnerServiceCode,
  Student,
} from '../types'

const QUICK_PERCENTAGES = [0, 20, 25, 30, 40, 50] as const

export function PartnerAttendanceFormModal({
  initial,
  knownProviders,
  students,
  canAccessFinance,
  defaultCompetenceMonth,
  onClose,
  onSubmit,
}: {
  initial: PartnerServiceAttendance | null
  knownProviders: string[]
  students: Student[]
  canAccessFinance: boolean
  defaultCompetenceMonth: string
  onClose: () => void
  onSubmit: (input: PartnerAttendanceInput) => Promise<void>
}) {
  const initialInfo = partnerServiceInfo(initial?.serviceType ?? PARTNER_SERVICES[0][0])
  const [serviceType, setServiceType] = useState<PartnerServiceCode>(initialInfo[0])
  const [providerName, setProviderName] = useState(initial?.providerName ?? '')
  const [clientName, setClientName] = useState(initial?.clientName ?? '')
  const [serviceDate, setServiceDate] = useState(
    initial?.serviceDate?.trim() ? initial.serviceDate : currentBrDate(),
  )
  const [competenceMonth, setCompetenceMonth] = useState(
    initial?.competenceMonth?.trim() ? initial.competenceMonth : defaultCompetenceMonth,
  )
  const [timeSlot, setTimeSlot] = useState(initial?.timeSlot?.trim() ? initial.timeSlot : '14:00')
  const [roomOrSpace, setRoomOrSpace] = useState(
    initial?.roomOrSpace?.trim() ? initial.roomOrSpace : initialInfo[3],
  )
  const [grossText, setGrossText] = useState(formatCentsInput(initial?.grossAmountCents ?? 0))
  const [sharePercent, setSharePercent] = useState<number>(
    initial ? Math.min(100, Math.max(0, initial.studioSharePercent)) : initialInfo[4],
  )
  const [feeText, setFeeText] = useState(formatCentsInput(initial?.studioFeeCents ?? 0))
  const [settlementStatus, setSettlementStatus] = useState(
    initial?.settlementStatus === 'ACERTADO' ? 'ACERTADO' : 'PENDENTE',
  )
  const [notes, setNotes] = useState(initial?.notes ?? '')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const parsedGross = parseBrlInputToCents(grossText) ?? 0
  const parsedFee = parseBrlInputToCents(feeText) ?? 0
  const previewPartnerNet = Math.max(0, parsedGross - parsedFee)
  const currentInfo = partnerServiceInfo(serviceType)

  function changeService(next: PartnerServiceCode) {
    const previousInfo = partnerServiceInfo(serviceType)
    const nextInfo = partnerServiceInfo(next)
    setServiceType(next)
    if (!roomOrSpace.trim() || roomOrSpace === previousInfo[3]) {
      setRoomOrSpace(nextInfo[3])
    }
    if (!initial) {
      setSharePercent(nextInfo[4])
      if (parsedGross > 0) {
        setFeeText(formatCentsInput(feeFromPercent(parsedGross, nextInfo[4])))
      }
    }
  }

  function changeGross(next: string) {
    setGrossText(next)
    const cents = parseBrlInputToCents(next)
    if (cents !== null) {
      setFeeText(formatCentsInput(feeFromPercent(cents, sharePercent)))
    }
  }

  function changeFee(next: string) {
    setFeeText(next)
    const fee = parseBrlInputToCents(next)
    if (fee !== null && parsedGross > 0) {
      setSharePercent(percentFromFee(parsedGross, fee))
    }
  }

  function applyPercentage(pct: number) {
    setSharePercent(pct)
    if (parsedGross > 0) {
      setFeeText(formatCentsInput(feeFromPercent(parsedGross, pct)))
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const cleanProvider = providerName.trim()
    const cleanClient = clientName.trim()
    const cleanDate = serviceDate.trim()
    const cleanMonth = competenceMonth.trim()
    if (!cleanProvider) {
      setError('Informe o profissional/parceiro terceiro.')
      return
    }
    if (!cleanClient) {
      setError('Informe o cliente ou aluno atendido.')
      return
    }
    if (cleanDate.length < 4) {
      setError('Informe a data (dd/mm/aaaa).')
      return
    }
    if (cleanMonth.length < 4) {
      setError('Informe a competência (mm/aaaa).')
      return
    }
    setError(null)
    setBusy(true)
    try {
      await onSubmit({
        providerName: cleanProvider.slice(0, 80),
        serviceType,
        clientName: cleanClient.slice(0, 80),
        serviceDate: cleanDate.slice(0, 20),
        competenceMonth: cleanMonth.slice(0, 16),
        timeSlot: timeSlot.trim().slice(0, 20),
        roomOrSpace: (roomOrSpace.trim() || currentInfo[3]).slice(0, 40),
        grossAmountCents: canAccessFinance ? Math.max(0, parsedGross) : 0,
        studioSharePercent: canAccessFinance
          ? Math.min(100, Math.max(0, Math.round(sharePercent)))
          : currentInfo[4],
        studioFeeCents: canAccessFinance ? Math.max(0, parsedFee) : 0,
        settlementStatus: canAccessFinance ? settlementStatus : 'PENDENTE',
        notes: notes.trim().slice(0, 300),
      })
    } catch (submitError) {
      setError(submitError instanceof Error ? submitError.message : 'Não foi possível salvar o atendimento.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      description="Registre serviços de terceiros realizados no espaço para gerar o fechamento mensal."
      onClose={onClose}
      title={initial ? 'Editar atendimento' : 'Registrar serviço terceiro'}
    >
      <form className="form-grid" onSubmit={(event) => void handleSubmit(event)}>
        {error ? <div className="span-2"><ErrorBanner message={error} /></div> : null}

        <div className="form-field span-2">
          <span>Serviço utilizado</span>
          <div className="filter-row">
            {PARTNER_SERVICES.map(([code, , shortLabel]) => (
              <button
                className={serviceType === code ? 'filter-chip is-active' : 'filter-chip'}
                key={code}
                onClick={() => changeService(code)}
                type="button"
              >
                {shortLabel}
              </button>
            ))}
          </div>
        </div>

        <FormField label="Profissional / parceiro *">
          <input
            list="partner-provider-options"
            maxLength={80}
            onChange={(event) => setProviderName(event.target.value)}
            placeholder="Ex.: Ana Paula (Masso), Prof. Lucas"
            value={providerName}
          />
        </FormField>
        <datalist id="partner-provider-options">
          {knownProviders.map((provider) => <option key={provider} value={provider} />)}
        </datalist>

        <FormField label="Cliente / aluno atendido *">
          <input
            list="partner-client-options"
            maxLength={80}
            onChange={(event) => setClientName(event.target.value)}
            value={clientName}
          />
        </FormField>
        <datalist id="partner-client-options">
          {students.map((student) => <option key={student.id} value={student.name} />)}
        </datalist>

        <FormField label="Data *">
          <input
            maxLength={20}
            onChange={(event) => {
              const next = event.target.value.slice(0, 20)
              setServiceDate(next)
              const derived = deriveCompetenceMonth(next)
              if (derived) setCompetenceMonth(derived)
            }}
            placeholder="dd/mm/aaaa"
            value={serviceDate}
          />
        </FormField>
        <FormField label="Horário">
          <input
            maxLength={20}
            onChange={(event) => setTimeSlot(event.target.value.slice(0, 20))}
            placeholder="14:00"
            value={timeSlot}
          />
        </FormField>

        <FormField label="Competência *">
          <input
            maxLength={16}
            onChange={(event) => setCompetenceMonth(event.target.value.slice(0, 16))}
            placeholder="mm/aaaa"
            value={competenceMonth}
          />
        </FormField>
        <FormField label="Espaço / sala">
          <input
            maxLength={40}
            onChange={(event) => setRoomOrSpace(event.target.value.slice(0, 40))}
            value={roomOrSpace}
          />
        </FormField>

        {canAccessFinance ? (
          <>
            <FormField label="Valor bruto (R$)">
              <input
                inputMode="decimal"
                onChange={(event) => changeGross(event.target.value)}
                placeholder="120,00"
                value={grossText}
              />
            </FormField>
            <FormField label="Repasse espaço (R$)">
              <input
                inputMode="decimal"
                onChange={(event) => changeFee(event.target.value)}
                placeholder="36,00"
                value={feeText}
              />
            </FormField>

            <div className="form-field span-2">
              <span>Percentual rápido do espaço</span>
              <div className="filter-row">
                {QUICK_PERCENTAGES.map((pct) => (
                  <button
                    className={sharePercent === pct ? 'filter-chip is-active' : 'filter-chip'}
                    key={pct}
                    onClick={() => applyPercentage(pct)}
                    type="button"
                  >
                    {pct}%
                  </button>
                ))}
              </div>
            </div>

            <div className="partner-form-preview span-2">
              <span>Espaço Treinando Bem: <strong>{formatBRL(parsedFee)}</strong></span>
              <span>Líquido parceiro: <strong>{formatBRL(previewPartnerNet)}</strong></span>
            </div>

            <FormField className="span-2" label="Status do repasse">
              <select
                onChange={(event) => setSettlementStatus(event.target.value)}
                value={settlementStatus}
              >
                {PARTNER_SETTLEMENT_STATUSES.map(([code, label]) => (
                  <option key={code} value={code}>{label}</option>
                ))}
              </select>
            </FormField>
          </>
        ) : null}

        <FormField className="span-2" label="Observações (opcional)">
          <textarea
            maxLength={300}
            onChange={(event) => setNotes(event.target.value.slice(0, 300))}
            rows={2}
            value={notes}
          />
        </FormField>

        <div className="form-actions span-2">
          <button className="button button-quiet" onClick={onClose} type="button">Cancelar</button>
          <button className="button button-primary" disabled={busy} type="submit">
            {busy ? 'Salvando…' : initial ? 'Atualizar' : 'Registrar'}
          </button>
        </div>
      </form>
    </Modal>
  )
}

export function PartnerBatchSettleModal({
  title,
  subtitle,
  onClose,
  onConfirm,
}: {
  title: string
  subtitle: string
  onClose: () => void
  onConfirm: (recordInCashFlow: boolean, paymentMethod: PaymentMethodCode) => Promise<void>
}) {
  const [recordInCashFlow, setRecordInCashFlow] = useState(true)
  const [method, setMethod] = useState<PaymentMethodCode>('PIX')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  async function handleConfirm() {
    setError(null)
    setBusy(true)
    try {
      await onConfirm(recordInCashFlow, method)
      onClose()
    } catch (confirmError) {
      setError(confirmError instanceof Error ? confirmError.message : 'Não foi possível acertar os repasses.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal onClose={onClose} title={title}>
      <div className="partner-modal-body">
        {error ? <ErrorBanner message={error} /> : null}
        <p className="modal-lead">{subtitle}</p>

        <label className="checkbox-field partner-settle-toggle-row">
          <input
            checked={recordInCashFlow}
            onChange={(event) => setRecordInCashFlow(event.target.checked)}
            type="checkbox"
          />
          <span>
            <strong>Lançar entrada no Caixa</strong>
            <small>Registra automaticamente a soma dos repasses no Fluxo de Caixa.</small>
          </span>
        </label>

        {recordInCashFlow ? (
          <div className="form-field">
            <span>Forma de pagamento</span>
            <div className="filter-row">
              {PAYMENT_METHODS.map(([code, label]) => (
                <button
                  className={method === code ? 'filter-chip is-active' : 'filter-chip'}
                  key={code}
                  onClick={() => setMethod(code)}
                  type="button"
                >
                  {label}
                </button>
              ))}
            </div>
          </div>
        ) : null}

        <div className="form-actions">
          <button className="button button-quiet" onClick={onClose} type="button">Cancelar</button>
          <button className="button button-primary" disabled={busy} onClick={() => void handleConfirm()} type="button">
            {busy ? 'Acertando…' : 'Confirmar acerto'}
          </button>
        </div>
      </div>
    </Modal>
  )
}

export function PartnerReportModal({
  scopedAttendances,
  allAttendances,
  competenceMonth,
  scopeLabel,
  managerName,
  includeFinance,
  onClose,
  onNotify,
}: {
  scopedAttendances: PartnerServiceAttendance[]
  allAttendances: PartnerServiceAttendance[]
  competenceMonth: string
  scopeLabel: string
  managerName: string
  includeFinance: boolean
  onClose: () => void
  onNotify: (message: string, type?: 'success' | 'error') => void
}) {
  const [useAllRecords, setUseAllRecords] = useState(false)
  const [recipientEmail, setRecipientEmail] = useState('')
  const [copied, setCopied] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const targetList = useAllRecords ? allAttendances : scopedAttendances
  const effectiveMonth = useAllRecords ? 'Geral' : competenceMonth
  const effectiveScope = useAllRecords ? 'Histórico Completo' : scopeLabel
  const summary = summarizePartnerAttendances(targetList)
  const whatsappMessage = buildStructuredShareMessage(
    targetList,
    effectiveMonth,
    effectiveScope,
    managerName,
    includeFinance,
    true,
  )
  const emailMessage = buildStructuredShareMessage(
    targetList,
    effectiveMonth,
    effectiveScope,
    managerName,
    includeFinance,
    false,
  )
  const subject = `Fechamento Mensal Treinando Bem (${effectiveMonth}) — Serviços Terceiros`

  function sendWhatsApp() {
    if (!targetList.length) return
    setError(null)
    window.open(`https://wa.me/?text=${encodeURIComponent(whatsappMessage)}`, '_blank', 'noopener,noreferrer')
  }

  function sendEmail() {
    if (!targetList.length) return
    setError(null)
    const address = recipientEmail.trim()
    window.location.href = `mailto:${encodeURIComponent(address)}?subject=${encodeURIComponent(subject)}&body=${encodeURIComponent(emailMessage)}`
  }

  function downloadCsv() {
    if (!targetList.length) return
    setError(null)
    try {
      downloadTextFile(
        defaultPartnerReportFileName(effectiveMonth, 'csv'),
        buildPartnerCsv(targetList, effectiveMonth, effectiveScope, managerName, includeFinance),
        'text/csv;charset=utf-8',
      )
      onNotify('Planilha de serviços terceiros baixada!')
    } catch (downloadError) {
      setError(downloadError instanceof Error ? downloadError.message : 'Falha ao gerar a planilha.')
    }
  }

  function printPdf() {
    if (!targetList.length) return
    setError(null)
    try {
      openPrintWindow(
        buildPartnerReportHtml(targetList, effectiveMonth, effectiveScope, managerName, includeFinance),
      )
    } catch (printError) {
      setError(printError instanceof Error ? printError.message : 'Falha ao gerar o PDF.')
    }
  }

  async function copyMessage() {
    if (!targetList.length) return
    setError(null)
    try {
      await navigator.clipboard.writeText(emailMessage)
      setCopied(true)
      window.setTimeout(() => setCopied(false), 2200)
    } catch {
      setError('Não foi possível copiar a mensagem. Selecione o texto da prévia manualmente.')
    }
  }

  return (
    <Modal
      description="Gere a planilha ou o Dashboard PDF dos atendimentos de terceiros e encaminhe por WhatsApp ou E-mail."
      onClose={onClose}
      title="Dashboard e envio mensal"
    >
      <div className="partner-modal-body">
        {error ? <ErrorBanner message={error} /> : null}

        <div className="filter-row">
          <button
            className={!useAllRecords ? 'filter-chip is-active' : 'filter-chip'}
            onClick={() => setUseAllRecords(false)}
            type="button"
          >
            Filtro atual ({scopedAttendances.length})
          </button>
          <button
            className={useAllRecords ? 'filter-chip is-active' : 'filter-chip'}
            onClick={() => setUseAllRecords(true)}
            type="button"
          >
            Tudo ({allAttendances.length})
          </button>
        </div>

        <FormField label="E-mail do destinatário (opcional)">
          <input
            onChange={(event) => setRecipientEmail(event.target.value.trim())}
            placeholder="parceiro@exemplo.com"
            type="email"
            value={recipientEmail}
          />
        </FormField>

        <FormField label="Prévia da mensagem estruturada">
          <textarea readOnly rows={11} value={emailMessage} />
        </FormField>

        {includeFinance ? (
          <p className="partner-report-summary">
            {summary.totalAttendances} atend. • Bruto {formatBRL(summary.totalGrossCents)} • Espaço {formatBRL(summary.totalStudioFeeCents)}
          </p>
        ) : null}

        <div className="partner-report-actions">
          <button className="button button-primary" disabled={!targetList.length} onClick={sendWhatsApp} type="button">
            Enviar por WhatsApp
          </button>
          <button className="button button-quiet" disabled={!targetList.length} onClick={sendEmail} type="button">
            Enviar por e-mail
          </button>
          <button className="button button-quiet" disabled={!targetList.length} onClick={downloadCsv} type="button">
            Baixar planilha (CSV)
          </button>
          <button className="button button-quiet" disabled={!targetList.length} onClick={printPdf} type="button">
            Baixar PDF / imprimir
          </button>
          <button className="button button-quiet" disabled={!targetList.length} onClick={() => void copyMessage()} type="button">
            {copied ? 'Mensagem copiada' : 'Copiar mensagem'}
          </button>
        </div>
        <p className="partner-report-hint">
          No computador, baixe o arquivo e anexe-o manualmente na conversa ou no e-mail.
        </p>
      </div>
    </Modal>
  )
}
