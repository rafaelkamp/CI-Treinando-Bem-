import { useMemo, useState } from 'react'
import type { FormEvent } from 'react'
import type { StudioSession, StudioUser, UserRole } from '../types'
import { ROLE_LABELS } from '../types'
import { EmptyState, FormField, Modal, PageHeader } from '../components/ui'

const ROLES = Object.entries(ROLE_LABELS) as [UserRole, string][]

export function UsersPage({
  session,
  users,
  onSave,
  onDelete,
  onNotify,
}: {
  session: StudioSession
  users: StudioUser[]
  onSave: (
    email: string,
    profile: { displayName: string; role: UserRole; active: boolean; linkedStudentName: string },
    isNew: boolean,
  ) => Promise<void>
  onDelete: (email: string) => Promise<void>
  onNotify: (message: string, type?: 'success' | 'error') => void
}) {
  const [query, setQuery] = useState('')
  const [editing, setEditing] = useState<StudioUser | null>(null)
  const [modalOpen, setModalOpen] = useState(false)
  const [busy, setBusy] = useState(false)
  const filtered = useMemo(() => {
    const needle = query.trim().toLocaleLowerCase('pt-BR')
    return users
      .filter((user) =>
        !needle || [user.email, user.displayName, user.linkedStudentName]
          .some((value) => value?.toLocaleLowerCase('pt-BR').includes(needle)),
      )
      .sort((a, b) => a.displayName.localeCompare(b.displayName, 'pt-BR'))
  }, [query, users])

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const email = String(form.get('email') ?? '').trim().toLowerCase()
    const displayName = String(form.get('displayName') ?? '').trim()
    const linkedStudentName = String(form.get('linkedStudentName') ?? '').trim()
    const role = String(form.get('role') ?? 'ALUNO') as UserRole
    const active = form.get('active') === 'on'
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) || email.length > 128 ||
      !displayName || displayName.length > 80 || !ROLES.some(([value]) => value === role) ||
      (role === 'ALUNO' && !linkedStudentName)) {
      onNotify('Confira o e-mail, nome, perfil e vínculo com aluno.', 'error')
      return
    }
    if (editing?.email.toLowerCase() === session.email.toLowerCase() &&
      (!active || role !== session.role)) {
      onNotify('Não é possível desativar ou alterar o próprio perfil de acesso.', 'error')
      return
    }

    setBusy(true)
    try {
      await onSave(email, { displayName, role, active, linkedStudentName }, !editing)
      setModalOpen(false)
      setEditing(null)
    } catch (error) {
      onNotify(error instanceof Error ? error.message : 'Não foi possível salvar o perfil.', 'error')
    } finally {
      setBusy(false)
    }
  }

  async function removeUser(user: StudioUser) {
    if (user.email.toLowerCase() === 'rafaelkamp@gmail.com') {
      onNotify('O administrador principal não pode ser removido.', 'error')
      return
    }
    if (user.email.toLowerCase() === session.email.toLowerCase()) {
      onNotify('Você não pode remover seu próprio acesso.', 'error')
      return
    }
    if (!window.confirm(`Remover o acesso de ${user.email}?`)) return
    try {
      await onDelete(user.email)
      onNotify('Acesso removido.')
    } catch (error) {
      onNotify(error instanceof Error ? error.message : 'Não foi possível remover o acesso.', 'error')
    }
  }

  return (
    <div className="page-stack">
      <PageHeader
        action={<button className="button button-primary" onClick={() => { setEditing(null); setModalOpen(true) }} type="button"><span aria-hidden="true">＋</span> Convidar pessoa</button>}
        description="Convide pessoas pelo e-mail Google e escolha o nível de acesso."
        eyebrow="EQUIPE"
        title="Usuários e permissões"
      />
      <div className="permission-note"><span className="permission-note-icon">i</span><p>O acesso é vinculado ao e-mail Google. A pessoa deve entrar com a mesma conta para acessar o workspace <strong>{session.workspaceOwnerUid}</strong>.</p></div>
      <section className="surface-card">
        <div className="toolbar">
          <label className="search-box"><span aria-hidden="true">⌕</span><input onChange={(event) => setQuery(event.target.value)} placeholder="Buscar por nome ou e-mail" value={query} /></label>
          <span className="result-count">{filtered.length} perfis</span>
        </div>
        {filtered.length ? (
          <div className="table-scroll">
            <table className="data-table">
              <thead><tr><th>Pessoa</th><th>Perfil de acesso</th><th>Aluno vinculado</th><th>Status</th><th><span className="sr-only">Ações</span></th></tr></thead>
              <tbody>
                {filtered.map((user) => (
                  <tr key={user.id}>
                    <td><div className="person-cell"><span className="avatar avatar-lilac">{user.displayName.slice(0, 1).toUpperCase()}</span><span><strong>{user.displayName}</strong><small>{user.email}</small></span></div></td>
                    <td><span className={`role-tag role-${user.role.toLowerCase()}`}>{ROLE_LABELS[user.role] ?? user.role}</span></td>
                    <td>{user.linkedStudentName || '—'}</td>
                    <td><span className={`status-pill ${user.active ? 'status-ativo' : 'status-inativo'}`}>{user.active ? 'Ativo' : 'Desativado'}</span></td>
                    <td><div className="row-actions"><button className="icon-button" onClick={() => { setEditing(user); setModalOpen(true) }} title="Editar perfil" type="button">✎</button><button className="icon-button icon-danger" onClick={() => void removeUser(user)} title="Remover acesso" type="button">×</button></div></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : <EmptyState description="Adicione professores, equipe administrativa e alunos." title="Nenhum perfil cadastrado" />}
      </section>
      {modalOpen ? (
        <Modal description="A pessoa entra com a conta Google cadastrada." onClose={() => { setModalOpen(false); setEditing(null) }} title={editing ? 'Editar acesso' : 'Convidar pessoa'}>
          <form className="form-grid" onSubmit={(event) => void submit(event)}>
            <FormField className="span-2" label="E-mail Google"><input defaultValue={editing?.email ?? ''} disabled={Boolean(editing)} maxLength={128} name="email" required type="email" /></FormField>
            <FormField className="span-2" label="Nome"><input defaultValue={editing?.displayName ?? ''} maxLength={80} name="displayName" required /></FormField>
            <FormField label="Perfil"><select defaultValue={editing?.role ?? 'ALUNO'} name="role">{ROLES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></FormField>
            <FormField label="Aluno vinculado"><input defaultValue={editing?.linkedStudentName ?? ''} maxLength={80} name="linkedStudentName" placeholder="Obrigatório para perfil Aluno" /></FormField>
            <label className="checkbox-field span-2"><input defaultChecked={editing?.active ?? true} name="active" type="checkbox" /><span>Acesso ativo</span></label>
            <div className="form-actions span-2"><button className="button button-quiet" onClick={() => setModalOpen(false)} type="button">Cancelar</button><button className="button button-primary" disabled={busy} type="submit">{busy ? 'Salvando…' : 'Salvar acesso'}</button></div>
          </form>
        </Modal>
      ) : null}
    </div>
  )
}
