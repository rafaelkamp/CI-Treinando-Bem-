import { useMemo, useState } from 'react'
import type { FormEvent } from 'react'
import type { GymClass, StudioSession } from '../types'
import { DAYS, MODALITIES, canManageSchedule, labelFor } from '../types'
import { EmptyState, FormField, Modal, PageHeader } from '../components/ui'

const CLASS_STATUSES = [
  ['AGENDADA', 'Agendada'],
  ['EM_ANDAMENTO', 'Em andamento'],
  ['CONCLUIDA', 'Concluída'],
  ['CANCELADA', 'Cancelada'],
] as const

type SaveClass = (id: string | undefined, fields: Record<string, unknown>) => Promise<void>

export function SchedulePage({
  session,
  classes,
  onSave,
  onDelete,
  onNotify,
}: {
  session: StudioSession
  classes: GymClass[]
  onSave: SaveClass
  onDelete: (id: string) => Promise<void>
  onNotify: (message: string, type?: 'success' | 'error') => void
}) {
  const [dayFilter, setDayFilter] = useState('TODOS')
  const [editing, setEditing] = useState<GymClass | null>(null)
  const [modalOpen, setModalOpen] = useState(false)
  const [busy, setBusy] = useState(false)
  const canEdit = canManageSchedule(session.role)
  const studentName = session.linkedStudentName || session.displayName
  const [todayCode] = useState(() => ['DOM', 'SEG', 'TER', 'QUA', 'QUI', 'SEX', 'SAB'][new Date().getDay()])

  const visibleClasses = useMemo(
    () =>
      classes
        .filter((gymClass) => dayFilter === 'TODOS' || gymClass.dayOfWeek === dayFilter)
        .sort((a, b) => {
          const dayOrder = DAYS.findIndex(([code]) => code === a.dayOfWeek) -
            DAYS.findIndex(([code]) => code === b.dayOfWeek)
          return dayOrder || a.timeSlot.localeCompare(b.timeSlot)
        }),
    [classes, dayFilter],
  )

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const title = String(form.get('title') ?? '').trim()
    const instructor = String(form.get('instructor') ?? '').trim()
    const maxCapacity = Number(form.get('maxCapacity') ?? 16)
    if (!title || !instructor || !Number.isInteger(maxCapacity) || maxCapacity < 1 || maxCapacity > 200) {
      onNotify('Confira o nome, o professor e a capacidade (1 a 200 vagas).', 'error')
      return
    }

    setBusy(true)
    try {
      const currentCount = editing
        ? Math.max(editing.enrolledCount, editing.reservedStudentNames.length)
        : 0
      if (maxCapacity < currentCount) {
        onNotify('A capacidade não pode ser menor que as reservas existentes.', 'error')
        return
      }
      await onSave(editing?.id, {
        title: title.slice(0, 80),
        modality: String(form.get('modality') ?? 'FUNCIONAL'),
        instructor: instructor.slice(0, 60),
        dayOfWeek: String(form.get('dayOfWeek') ?? 'SEG'),
        timeSlot: String(form.get('timeSlot') ?? '07:00').slice(0, 20),
        room: String(form.get('room') ?? '').trim().slice(0, 40),
        wodDescription: String(form.get('wodDescription') ?? '').trim().slice(0, 500),
        enrolledCount: editing?.enrolledCount ?? 0,
        maxCapacity,
        reservedStudentNames: editing?.reservedStudentNames ?? [],
        waitlistStudentNames: editing?.waitlistStudentNames ?? [],
        classStatus: String(form.get('classStatus') ?? 'AGENDADA'),
      })
      setModalOpen(false)
      setEditing(null)
    } catch (error) {
      onNotify(error instanceof Error ? error.message : 'Não foi possível salvar a aula.', 'error')
    } finally {
      setBusy(false)
    }
  }

  async function toggleReservation(gymClass: GymClass) {
    const reserved = gymClass.reservedStudentNames ?? []
    const waitlist = gymClass.waitlistStudentNames ?? []
    const isReserved = reserved.includes(studentName)
    const isWaiting = waitlist.includes(studentName)
    let nextReserved = [...reserved]
    let nextWaitlist = [...waitlist]
    let enrolledCount = gymClass.enrolledCount

    if (isReserved) {
      nextReserved = nextReserved.filter((name) => name !== studentName)
      enrolledCount = Math.max(0, enrolledCount - 1)
      const promoted = nextWaitlist.shift()
      if (promoted) {
        nextReserved.push(promoted)
        enrolledCount = Math.min(gymClass.maxCapacity, enrolledCount + 1)
      }
    } else if (isWaiting) {
      nextWaitlist = nextWaitlist.filter((name) => name !== studentName)
    } else if (Math.max(enrolledCount, reserved.length) < gymClass.maxCapacity) {
      nextReserved.push(studentName)
      enrolledCount = Math.min(gymClass.maxCapacity, enrolledCount + 1)
    } else {
      nextWaitlist.push(studentName)
    }

    try {
      await onSave(gymClass.id, {
        reservedStudentNames: nextReserved,
        waitlistStudentNames: nextWaitlist,
        enrolledCount,
        maxCapacity: gymClass.maxCapacity,
        classStatus: gymClass.classStatus,
      })
      onNotify(
        isReserved || isWaiting
          ? 'Sua reserva foi atualizada.'
          : nextWaitlist.includes(studentName)
            ? 'Você entrou na lista de espera.'
            : 'Vaga reservada com sucesso.',
      )
    } catch (error) {
      onNotify(error instanceof Error ? error.message : 'Não foi possível atualizar a reserva.', 'error')
    }
  }

  async function removeClass(gymClass: GymClass) {
    if (!window.confirm(`Remover a aula "${gymClass.title}"?`)) return
    try {
      await onDelete(gymClass.id)
      onNotify('Aula removida.')
    } catch (error) {
      onNotify(error instanceof Error ? error.message : 'Não foi possível remover a aula.', 'error')
    }
  }

  return (
    <div className="page-stack">
      <PageHeader
        action={
          canEdit ? (
            <button
              className="button button-primary"
              onClick={() => {
                setEditing(null)
                setModalOpen(true)
              }}
              type="button"
            >
              <span aria-hidden="true">＋</span> Nova aula
            </button>
          ) : undefined
        }
        description="Turmas, horários e vagas disponíveis ao longo da semana."
        eyebrow="ROTINA"
        title="Agenda de aulas"
      />

      <div className="day-tabs" role="tablist" aria-label="Filtrar aulas por dia">
        <button
          aria-selected={dayFilter === 'TODOS'}
          className={dayFilter === 'TODOS' ? 'day-tab is-active' : 'day-tab'}
          onClick={() => setDayFilter('TODOS')}
          role="tab"
          type="button"
        >
          Semana
        </button>
        {DAYS.map(([code, label]) => (
          <button
            aria-selected={dayFilter === code}
            className={`${dayFilter === code ? 'day-tab is-active' : 'day-tab'} ${todayCode === code ? 'is-today' : ''}`}
            key={code}
            onClick={() => setDayFilter(code)}
            role="tab"
            type="button"
          >
            {label}
          </button>
        ))}
      </div>

      {visibleClasses.length ? (
        <section className="class-grid">
          {visibleClasses.map((gymClass) => {
            const reservedNames = gymClass.reservedStudentNames ?? []
            const waitlistNames = gymClass.waitlistStudentNames ?? []
            const reserved = reservedNames.includes(studentName)
            const waiting = waitlistNames.includes(studentName)
            const spots = Math.max(0, gymClass.maxCapacity - Math.max(gymClass.enrolledCount, reservedNames.length))
            return (
              <article className={`class-card ${gymClass.classStatus === 'CANCELADA' ? 'class-cancelled' : ''}`} key={gymClass.id}>
                <div className="class-card-top">
                  <span className="class-day">{labelFor(DAYS, gymClass.dayOfWeek)}</span>
                  <span className={`class-state class-state-${gymClass.classStatus.toLowerCase()}`}>
                    {labelFor(CLASS_STATUSES, gymClass.classStatus)}
                  </span>
                </div>
                <div className="class-time">{gymClass.timeSlot}</div>
                <h2>{gymClass.title}</h2>
                <p className="class-modality">{labelFor(MODALITIES, gymClass.modality)}</p>
                <div className="class-details">
                  <span><span aria-hidden="true">◉</span> {gymClass.instructor}</span>
                  <span><span aria-hidden="true">⌖</span> {gymClass.room || 'Sala principal'}</span>
                </div>
                {gymClass.wodDescription ? <p className="class-description">{gymClass.wodDescription}</p> : null}
                <div className="class-card-footer">
                  <div className="class-capacity">
                    <div className="capacity-track">
                      <span style={{ width: `${Math.min(100, (Math.max(gymClass.enrolledCount, reservedNames.length) / gymClass.maxCapacity) * 100)}%` }} />
                    </div>
                    <small>{spots ? `${spots} vagas disponíveis` : `${waitlistNames.length} na espera`}</small>
                  </div>
                  {canEdit ? (
                    <div className="row-actions">
                      <button
                        className="icon-button"
                        onClick={() => {
                          setEditing(gymClass)
                          setModalOpen(true)
                        }}
                        title="Editar aula"
                        type="button"
                      >
                        ✎
                      </button>
                      <button className="icon-button icon-danger" onClick={() => void removeClass(gymClass)} title="Remover aula" type="button">×</button>
                    </div>
                  ) : gymClass.classStatus !== 'CANCELADA' ? (
                    <button
                      className={reserved || waiting ? 'button button-quiet button-small' : 'button button-primary button-small'}
                      onClick={() => void toggleReservation(gymClass)}
                      type="button"
                    >
                      {reserved ? 'Cancelar reserva' : waiting ? 'Sair da espera' : spots ? 'Reservar vaga' : 'Entrar na espera'}
                    </button>
                  ) : null}
                </div>
              </article>
            )
          })}
        </section>
      ) : (
        <section className="surface-card">
          <EmptyState
            description={dayFilter === 'TODOS' ? 'Adicione aulas para organizar sua semana.' : 'Não há aulas cadastradas neste dia.'}
            title="Agenda livre"
          />
        </section>
      )}

      {modalOpen ? (
        <Modal
          description="Defina o horário, a capacidade e os detalhes da aula."
          onClose={() => {
            setModalOpen(false)
            setEditing(null)
          }}
          title={editing ? 'Editar aula' : 'Nova aula'}
        >
          <form className="form-grid" onSubmit={(event) => void submit(event)}>
            <FormField className="span-2" label="Nome da aula">
              <input defaultValue={editing?.title ?? ''} maxLength={80} name="title" required />
            </FormField>
            <FormField label="Modalidade">
              <select defaultValue={editing?.modality ?? 'FUNCIONAL'} name="modality">
                {MODALITIES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
              </select>
            </FormField>
            <FormField label="Professor">
              <input defaultValue={editing?.instructor ?? session.displayName} maxLength={60} name="instructor" required />
            </FormField>
            <FormField label="Dia da semana">
              <select defaultValue={editing?.dayOfWeek ?? 'SEG'} name="dayOfWeek">
                {DAYS.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
              </select>
            </FormField>
            <FormField label="Horário">
              <input defaultValue={editing?.timeSlot ?? '07:00'} maxLength={20} name="timeSlot" required />
            </FormField>
            <FormField label="Sala / espaço">
              <input defaultValue={editing?.room ?? 'Arena Principal'} maxLength={40} name="room" />
            </FormField>
            <FormField label="Capacidade">
              <input defaultValue={editing?.maxCapacity ?? 16} max="200" min="1" name="maxCapacity" type="number" />
            </FormField>
            <FormField label="Status">
              <select defaultValue={editing?.classStatus ?? 'AGENDADA'} name="classStatus">
                {CLASS_STATUSES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
              </select>
            </FormField>
            <FormField className="span-2" label="Descrição / observações">
              <textarea defaultValue={editing?.wodDescription ?? ''} maxLength={500} name="wodDescription" rows={3} />
            </FormField>
            <div className="form-actions span-2">
              <button className="button button-quiet" onClick={() => setModalOpen(false)} type="button">Cancelar</button>
              <button className="button button-primary" disabled={busy} type="submit">{busy ? 'Salvando…' : 'Salvar aula'}</button>
            </div>
          </form>
        </Modal>
      ) : null}
    </div>
  )
}
