import { useMemo, useState } from 'react'
import type { FormEvent } from 'react'
import type { Student, StudioSession } from '../types'
import { MODALITIES, canManageStudents, formatBRL, labelFor, parseBRL } from '../types'
import { EmptyState, FormField, Modal, PageHeader } from '../components/ui'

const STUDENT_STATUSES = [
  ['ATIVO', 'Ativo'],
  ['PENDENTE', 'Pendente'],
  ['SUSPENSO', 'Suspenso'],
  ['INATIVO', 'Inativo'],
] as const

type SaveStudent = (id: string | undefined, fields: Record<string, unknown>) => Promise<void>

export function StudentsPage({
  session,
  students,
  onSave,
  onDelete,
  onNotify,
}: {
  session: StudioSession
  students: Student[]
  onSave: SaveStudent
  onDelete: (id: string) => Promise<void>
  onNotify: (message: string, type?: 'success' | 'error') => void
}) {
  const [query, setQuery] = useState('')
  const [statusFilter, setStatusFilter] = useState('TODOS')
  const [editing, setEditing] = useState<Student | null>(null)
  const [modalOpen, setModalOpen] = useState(false)
  const [busy, setBusy] = useState(false)
  const canEdit = canManageStudents(session.role)
  const filtered = useMemo(() => {
    const needle = query.trim().toLocaleLowerCase('pt-BR')
    return students
      .filter((student) => statusFilter === 'TODOS' || student.status === statusFilter)
      .filter((student) =>
        !needle ||
        [student.name, student.email, student.phone, student.enrollmentCode]
          .some((value) => value?.toLocaleLowerCase('pt-BR').includes(needle)),
      )
      .sort((a, b) => a.name.localeCompare(b.name, 'pt-BR'))
  }, [query, statusFilter, students])

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const name = String(form.get('name') ?? '').trim()
    const dueDay = Number(form.get('dueDay') ?? 10)
    if (!name) {
      onNotify('Informe o nome do aluno.', 'error')
      return
    }
    if (!Number.isInteger(dueDay) || dueDay < 1 || dueDay > 31) {
      onNotify('O vencimento deve ser um dia entre 1 e 31.', 'error')
      return
    }

    setBusy(true)
    try {
      await onSave(editing?.id, {
        name: name.slice(0, 80),
        phone: String(form.get('phone') ?? '').trim().slice(0, 30),
        email: String(form.get('email') ?? '').trim().slice(0, 100),
        modality: String(form.get('modality') ?? 'MUSCULACAO'),
        planName: String(form.get('planName') ?? 'Plano Mensal').trim().slice(0, 60),
        monthlyFeeCents: parseBRL(String(form.get('monthlyFee') ?? '0')),
        status: String(form.get('status') ?? 'ATIVO'),
        dueDay,
        checkInsCount: editing?.checkInsCount ?? 0,
        notes: String(form.get('notes') ?? '').trim().slice(0, 400),
        enrollmentCode: String(form.get('enrollmentCode') ?? '').trim().slice(0, 24),
        enrollmentDate: String(form.get('enrollmentDate') ?? '').trim().slice(0, 20),
        cpf: String(form.get('cpf') ?? '').trim().slice(0, 20),
        birthDate: String(form.get('birthDate') ?? '').trim().slice(0, 20),
        address: String(form.get('address') ?? '').trim().slice(0, 160),
        emergencyContact: String(form.get('emergencyContact') ?? '').trim().slice(0, 100),
      })
      setModalOpen(false)
      setEditing(null)
    } catch (error) {
      onNotify(error instanceof Error ? error.message : 'Não foi possível salvar o aluno.', 'error')
    } finally {
      setBusy(false)
    }
  }

  async function updateCheckIns(student: Student, delta: number) {
    try {
      await onSave(student.id, {
        checkInsCount: Math.max(0, student.checkInsCount + delta),
      })
      onNotify(delta > 0 ? `Check-in registrado para ${student.name}.` : 'Frequência atualizada.')
    } catch (error) {
      onNotify(error instanceof Error ? error.message : 'Não foi possível registrar o check-in.', 'error')
    }
  }

  async function changeStatus(student: Student, status: string) {
    try {
      await onSave(student.id, { status })
      onNotify(`Status de ${student.name} atualizado.`)
    } catch (error) {
      onNotify(error instanceof Error ? error.message : 'Não foi possível atualizar o status.', 'error')
    }
  }

  async function deleteStudent(student: Student) {
    if (!window.confirm(`Remover o cadastro de ${student.name}?`)) return
    try {
      await onDelete(student.id)
      onNotify('Aluno removido.')
    } catch (error) {
      onNotify(error instanceof Error ? error.message : 'Não foi possível remover o aluno.', 'error')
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
              <span aria-hidden="true">＋</span> Novo aluno
            </button>
          ) : undefined
        }
        description="Matrículas, planos e frequência em um só lugar."
        eyebrow="RELACIONAMENTO"
        title="Alunos"
      />

      <section className="surface-card">
        <div className="toolbar">
          <label className="search-box">
            <span aria-hidden="true">⌕</span>
            <input
              onChange={(event) => setQuery(event.target.value)}
              placeholder="Buscar por nome, e-mail ou matrícula"
              value={query}
            />
          </label>
          <select
            aria-label="Filtrar por status"
            className="select-control"
            onChange={(event) => setStatusFilter(event.target.value)}
            value={statusFilter}
          >
            <option value="TODOS">Todos os status</option>
            {STUDENT_STATUSES.map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <span className="result-count">{filtered.length} alunos</span>
        </div>

        {filtered.length ? (
          <div className="table-scroll">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Aluno</th>
                  <th>Plano / modalidade</th>
                  <th>Mensalidade</th>
                  <th>Frequência</th>
                  <th>Status</th>
                  <th><span className="sr-only">Ações</span></th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((student) => (
                  <tr key={student.id}>
                    <td>
                      <div className="person-cell">
                        <span className="avatar avatar-soft">{student.name.slice(0, 1).toUpperCase()}</span>
                        <span>
                          <strong>{student.name}</strong>
                          <small>{student.email || student.phone || student.enrollmentCode || 'Sem contato cadastrado'}</small>
                        </span>
                      </div>
                    </td>
                    <td>
                      <strong>{student.planName || 'Plano Mensal'}</strong>
                      <small className="table-subtext">{labelFor(MODALITIES, student.modality)}</small>
                    </td>
                    <td>{formatBRL(student.monthlyFeeCents)}</td>
                    <td>
                      {student.checkInsCount}
                      {session.role === 'PROFESSOR' ? (
                        <button
                          className="mini-action"
                          onClick={() => void updateCheckIns(student, 1)}
                          type="button"
                        >
                          + Check-in
                        </button>
                      ) : null}
                    </td>
                    <td>
                      {canEdit ? (
                        <select
                          aria-label={`Status de ${student.name}`}
                          className={`status-select status-${student.status.toLowerCase()}`}
                          onChange={(event) => void changeStatus(student, event.target.value)}
                          value={student.status}
                        >
                          {STUDENT_STATUSES.map(([value, label]) => (
                            <option key={value} value={value}>{label}</option>
                          ))}
                        </select>
                      ) : (
                        <span className={`status-pill status-${student.status.toLowerCase()}`}>
                          {labelFor(STUDENT_STATUSES, student.status)}
                        </span>
                      )}
                    </td>
                    <td>
                      <div className="row-actions">
                        {canEdit ? (
                          <>
                            <button
                              className="icon-button"
                              onClick={() => {
                                setEditing(student)
                                setModalOpen(true)
                              }}
                              title="Editar aluno"
                              type="button"
                            >
                              ✎
                            </button>
                            <button
                              className="icon-button icon-danger"
                              onClick={() => void deleteStudent(student)}
                              title="Remover aluno"
                              type="button"
                            >
                              ×
                            </button>
                          </>
                        ) : session.role !== 'ALUNO' ? (
                          <button
                            className="mini-action"
                            onClick={() => void updateCheckIns(student, 1)}
                            type="button"
                          >
                            Check-in
                          </button>
                        ) : null}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <EmptyState
            description={query ? 'Tente outra busca ou limpe os filtros.' : 'Cadastre o primeiro aluno para começar.'}
            title={query ? 'Nenhum resultado' : 'Sua lista está vazia'}
          />
        )}
      </section>

      {modalOpen ? (
        <Modal
          description="Preencha os dados principais da matrícula."
          onClose={() => {
            setModalOpen(false)
            setEditing(null)
          }}
          title={editing ? 'Editar aluno' : 'Novo aluno'}
        >
          <form className="form-grid" onSubmit={(event) => void submit(event)}>
            <FormField className="span-2" label="Nome completo">
              <input defaultValue={editing?.name ?? ''} maxLength={80} name="name" required />
            </FormField>
            <FormField label="Telefone / WhatsApp">
              <input defaultValue={editing?.phone ?? ''} maxLength={30} name="phone" />
            </FormField>
            <FormField label="E-mail">
              <input defaultValue={editing?.email ?? ''} maxLength={100} name="email" type="email" />
            </FormField>
            <FormField label="Modalidade">
              <select defaultValue={editing?.modality ?? 'MUSCULACAO'} name="modality">
                {MODALITIES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
              </select>
            </FormField>
            <FormField label="Plano">
              <input defaultValue={editing?.planName ?? 'Plano Mensal'} maxLength={60} name="planName" required />
            </FormField>
            <FormField label="Mensalidade (R$)">
              <input
                defaultValue={editing ? (editing.monthlyFeeCents / 100).toFixed(2) : ''}
                min="0"
                name="monthlyFee"
                step="0.01"
                type="number"
              />
            </FormField>
            <FormField label="Vencimento">
              <input defaultValue={editing?.dueDay ?? 10} max="31" min="1" name="dueDay" type="number" />
            </FormField>
            <FormField label="Status">
              <select defaultValue={editing?.status ?? 'ATIVO'} name="status">
                {STUDENT_STATUSES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
              </select>
            </FormField>
            <FormField label="Código de matrícula">
              <input defaultValue={editing?.enrollmentCode ?? ''} maxLength={24} name="enrollmentCode" />
            </FormField>
            <FormField label="Data de matrícula">
              <input defaultValue={editing?.enrollmentDate ?? ''} name="enrollmentDate" type="date" />
            </FormField>
            <FormField label="CPF">
              <input defaultValue={editing?.cpf ?? ''} maxLength={20} name="cpf" />
            </FormField>
            <FormField label="Nascimento">
              <input defaultValue={editing?.birthDate ?? ''} name="birthDate" type="date" />
            </FormField>
            <FormField className="span-2" label="Endereço">
              <input defaultValue={editing?.address ?? ''} maxLength={160} name="address" />
            </FormField>
            <FormField className="span-2" label="Contato de emergência">
              <input defaultValue={editing?.emergencyContact ?? ''} maxLength={100} name="emergencyContact" />
            </FormField>
            <FormField className="span-2" label="Observações">
              <textarea defaultValue={editing?.notes ?? ''} maxLength={400} name="notes" rows={3} />
            </FormField>
            <div className="form-actions span-2">
              <button className="button button-quiet" onClick={() => setModalOpen(false)} type="button">
                Cancelar
              </button>
              <button className="button button-primary" disabled={busy} type="submit">
                {busy ? 'Salvando…' : 'Salvar aluno'}
              </button>
            </div>
          </form>
        </Modal>
      ) : null}
    </div>
  )
}
