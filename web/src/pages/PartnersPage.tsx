import { useMemo, useState } from 'react'
import { EmptyState, LoadingLine, MetricCard, PageHeader } from '../components/ui'
import {
  formatBRL,
  isAdmin,
  canManageStudents,
  PARTNER_SERVICES,
  partnerServiceInfo,
  partnerServiceLabel,
} from '../types'
import type {
  PartnerServiceAttendance,
  PartnerServiceCode,
  Student,
  StudioSession,
} from '../types'
import {
  currentCompetenceMonth,
  providerNetCents,
  summarizePartnerAttendances,
} from '../lib/partners'
import type { PartnerAttendanceInput, PaymentMethodCode } from '../lib/partners'
import {
  PartnerAttendanceFormModal,
  PartnerBatchSettleModal,
  PartnerReportModal,
} from './PartnerDialogs'

export function PartnersPage({
  session,
  students,
  attendances,
  loading,
  startWithNewForm,
  onStartWithNewFormHandled,
  onSaveAttendance,
  onDeleteAttendance,
  onToggleSettlement,
  onSettleBatch,
  onNotify,
}: {
  session: StudioSession
  students: Student[]
  attendances: PartnerServiceAttendance[]
  loading: boolean
  startWithNewForm: boolean
  onStartWithNewFormHandled: () => void
  onSaveAttendance: (id: string | undefined, input: PartnerAttendanceInput) => Promise<void>
  onDeleteAttendance: (id: string) => Promise<void>
  onToggleSettlement: (attendance: PartnerServiceAttendance) => Promise<string>
  onSettleBatch: (
    competenceMonth: string,
    providerFilter: string | null,
    recordInCashFlow: boolean,
    paymentMethod: PaymentMethodCode,
  ) => Promise<number>
  onNotify: (message: string, type?: 'success' | 'error') => void
}) {
  const [defaultMonth] = useState(() => currentCompetenceMonth())
  const [selectedMonth, setSelectedMonth] = useState<string | null>(defaultMonth)
  const [selectedService, setSelectedService] = useState<PartnerServiceCode | null>(null)
  const [selectedProvider, setSelectedProvider] = useState<string | null>(null)
  const [searchQuery, setSearchQuery] = useState('')
  const [formOpen, setFormOpen] = useState(startWithNewForm)
  const [editing, setEditing] = useState<PartnerServiceAttendance | null>(null)
  const [reportOpen, setReportOpen] = useState(false)
  const [reportProvider, setReportProvider] = useState<string | null>(null)
  const [globalBatchOpen, setGlobalBatchOpen] = useState(false)
  const [batchProviderTarget, setBatchProviderTarget] = useState<
    ReturnType<typeof summarizePartnerAttendances>['byProvider'][number] | null
  >(null)

  const canAccessFinance = isAdmin(session.role)
  const canDelete = canManageStudents(session.role)

  const availableMonths = useMemo(() => {
    const months = [defaultMonth]
    for (const item of attendances) {
      const month = item.competenceMonth?.trim()
      if (month && !months.some((existing) => existing.toLowerCase() === month.toLowerCase())) {
        months.push(month)
      }
    }
    return months
  }, [attendances, defaultMonth])

  const knownProviders = useMemo(() => {
    const byKey = new Map<string, string>()
    for (const item of attendances) {
      const name = item.providerName?.trim()
      if (!name) continue
      const key = name.toLowerCase()
      if (!byKey.has(key)) byKey.set(key, name)
    }
    return Array.from(byKey.values()).sort((a, b) => a.localeCompare(b, 'pt-BR'))
  }, [attendances])

  const scopedAttendances = useMemo(() => {
    const query = searchQuery.trim().toLowerCase()
    return attendances.filter((item) => {
      const matchMonth = selectedMonth === null ||
        item.competenceMonth.toLowerCase() === selectedMonth.toLowerCase()
      const matchService = selectedService === null || item.serviceType === selectedService
      const matchProvider = selectedProvider === null ||
        item.providerName.toLowerCase() === selectedProvider.toLowerCase()
      const matchQuery = query.length === 0 ||
        item.providerName.toLowerCase().includes(query) ||
        item.clientName.toLowerCase().includes(query) ||
        item.roomOrSpace.toLowerCase().includes(query) ||
        partnerServiceInfo(item.serviceType)[1].toLowerCase().includes(query)
      return matchMonth && matchService && matchProvider && matchQuery
    })
  }, [attendances, searchQuery, selectedMonth, selectedProvider, selectedService])

  const summary = useMemo(() => summarizePartnerAttendances(scopedAttendances), [scopedAttendances])
  const maxServiceCount = Math.max(1, ...summary.byService.map((service) => service.count))

  const scopeLabel = useMemo(() => {
    const parts = [selectedMonth ?? 'Todos os meses']
    if (selectedService) parts.push(partnerServiceLabel(selectedService))
    if (selectedProvider) parts.push(`Prof.: ${selectedProvider}`)
    return parts.join(' • ')
  }, [selectedMonth, selectedProvider, selectedService])

  function openNew() {
    setEditing(null)
    setFormOpen(true)
  }

  function openEdit(item: PartnerServiceAttendance) {
    setEditing(item)
    setFormOpen(true)
  }

  function closeForm() {
    setFormOpen(false)
    setEditing(null)
    onStartWithNewFormHandled()
  }

  function openReport(provider: string | null) {
    setReportProvider(provider)
    setReportOpen(true)
  }

  async function handleSave(id: string | undefined, input: PartnerAttendanceInput) {
    await onSaveAttendance(id, input)
    onNotify(id ? 'Atendimento atualizado.' : 'Atendimento registrado.')
    closeForm()
  }

  async function handleDelete(item: PartnerServiceAttendance) {
    if (!window.confirm(`Remover o atendimento de ${item.providerName} para ${item.clientName}?`)) return
    try {
      await onDeleteAttendance(item.id)
      onNotify('Atendimento removido.')
    } catch (error) {
      onNotify(error instanceof Error ? error.message : 'Não foi possível remover o atendimento.', 'error')
    }
  }

  async function handleToggleSettlement(item: PartnerServiceAttendance) {
    try {
      const next = await onToggleSettlement(item)
      onNotify(next === 'ACERTADO' ? 'Repasse marcado como acertado.' : 'Repasse reaberto como pendente.')
    } catch (error) {
      onNotify(error instanceof Error ? error.message : 'Não foi possível atualizar o repasse.', 'error')
    }
  }

  async function handleBatchSettle(
    competenceMonth: string,
    providerFilter: string | null,
    recordInCashFlow: boolean,
    paymentMethod: PaymentMethodCode,
  ) {
    const count = await onSettleBatch(competenceMonth, providerFilter, recordInCashFlow, paymentMethod)
    onNotify(
      count > 0
        ? `${count} atendimento(s) acertado(s)${recordInCashFlow ? ' e repasse lançado no caixa' : ''}.`
        : 'Nenhum atendimento pendente para acertar.',
    )
  }

  const reportTargetAttendances = reportProvider
    ? attendances.filter((item) =>
        (selectedMonth === null || item.competenceMonth.toLowerCase() === selectedMonth.toLowerCase()) &&
        item.providerName.toLowerCase() === reportProvider.toLowerCase(),
      )
    : scopedAttendances
  const reportScopeLabel = reportProvider
    ? `${selectedMonth ?? 'Todos os meses'} • Prof. ${reportProvider}`
    : scopeLabel

  return (
    <div className="page-stack">
      <PageHeader
        action={
          <div className="header-actions">
            <button
              className="button button-quiet"
              disabled={!attendances.length}
              onClick={() => openReport(null)}
              type="button"
            >
              Enviar mensal
            </button>
            <button className="button button-primary" onClick={openNew} type="button">
              <span aria-hidden="true">＋</span> Registrar atendimento
            </button>
          </div>
        }
        description="Massoterapia • Funcional • Musculação — fechamento mensal e repasses de terceiros."
        eyebrow="SERVIÇOS TERCEIROS & ESPAÇO"
        title="Parceiros"
      />

      <section className="surface-card partner-filter-card">
        <div className="partner-filter-row">
          <span className="partner-filter-label">Competência</span>
          <div className="filter-row">
            {availableMonths.map((month) => (
              <button
                className={selectedMonth?.toLowerCase() === month.toLowerCase() ? 'filter-chip is-active' : 'filter-chip'}
                key={month}
                onClick={() => setSelectedMonth(month)}
                type="button"
              >
                {month}
              </button>
            ))}
            <button
              className={selectedMonth === null ? 'filter-chip is-active' : 'filter-chip'}
              onClick={() => setSelectedMonth(null)}
              type="button"
            >
              Todos os meses
            </button>
          </div>
        </div>
        <div className="partner-filter-row">
          <span className="partner-filter-label">Serviço</span>
          <div className="filter-row">
            <button
              className={selectedService === null ? 'filter-chip is-active' : 'filter-chip'}
              onClick={() => setSelectedService(null)}
              type="button"
            >
              Todos os serviços
            </button>
            {PARTNER_SERVICES.map(([code, , shortLabel]) => (
              <button
                className={selectedService === code ? 'filter-chip is-active' : 'filter-chip'}
                key={code}
                onClick={() => setSelectedService(selectedService === code ? null : code)}
                type="button"
              >
                {shortLabel}
              </button>
            ))}
          </div>
        </div>
        {selectedProvider ? (
          <div className="partner-active-filter">
            <span>Filtrando por profissional <strong>{selectedProvider}</strong></span>
            <button className="text-button" onClick={() => setSelectedProvider(null)} type="button">Ver todos</button>
          </div>
        ) : null}
      </section>

      <section className="metric-grid partner-metrics">
        <MetricCard
          detail={`${summary.uniqueClients} cliente(s) atendido(s)`}
          label="Atendimentos"
          tone="green"
          value={summary.totalAttendances.toString()}
        />
        <MetricCard
          detail={`${summary.byService.length} serviço(s) usado(s)`}
          label="Parceiros ativos"
          tone="blue"
          value={summary.uniqueProviders.toString()}
        />
        {canAccessFinance ? (
          <>
            <MetricCard
              detail={`Líquido parceiros: ${formatBRL(summary.totalProviderNetCents)}`}
              label="Bruto parceiros"
              tone="amber"
              value={formatBRL(summary.totalGrossCents)}
            />
            <MetricCard
              detail={summary.pendingStudioFeeCents > 0 ? `Pendente: ${formatBRL(summary.pendingStudioFeeCents)}` : 'Tudo acertado'}
              label="Repasse espaço"
              tone="rose"
              value={formatBRL(summary.totalStudioFeeCents)}
            />
          </>
        ) : null}
      </section>

      <section className="surface-card partner-dashboard-card">
        <div className="section-heading">
          <div>
            <p className="eyebrow">DASHBOARD MENSAL</p>
            <h2>Uso do espaço por serviço</h2>
          </div>
          <div className="header-actions">
            <span className="status-pill">{summary.totalAttendances} atend.</span>
            <button
              className="button button-quiet button-small"
              disabled={!attendances.length}
              onClick={() => openReport(null)}
              type="button"
            >
              Planilha / PDF / enviar
            </button>
            {canAccessFinance && selectedMonth && summary.pendingAttendancesCount > 0 ? (
              <button
                className="button button-primary button-small"
                onClick={() => setGlobalBatchOpen(true)}
                type="button"
              >
                Acertar mês
              </button>
            ) : null}
          </div>
        </div>
        <p className="partner-scope-line">
          Competência: <strong>{selectedMonth ?? 'Todos os meses'}</strong> • {scopeLabel}
        </p>

        {summary.byService.length ? (
          <div className="partner-service-bars">
            {summary.byService.map((service) => (
              <div className="partner-service-bar" key={service.serviceType}>
                <div className="partner-service-bar-head">
                  <span>
                    <span className={`service-dot service-dot-${service.serviceType}`} />
                    {service.label} ({service.count})
                  </span>
                  <strong className={`service-text-${service.serviceType}`}>
                    {canAccessFinance
                      ? `${service.sharePercentOfAttendances}% • ${formatBRL(service.studioFeeCents)}`
                      : `${service.sharePercentOfAttendances}%`}
                  </strong>
                </div>
                <div className="partner-progress-track">
                  <span
                    className={`partner-progress-fill service-fill-${service.serviceType}`}
                    style={{ width: `${Math.max(4, Math.min(100, (service.count / maxServiceCount) * 100))}%` }}
                  />
                </div>
              </div>
            ))}
          </div>
        ) : (
          <p className="partner-empty-note">
            {loading
              ? 'Carregando atendimentos…'
              : 'Nenhum atendimento registrado neste filtro. Registre atendimentos de terceiros para gerar o fechamento e o dashboard mensal.'}
          </p>
        )}
      </section>

      {summary.byProvider.length ? (
        <section className="partner-provider-section">
          <div className="section-heading">
            <div>
              <p className="eyebrow">FECHAMENTO POR PARCEIRO</p>
              <h2>{summary.byProvider.length} parceiro(s) no filtro atual</h2>
            </div>
          </div>
          <div className="partner-grid">
            {summary.byProvider.map((provider) => {
              const isSelected = selectedProvider?.toLowerCase() === provider.providerName.toLowerCase()
              return (
                <article
                  className={isSelected ? 'surface-card partner-card is-selected' : 'surface-card partner-card'}
                  key={provider.providerName.toLowerCase()}
                >
                  <div className="partner-card-head">
                    <div>
                      <button
                        className="partner-provider-button"
                        onClick={() => setSelectedProvider(isSelected ? null : provider.providerName)}
                        title="Filtrar por este parceiro"
                        type="button"
                      >
                        {provider.providerName}
                      </button>
                      <p>{provider.primaryServiceLabel} • {provider.count} atendimento(s)</p>
                    </div>
                    <span className={`status-pill service-pill service-pill-${provider.primaryService}`}>
                      {provider.count}x
                    </span>
                  </div>

                  {canAccessFinance ? (
                    <div className="partner-pills">
                      <span className="partner-pill partner-pill-blue">Bruto: {formatBRL(provider.grossCents)}</span>
                      <span className="partner-pill partner-pill-green">Espaço: {formatBRL(provider.studioFeeCents)}</span>
                      <span className="partner-pill">Parceiro: {formatBRL(provider.providerNetCents)}</span>
                      {provider.pendingCount > 0 ? (
                        <span className="partner-pill partner-pill-amber">{provider.pendingCount} pendente(s)</span>
                      ) : (
                        <span className="partner-pill partner-pill-green">Acertado</span>
                      )}
                    </div>
                  ) : null}

                  <div className="partner-card-actions">
                    <button
                      className="button button-quiet button-small"
                      onClick={() => openReport(provider.providerName)}
                      type="button"
                    >
                      Enviar p/ parceiro
                    </button>
                    {canAccessFinance && provider.pendingCount > 0 ? (
                      <button
                        className="button button-primary button-small"
                        onClick={() => setBatchProviderTarget(provider)}
                        type="button"
                      >
                        Acertar
                      </button>
                    ) : null}
                  </div>
                </article>
              )
            })}
          </div>
        </section>
      ) : null}

      <section className="surface-card">
        <div className="section-heading">
          <div>
            <p className="eyebrow">ATENDIMENTOS REGISTRADOS</p>
            <h2>{scopedAttendances.length} atendimento(s)</h2>
          </div>
          <span className="result-count">{scopeLabel}</span>
        </div>

        <div className="toolbar">
          <label className="search-box">
            <span aria-hidden="true">⌕</span>
            <input
              onChange={(event) => setSearchQuery(event.target.value)}
              placeholder="Buscar profissional, cliente ou sala…"
              value={searchQuery}
            />
          </label>
          {searchQuery ? (
            <button className="button button-quiet button-small" onClick={() => setSearchQuery('')} type="button">
              Limpar busca
            </button>
          ) : null}
        </div>

        {loading && !attendances.length ? (
          <LoadingLine label="Carregando atendimentos de terceiros…" />
        ) : scopedAttendances.length ? (
          <div className="table-scroll">
            <table className="data-table partner-table">
              <thead>
                <tr>
                  <th>Atendimento</th>
                  <th>Serviço</th>
                  <th>Competência</th>
                  {canAccessFinance ? <th>Financeiro</th> : null}
                  <th><span className="sr-only">Ações</span></th>
                </tr>
              </thead>
              <tbody>
                {scopedAttendances.map((item) => {
                  const service = partnerServiceInfo(item.serviceType)
                  const settled = item.settlementStatus === 'ACERTADO'
                  return (
                    <tr key={item.id}>
                      <td>
                        <div className="partner-attendance-main">
                          <strong>{item.providerName} → {item.clientName}</strong>
                          <small>
                            {item.serviceDate}
                            {item.timeSlot ? ` • ${item.timeSlot}` : ''}
                            {item.roomOrSpace ? ` • ${item.roomOrSpace}` : ''}
                          </small>
                          {item.notes ? <small>Obs.: {item.notes}</small> : null}
                        </div>
                      </td>
                      <td>
                        <span className={`status-pill service-pill service-pill-${service[0]}`}>
                          {service[1]}
                        </span>
                      </td>
                      <td>
                        <span className="status-pill">{item.competenceMonth}</span>
                      </td>
                      {canAccessFinance ? (
                        <td>
                          <div className="partner-money-cell">
                            <strong>{formatBRL(item.grossAmountCents)}</strong>
                            <small>
                              Espaço {formatBRL(item.studioFeeCents)} ({item.studioSharePercent}%) • Líq. {formatBRL(providerNetCents(item))}
                            </small>
                            <button
                              className={settled ? 'status-pill partner-settle-button is-settled' : 'status-pill status-pendente partner-settle-button'}
                              onClick={() => void handleToggleSettlement(item)}
                              title="Alternar status do repasse"
                              type="button"
                            >
                              {settled ? 'Acertado' : 'Pendente'}
                            </button>
                          </div>
                        </td>
                      ) : null}
                      <td>
                        <div className="row-actions">
                          <button
                            className="icon-button"
                            onClick={() => openEdit(item)}
                            title="Editar atendimento"
                            type="button"
                          >
                            ✎
                          </button>
                          {canDelete ? (
                            <button
                              className="icon-button icon-danger"
                              onClick={() => void handleDelete(item)}
                              title="Remover atendimento"
                              type="button"
                            >
                              ×
                            </button>
                          ) : null}
                        </div>
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        ) : (
          <EmptyState
            description="Registre atendimentos de massoterapia, treino funcional ou musculação realizados por terceiros para gerar o fechamento e enviar o dashboard mensal."
            title="Nenhum atendimento neste filtro"
          />
        )}
      </section>

      {formOpen ? (
        <PartnerAttendanceFormModal
          canAccessFinance={canAccessFinance}
          defaultCompetenceMonth={selectedMonth ?? defaultMonth}
          initial={editing}
          key={editing?.id ?? 'new-attendance'}
          knownProviders={knownProviders}
          onClose={closeForm}
          onSubmit={(input) => handleSave(editing?.id, input)}
          students={students}
        />
      ) : null}

      {reportOpen ? (
        <PartnerReportModal
          allAttendances={attendances}
          competenceMonth={selectedMonth ?? defaultMonth}
          includeFinance={canAccessFinance}
          managerName={session.displayName}
          onClose={() => {
            setReportOpen(false)
            setReportProvider(null)
          }}
          onNotify={onNotify}
          scopeLabel={reportScopeLabel}
          scopedAttendances={reportTargetAttendances}
        />
      ) : null}

      {globalBatchOpen && selectedMonth ? (
        <PartnerBatchSettleModal
          onClose={() => setGlobalBatchOpen(false)}
          onConfirm={(recordInCashFlow, method) =>
            handleBatchSettle(selectedMonth, selectedProvider, recordInCashFlow, method)
          }
          subtitle={`${summary.pendingAttendancesCount} atendimento(s) pendente(s) • Repasse total de ${formatBRL(summary.pendingStudioFeeCents)}`}
          title={`Fechar repasses (${selectedMonth})`}
        />
      ) : null}

      {batchProviderTarget ? (
        <PartnerBatchSettleModal
          key={batchProviderTarget.providerName.toLowerCase()}
          onClose={() => setBatchProviderTarget(null)}
          onConfirm={(recordInCashFlow, method) =>
            handleBatchSettle(selectedMonth ?? defaultMonth, batchProviderTarget.providerName, recordInCashFlow, method)
          }
          subtitle={`${batchProviderTarget.pendingCount} atendimento(s) pendente(s) em ${selectedMonth ?? defaultMonth} • Repasse de ${formatBRL(batchProviderTarget.pendingFeeCents)}`}
          title={`Acertar ${batchProviderTarget.providerName}`}
        />
      ) : null}
    </div>
  )
}
