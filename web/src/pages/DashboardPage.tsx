import { useState } from 'react'
import type {
  Comanda,
  FinancialTransaction,
  GymClass,
  PartnerServiceAttendance,
  PhysicalAssessment,
  Student,
  StudioSession,
  WorkoutPlan,
} from '../types'
import { DAYS, formatBRL, labelFor, MODALITIES } from '../types'
import { currentCompetenceMonth, summarizePartnerAttendances } from '../lib/partners'
import { EmptyState, MetricCard, PageHeader } from '../components/ui'

export function DashboardPage({
  session,
  students,
  classes,
  transactions,
  comandas,
  workouts,
  assessments,
  partnerAttendances,
  onNavigate,
  onOpenPartners,
  onQuickAddPartner,
}: {
  session: StudioSession
  students: Student[]
  classes: GymClass[]
  transactions: FinancialTransaction[]
  comandas: Comanda[]
  workouts: WorkoutPlan[]
  assessments: PhysicalAssessment[]
  partnerAttendances: PartnerServiceAttendance[]
  onNavigate: (page: string) => void
  onOpenPartners: () => void
  onQuickAddPartner: () => void
}) {
  const activeStudents = students.filter((student) => student.status === 'ATIVO')
  const openClasses = classes.filter((gymClass) => gymClass.classStatus !== 'CANCELADA')
  const occupancy =
    openClasses.reduce(
      (total, gymClass) => total + Math.max(gymClass.enrolledCount, gymClass.reservedStudentNames.length),
      0,
    )
  const capacity = openClasses.reduce((total, gymClass) => total + gymClass.maxCapacity, 0)
  const occupancyPercent = capacity > 0 ? Math.round((occupancy / capacity) * 100) : 0
  const paidIncome = transactions
    .filter((transaction) => transaction.type === 'RECEITA' && transaction.status === 'PAGO')
    .reduce((total, transaction) => total + transaction.amountCents, 0)
  const paidExpenses = transactions
    .filter((transaction) => transaction.type === 'DESPESA' && transaction.status === 'PAGO')
    .reduce((total, transaction) => total + transaction.amountCents, 0)
  const openOrders = comandas.filter((comanda) => comanda.status === 'ABERTA')
  const [today] = useState(() => new Date())
  const dayCode = ['DOM', 'SEG', 'TER', 'QUA', 'QUI', 'SEX', 'SAB'][today.getDay()]
  const todaysClasses = openClasses
    .filter((gymClass) => gymClass.dayOfWeek === dayCode)
    .sort((a, b) => a.timeSlot.localeCompare(b.timeSlot))
    .slice(0, 5)
  const greetingName = session.displayName.split(' ')[0]
  const activeModalities = MODALITIES.filter(([key]) =>
    students.some((student) => student.modality === key),
  )
  const currentMonth = currentCompetenceMonth(today)
  const monthPartnerAttendances = partnerAttendances.filter(
    (item) => item.competenceMonth.toLowerCase() === currentMonth.toLowerCase(),
  )
  const partnerSummary = summarizePartnerAttendances(monthPartnerAttendances)

  return (
    <div className="page-stack">
      <PageHeader
        description="Acompanhe os principais indicadores e a rotina do centro integrado."
        eyebrow="VISÃO GERAL"
        title={`Bom dia, ${greetingName}`}
        action={
          <div className="date-pill">
            <span className="date-pill-dot" />
            {today.toLocaleDateString('pt-BR', { weekday: 'long', day: 'numeric', month: 'long' })}
          </div>
        }
      />

      <section className="metric-grid">
        <MetricCard
          detail={`${students.length} cadastros no total`}
          label="Alunos ativos"
          value={session.role === 'ALUNO' ? '—' : activeStudents.length.toString()}
          tone="green"
        />
        <MetricCard
          detail={`${openClasses.length} turmas na agenda`}
          label="Ocupação das turmas"
          value={`${occupancyPercent}%`}
          tone="blue"
        />
        {session.role === 'ADMIN_TOTAL' ? (
          <MetricCard
            detail={`Despesas pagas: ${formatBRL(paidExpenses)}`}
            label="Receitas recebidas"
            value={formatBRL(paidIncome)}
            tone="amber"
          />
        ) : (
          <MetricCard
            detail={`${assessments.length} avaliações registradas`}
            label="Avaliações físicas"
            value={assessments.length.toString()}
            tone="amber"
          />
        )}
        {session.role === 'ADMIN_TOTAL' ? (
          <MetricCard
            detail="Comandas aguardando fechamento"
            label="Comandas abertas"
            value={openOrders.length.toString()}
            tone="rose"
          />
        ) : (
          <MetricCard
            detail="Planos disponíveis"
            label="Treinos"
            value={workouts.length.toString()}
            tone="rose"
          />
        )}
      </section>

      {session.role !== 'ALUNO' ? (
        <section className="surface-card partner-shortcut-card">
          <div className="section-heading">
            <div>
              <p className="eyebrow">SERVIÇOS TERCEIROS · {currentMonth}</p>
              <h2>Parceiros e repasses do espaço</h2>
            </div>
            <span className="status-pill">{partnerSummary.totalAttendances} atend.</span>
          </div>
          <p className="partner-scope-line">Massoterapia • Funcional • Musculação</p>
          {partnerSummary.byService.length ? (
            <div className="filter-row partner-shortcut-services">
              {partnerSummary.byService.map((service) => (
                <span
                  className={`status-pill service-pill service-pill-${service.serviceType}`}
                  key={service.serviceType}
                >
                  {service.shortLabel}: {service.count}
                </span>
              ))}
            </div>
          ) : (
            <p className="partner-empty-note">
              Nenhum atendimento de terceiros registrado nesta competência.
            </p>
          )}
          {session.role === 'ADMIN_TOTAL' && partnerSummary.totalAttendances > 0 ? (
            <div className="partner-shortcut-summary">
              <div>
                <span>Repasse estúdio</span>
                <strong>{formatBRL(partnerSummary.totalStudioFeeCents)}</strong>
              </div>
              <div>
                <span>Pendente acerto</span>
                <strong className={partnerSummary.pendingStudioFeeCents > 0 ? 'is-pending' : ''}>
                  {formatBRL(partnerSummary.pendingStudioFeeCents)}
                </strong>
              </div>
            </div>
          ) : null}
          <div className="partner-shortcut-actions">
            <button className="button button-quiet button-small" onClick={onQuickAddPartner} type="button">
              ＋ Registrar
            </button>
            <button className="button button-primary button-small" onClick={onOpenPartners} type="button">
              Abrir parceiros
            </button>
          </div>
        </section>
      ) : null}

      <section className="dashboard-grid">
        <article className="surface-card today-card">
          <div className="section-heading">
            <div>
              <p className="eyebrow">AGENDA DE HOJE</p>
              <h2>Próximas atividades</h2>
            </div>
            <button className="text-button" onClick={() => onNavigate('schedule')} type="button">
              Abrir agenda <span aria-hidden="true">↗</span>
            </button>
          </div>
          {todaysClasses.length ? (
            <div className="activity-list">
              {todaysClasses.map((gymClass) => (
                <div className="activity-row" key={gymClass.id}>
                  <div className="activity-time">{gymClass.timeSlot}</div>
                  <div className="activity-main">
                    <strong>{gymClass.title}</strong>
                    <span>
                      {labelFor(MODALITIES, gymClass.modality)} · {gymClass.instructor}
                    </span>
                  </div>
                  <div className="activity-capacity">
                    {Math.max(gymClass.enrolledCount, gymClass.reservedStudentNames.length)}/
                    {gymClass.maxCapacity}
                  </div>
                </div>
              ))}
            </div>
          ) : (
            <EmptyState
              description="As próximas aulas da semana aparecem aqui."
              title="Nenhuma aula para hoje"
            />
          )}
        </article>

        <article className="surface-card insight-card">
          <div className="section-heading">
            <div>
              <p className="eyebrow">SEU ESPAÇO</p>
              <h2>Um centro em movimento</h2>
            </div>
            <span className="insight-icon">✦</span>
          </div>
          <p className="insight-copy">
            {session.role === 'ALUNO'
              ? `Olá, ${session.linkedStudentName || session.displayName}. Confira sua agenda e seus treinos em um só lugar.`
              : 'Organize pessoas, horários e evolução com uma visão integrada da sua operação.'}
          </p>
          <div className="insight-stats">
            <div>
              <strong>{workouts.length}</strong>
              <span>treinos ativos</span>
            </div>
            <div>
              <strong>{assessments.length}</strong>
              <span>avaliações</span>
            </div>
            <div>
              <strong>{activeModalities.length}</strong>
              <span>modalidades</span>
            </div>
          </div>
          <div className="weekly-strip" aria-label="Resumo da agenda semanal">
            {DAYS.map(([code, label]) => {
              const total = openClasses.filter((gymClass) => gymClass.dayOfWeek === code).length
              return (
                <div className={code === dayCode ? 'weekly-day is-today' : 'weekly-day'} key={code}>
                  <span>{label.slice(0, 3)}</span>
                  <strong>{total}</strong>
                </div>
              )
            })}
          </div>
        </article>
      </section>
    </div>
  )
}
