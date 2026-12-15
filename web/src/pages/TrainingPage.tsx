import { useMemo, useState } from 'react'
import type { FormEvent } from 'react'
import type { PhysicalAssessment, StudioSession, WorkoutPlan } from '../types'
import { canManageTraining } from '../types'
import { EmptyState, FormField, Modal, PageHeader } from '../components/ui'

const WORKOUT_TYPES = [
  ['HIPERTROFIA', 'Hipertrofia'],
  ['FUNCIONAL', 'Funcional'],
  ['WOD', 'WOD'],
  ['REABILITACAO', 'Reabilitação'],
  ['HIIT', 'HIIT'],
] as const
const LEVELS = [
  ['INICIANTE', 'Iniciante'],
  ['INTERMEDIARIO', 'Intermediário'],
  ['AVANCADO', 'Avançado'],
] as const

type TrainingRecord = WorkoutPlan | PhysicalAssessment

export function TrainingPage({
  session,
  workouts,
  assessments,
  onSaveWorkout,
  onDeleteWorkout,
  onSaveAssessment,
  onDeleteAssessment,
  onNotify,
}: {
  session: StudioSession
  workouts: WorkoutPlan[]
  assessments: PhysicalAssessment[]
  onSaveWorkout: (id: string | undefined, fields: Record<string, unknown>) => Promise<void>
  onDeleteWorkout: (id: string) => Promise<void>
  onSaveAssessment: (id: string | undefined, fields: Record<string, unknown>) => Promise<void>
  onDeleteAssessment: (id: string) => Promise<void>
  onNotify: (message: string, type?: 'success' | 'error') => void
}) {
  const [tab, setTab] = useState<'workouts' | 'assessments'>('workouts')
  const [workoutEditing, setWorkoutEditing] = useState<WorkoutPlan | null>(null)
  const [assessmentEditing, setAssessmentEditing] = useState<PhysicalAssessment | null>(null)
  const [modalOpen, setModalOpen] = useState(false)
  const [busy, setBusy] = useState(false)
  const canEdit = canManageTraining(session.role)
  const ownName = (session.linkedStudentName || session.displayName).trim().toLocaleLowerCase('pt-BR')
  const visibleWorkouts = useMemo(
    () => session.role === 'ALUNO'
      ? workouts.filter((item) => item.studentName.trim().toLocaleLowerCase('pt-BR') === ownName)
      : workouts,
    [ownName, session.role, workouts],
  )
  const visibleAssessments = useMemo(
    () => session.role === 'ALUNO'
      ? assessments.filter((item) => item.studentName.trim().toLocaleLowerCase('pt-BR') === ownName)
      : assessments,
    [assessments, ownName, session.role],
  )
  const records: TrainingRecord[] = tab === 'workouts' ? visibleWorkouts : visibleAssessments

  async function submitWorkout(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const title = String(form.get('title') ?? '').trim()
    const studentName = String(form.get('studentName') ?? '').trim()
    const exercisesText = String(form.get('exercisesText') ?? '').trim()
    const durationMinutes = Number(form.get('durationMinutes') ?? 50)
    if (!title || !exercisesText || !Number.isInteger(durationMinutes) || durationMinutes < 5 || durationMinutes > 240) {
      onNotify('Informe o nome, os exercícios e uma duração entre 5 e 240 minutos.', 'error')
      return
    }

    setBusy(true)
    try {
      await onSaveWorkout(workoutEditing?.id, {
        title: title.slice(0, 80),
        studentName: studentName.slice(0, 80),
        modality: String(form.get('modality') ?? 'HIPERTROFIA'),
        level: String(form.get('level') ?? 'INTERMEDIARIO'),
        exercisesText: exercisesText.slice(0, 1200),
        durationMinutes,
      })
      setModalOpen(false)
      setWorkoutEditing(null)
    } catch (error) {
      onNotify(error instanceof Error ? error.message : 'Não foi possível salvar o treino.', 'error')
    } finally {
      setBusy(false)
    }
  }

  async function submitAssessment(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const studentName = String(form.get('studentName') ?? '').trim()
    const weightKg = Number(form.get('weightKg'))
    const heightCm = Number(form.get('heightCm'))
    const bodyFatPercent = Number(form.get('bodyFatPercent'))
    const waistCm = Number(form.get('waistCm'))
    if (!studentName || !Number.isFinite(weightKg) || weightKg < 20 || weightKg > 350 ||
      !Number.isFinite(heightCm) || heightCm < 80 || heightCm > 250 ||
      !Number.isFinite(bodyFatPercent) || bodyFatPercent < 2 || bodyFatPercent > 70 ||
      !Number.isFinite(waistCm) || waistCm < 30 || waistCm > 200) {
      onNotify('Confira os dados: peso 20–350 kg, altura 80–250 cm, gordura 2–70% e cintura 30–200 cm.', 'error')
      return
    }

    setBusy(true)
    try {
      await onSaveAssessment(assessmentEditing?.id, {
        studentName: studentName.slice(0, 80),
        weightKg,
        heightCm,
        bodyFatPercent,
        waistCm,
        notes: String(form.get('notes') ?? '').trim().slice(0, 400),
      })
      setModalOpen(false)
      setAssessmentEditing(null)
    } catch (error) {
      onNotify(error instanceof Error ? error.message : 'Não foi possível salvar a avaliação.', 'error')
    } finally {
      setBusy(false)
    }
  }

  async function deleteRecord(record: TrainingRecord) {
    if (!window.confirm(`Remover "${'exercisesText' in record ? record.title : `avaliação de ${record.studentName}`} "?`)) return
    try {
      if ('exercisesText' in record) await onDeleteWorkout(record.id)
      else await onDeleteAssessment(record.id)
      onNotify('Registro removido.')
    } catch (error) {
      onNotify(error instanceof Error ? error.message : 'Não foi possível remover o registro.', 'error')
    }
  }

  function openCreate() {
    setWorkoutEditing(null)
    setAssessmentEditing(null)
    setModalOpen(true)
  }

  return (
    <div className="page-stack">
      <PageHeader
        action={canEdit ? <button className="button button-primary" onClick={openCreate} type="button"><span aria-hidden="true">＋</span> {tab === 'workouts' ? 'Novo treino' : 'Nova avaliação'}</button> : undefined}
        description="Prescrição de treinos e acompanhamento da evolução física."
        eyebrow="EVOLUÇÃO"
        title="Treinos e avaliações"
      />
      <section className="surface-card">
        <div className="section-heading finance-heading">
          <div className="segmented-control" role="tablist" aria-label="Treinos e avaliações">
            <button aria-selected={tab === 'workouts'} className={tab === 'workouts' ? 'segment is-selected' : 'segment'} onClick={() => setTab('workouts')} role="tab" type="button">Planos de treino</button>
            <button aria-selected={tab === 'assessments'} className={tab === 'assessments' ? 'segment is-selected' : 'segment'} onClick={() => setTab('assessments')} role="tab" type="button">Avaliações físicas</button>
          </div>
          <span className="result-count">{records.length} registros</span>
        </div>

        {tab === 'workouts' ? (
          visibleWorkouts.length ? (
            <div className="training-grid">
              {visibleWorkouts.map((workout) => (
                <article className="training-card" key={workout.id}>
                  <div className="training-card-top"><span className="training-symbol">✦</span><span className="training-level">{LEVELS.find(([key]) => key === workout.level)?.[1] ?? workout.level}</span></div>
                  <h2>{workout.title}</h2>
                  <p className="training-student">{workout.studentName || 'Plano geral'} · {WORKOUT_TYPES.find(([key]) => key === workout.modality)?.[1] ?? workout.modality}</p>
                  <pre className="exercise-list">{workout.exercisesText}</pre>
                  <div className="training-card-footer"><span>{workout.durationMinutes} min</span>{canEdit ? <div className="row-actions"><button className="icon-button" onClick={() => { setWorkoutEditing(workout); setAssessmentEditing(null); setModalOpen(true) }} title="Editar treino" type="button">✎</button><button className="icon-button icon-danger" onClick={() => void deleteRecord(workout)} title="Remover treino" type="button">×</button></div> : null}</div>
                </article>
              ))}
            </div>
          ) : <EmptyState description={session.role === 'ALUNO' ? 'Quando seu professor publicar um plano, ele aparecerá aqui.' : 'Cadastre o primeiro plano de exercícios.'} title="Nenhum treino disponível" />
        ) : (
          visibleAssessments.length ? (
            <div className="table-scroll">
              <table className="data-table">
                <thead><tr><th>Aluno</th><th>Peso</th><th>Altura</th><th>IMC</th><th>Gordura</th><th>Cintura</th><th><span className="sr-only">Ações</span></th></tr></thead>
                <tbody>
                  {visibleAssessments.map((assessment) => {
                    const height = assessment.heightCm / 100
                    const bmi = height ? assessment.weightKg / (height * height) : 0
                    return <tr key={assessment.id}>
                      <td><div className="person-cell"><span className="avatar avatar-soft">{assessment.studentName.slice(0, 1).toUpperCase()}</span><strong>{assessment.studentName}</strong></div></td>
                      <td>{assessment.weightKg} kg</td><td>{assessment.heightCm} cm</td>
                      <td><span className="bmi-value">{bmi.toFixed(1)}</span></td><td>{assessment.bodyFatPercent}%</td><td>{assessment.waistCm} cm</td>
                      <td><div className="row-actions">{canEdit ? <><button className="icon-button" onClick={() => { setAssessmentEditing(assessment); setWorkoutEditing(null); setModalOpen(true) }} title="Editar avaliação" type="button">✎</button><button className="icon-button icon-danger" onClick={() => void deleteRecord(assessment)} title="Remover avaliação" type="button">×</button></> : null}</div></td>
                    </tr>
                  })}
                </tbody>
              </table>
            </div>
          ) : <EmptyState description={session.role === 'ALUNO' ? 'Seu histórico de avaliações aparecerá aqui.' : 'Registre medidas para acompanhar os resultados.'} title="Nenhuma avaliação" />
        )}
      </section>

      {modalOpen && tab === 'workouts' ? (
        <Modal description="Escreva a prescrição do treino e associe ao aluno." onClose={() => setModalOpen(false)} title={workoutEditing ? 'Editar treino' : 'Novo treino'}>
          <form className="form-grid" onSubmit={(event) => void submitWorkout(event)}>
            <FormField className="span-2" label="Nome do treino"><input defaultValue={workoutEditing?.title ?? ''} maxLength={80} name="title" required /></FormField>
            <FormField label="Aluno (opcional)"><input defaultValue={workoutEditing?.studentName ?? ''} maxLength={80} name="studentName" /></FormField>
            <FormField label="Modalidade"><select defaultValue={workoutEditing?.modality ?? 'HIPERTROFIA'} name="modality">{WORKOUT_TYPES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></FormField>
            <FormField label="Nível"><select defaultValue={workoutEditing?.level ?? 'INTERMEDIARIO'} name="level">{LEVELS.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></FormField>
            <FormField label="Duração (min)"><input defaultValue={workoutEditing?.durationMinutes ?? 50} max="240" min="5" name="durationMinutes" type="number" /></FormField>
            <FormField className="span-2" label="Exercícios e instruções"><textarea defaultValue={workoutEditing?.exercisesText ?? ''} maxLength={1200} name="exercisesText" required rows={7} /></FormField>
            <div className="form-actions span-2"><button className="button button-quiet" onClick={() => setModalOpen(false)} type="button">Cancelar</button><button className="button button-primary" disabled={busy} type="submit">{busy ? 'Salvando…' : 'Salvar treino'}</button></div>
          </form>
        </Modal>
      ) : null}
      {modalOpen && tab === 'assessments' ? (
        <Modal description="Registre medidas para acompanhar a evolução." onClose={() => setModalOpen(false)} title={assessmentEditing ? 'Editar avaliação' : 'Nova avaliação'}>
          <form className="form-grid" onSubmit={(event) => void submitAssessment(event)}>
            <FormField className="span-2" label="Aluno"><input defaultValue={assessmentEditing?.studentName ?? ''} maxLength={80} name="studentName" required /></FormField>
            <FormField label="Peso (kg)"><input defaultValue={assessmentEditing?.weightKg ?? ''} max="350" min="20" name="weightKg" required step="0.1" type="number" /></FormField>
            <FormField label="Altura (cm)"><input defaultValue={assessmentEditing?.heightCm ?? ''} max="250" min="80" name="heightCm" required step="0.1" type="number" /></FormField>
            <FormField label="Gordura corporal (%)"><input defaultValue={assessmentEditing?.bodyFatPercent ?? ''} max="70" min="2" name="bodyFatPercent" required step="0.1" type="number" /></FormField>
            <FormField label="Cintura (cm)"><input defaultValue={assessmentEditing?.waistCm ?? ''} max="200" min="30" name="waistCm" required step="0.1" type="number" /></FormField>
            <FormField className="span-2" label="Observações"><textarea defaultValue={assessmentEditing?.notes ?? ''} maxLength={400} name="notes" rows={3} /></FormField>
            <div className="form-actions span-2"><button className="button button-quiet" onClick={() => setModalOpen(false)} type="button">Cancelar</button><button className="button button-primary" disabled={busy} type="submit">{busy ? 'Salvando…' : 'Salvar avaliação'}</button></div>
          </form>
        </Modal>
      ) : null}
    </div>
  )
}
