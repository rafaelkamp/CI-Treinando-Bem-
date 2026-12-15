import { useMemo, useState } from 'react'
import type { FormEvent } from 'react'
import type { Comanda, FinancialTransaction, PartnerServiceAttendance, Student } from '../types'
import { PAYMENT_METHODS, formatBRL, normalizeCompetenceMonth, parseBRL } from '../types'
import { summarizePartnerAttendances } from '../lib/partners'
import { EmptyState, FormField, MetricCard, Modal, PageHeader } from '../components/ui'

const CATEGORIES = [
  ['MENSALIDADE', 'Mensalidade'],
  ['PLANO', 'Plano'],
  ['COMANDA', 'Comanda'],
  ['AVALIACAO', 'Avaliação'],
  ['DESPESA_FIXA', 'Despesa fixa'],
  ['FOLHA', 'Folha / professores'],
  ['MANUTENCAO', 'Manutenção'],
  ['EQUIPAMENTO', 'Equipamento'],
  ['OUTRO', 'Outro'],
] as const
type SaveTransaction = (id: string | undefined, fields: Record<string, unknown>) => Promise<void>
type SaveComanda = (id: string | undefined, fields: Record<string, unknown>) => Promise<void>

export function FinancePage({
  transactions,
  comandas,
  students,
  partnerAttendances,
  onSaveTransaction,
  onDeleteTransaction,
  onSaveComanda,
  onCloseComanda,
  onGenerateTuition,
  tuitionDataReady,
  onDeleteComanda,
  onOpenPartners,
  onNotify,
}: {
  transactions: FinancialTransaction[]
  comandas: Comanda[]
  students: Student[]
  partnerAttendances: PartnerServiceAttendance[]
  onSaveTransaction: SaveTransaction
  onDeleteTransaction: (id: string) => Promise<void>
  onSaveComanda: SaveComanda
  onCloseComanda: (comanda: Comanda, paymentMethod: string) => Promise<void>
  onGenerateTuition: (competenceMonth: string) => Promise<number>
  tuitionDataReady: boolean
  onDeleteComanda: (id: string) => Promise<void>
  onOpenPartners: () => void
  onNotify: (message: string, type?: 'success' | 'error') => void
}) {
  const [tab, setTab] = useState<'transactions' | 'comandas'>('transactions')
  const [editing, setEditing] = useState<FinancialTransaction | null>(null)
  const [transactionModal, setTransactionModal] = useState(false)
  const [comandaModal, setComandaModal] = useState(false)
  const [tuitionModal, setTuitionModal] = useState(false)
  const [closingComanda, setClosingComanda] = useState<Comanda | null>(null)
  const [editingComanda, setEditingComanda] = useState<Comanda | null>(null)
  const [busy, setBusy] = useState(false)
  const [now] = useState(() => new Date())
  const monthKey = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`
  const normalizedMonth = normalizeCompetenceMonth(monthKey)
  const currentTransactions = useMemo(
    () => transactions.filter((item) => normalizeCompetenceMonth(item.competenceMonth ?? '') === normalizedMonth),
    [normalizedMonth, transactions],
  )
  const income = currentTransactions
    .filter((item) => item.type === 'RECEITA' && item.status === 'PAGO')
    .reduce((sum, item) => sum + item.amountCents, 0)
  const expenses = currentTransactions
    .filter((item) => item.type === 'DESPESA' && item.status === 'PAGO')
    .reduce((sum, item) => sum + item.amountCents, 0)
  const pending = transactions.filter((item) => item.status === 'PENDENTE').length
  const openComandas = comandas.filter((comanda) => comanda.status === 'ABERTA')
  const monthLabel = `${String(now.getMonth() + 1).padStart(2, '0')}/${now.getFullYear()}`
  const partnerSummary = summarizePartnerAttendances(
    partnerAttendances.filter(
      (item) => item.competenceMonth.toLowerCase() === monthLabel.toLowerCase(),
    ),
  )

  async function submitTuition(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const competenceMonth = String(form.get('competenceMonth') ?? '').trim()
    if (!/^(0?[1-9]|1[0-2])\/\d{4}$|^\d{4}-(0?[1-9]|1[0-2])$/.test(competenceMonth)) {
      onNotify('Use o formato MM/AAAA ou AAAA-MM para a competência.', 'error')
      return
    }

    setBusy(true)
    try {
      const count = await onGenerateTuition(competenceMonth)
      onNotify(count ? `${count} mensalidade(s) gerada(s).` : 'Não há mensalidades novas para essa competência.')
      setTuitionModal(false)
    } catch (error) {
      onNotify(error instanceof Error ? error.message : 'Não foi possível gerar as mensalidades.', 'error')
    } finally {
      setBusy(false)
    }
  }

  async function submitTransaction(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const title = String(form.get('title') ?? '').trim()
    const amountCents = parseBRL(String(form.get('amount') ?? ''))
    if (!title || title.length > 100 || amountCents <= 0 || amountCents > 100_000_000) {
      onNotify('Informe uma descrição e um valor entre R$ 0,01 e R$ 1.000.000,00.', 'error')
      return
    }

    setBusy(true)
    try {
      await onSaveTransaction(editing?.id, {
        title,
        category: String(form.get('category') ?? 'OUTRO'),
        type: String(form.get('type') ?? 'RECEITA'),
        amountCents,
        status: String(form.get('status') ?? 'PENDENTE'),
        paymentMethod: String(form.get('paymentMethod') ?? 'PIX'),
        studentName: String(form.get('studentName') ?? '').trim().slice(0, 80),
        dueDate: String(form.get('dueDate') ?? '').slice(0, 20),
        competenceMonth: String(form.get('competenceMonth') ?? '').slice(0, 16),
        notes: String(form.get('notes') ?? '').trim().slice(0, 300),
      })
      setTransactionModal(false)
      setEditing(null)
    } catch (error) {
      onNotify(error instanceof Error ? error.message : 'Não foi possível salvar o lançamento.', 'error')
    } finally {
      setBusy(false)
    }
  }

  async function submitComanda(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const studentName = String(form.get('studentName') ?? '').trim()
    const itemsSummary = String(form.get('itemsSummary') ?? '').trim()
    const itemsCount = Number(form.get('itemsCount') ?? 1)
    const totalCents = parseBRL(String(form.get('total') ?? ''))
    if (!studentName || !itemsSummary || !Number.isInteger(itemsCount) || itemsCount < 1 || itemsCount > 100 || totalCents > 100_000_000) {
      onNotify('Confira o aluno, os itens e os valores informados.', 'error')
      return
    }

    setBusy(true)
    try {
      await onSaveComanda(editingComanda?.id, {
        studentName: studentName.slice(0, 80),
        itemsSummary: itemsSummary.slice(0, 300),
        itemsCount,
        totalCents,
        ...(editingComanda ? {} : { status: 'ABERTA' }),
      })
      setComandaModal(false)
      setEditingComanda(null)
    } catch (error) {
      onNotify(error instanceof Error ? error.message : 'Não foi possível criar a comanda.', 'error')
    } finally {
      setBusy(false)
    }
  }

  async function changeTransactionStatus(transaction: FinancialTransaction, status: string) {
    try {
      await onSaveTransaction(transaction.id, { status, paymentMethod: transaction.paymentMethod || 'PIX' })
      onNotify('Status do lançamento atualizado.')
    } catch (error) {
      onNotify(error instanceof Error ? error.message : 'Não foi possível atualizar o lançamento.', 'error')
    }
  }

  async function removeTransaction(transaction: FinancialTransaction) {
    if (!window.confirm(`Remover o lançamento "${transaction.title}"?`)) return
    try {
      await onDeleteTransaction(transaction.id)
      onNotify('Lançamento removido.')
    } catch (error) {
      onNotify(error instanceof Error ? error.message : 'Não foi possível remover o lançamento.', 'error')
    }
  }

  async function submitCloseComanda(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!closingComanda) return
    const form = new FormData(event.currentTarget)
    try {
      setBusy(true)
      await onCloseComanda(closingComanda, String(form.get('paymentMethod') ?? 'PIX'))
      onNotify('Comanda fechada e pagamento registrado.')
      setClosingComanda(null)
    } catch (error) {
      onNotify(error instanceof Error ? error.message : 'Não foi possível fechar a comanda.', 'error')
    } finally {
      setBusy(false)
    }
  }

  async function removeComanda(comanda: Comanda) {
    if (!window.confirm(`Remover a comanda de ${comanda.studentName}?`)) return
    try {
      await onDeleteComanda(comanda.id)
      onNotify('Comanda removida.')
    } catch (error) {
      onNotify(error instanceof Error ? error.message : 'Não foi possível remover a comanda.', 'error')
    }
  }

  return (
    <div className="page-stack">
      <PageHeader
        action={
          <div className="header-actions">
            {tab === 'transactions' ? <button className="button button-quiet" disabled={!tuitionDataReady} onClick={() => setTuitionModal(true)} title={tuitionDataReady ? 'Gerar cobranças pendentes da competência' : 'Aguarde o carregamento de alunos e lançamentos'} type="button">Gerar mensalidades</button> : null}
            <button
              className="button button-primary"
              onClick={() => tab === 'transactions' ? setTransactionModal(true) : setComandaModal(true)}
              type="button"
            >
              <span aria-hidden="true">＋</span> {tab === 'transactions' ? 'Novo lançamento' : 'Nova comanda'}
            </button>
          </div>
        }
        description="Acompanhe entradas, despesas e comandas do espaço."
        eyebrow="GESTÃO"
        title="Financeiro"
      />

      <section className="metric-grid metric-grid-three">
        <MetricCard detail="No mês selecionado" label="Receitas recebidas" tone="green" value={formatBRL(income)} />
        <MetricCard detail="No mês selecionado" label="Despesas pagas" tone="rose" value={formatBRL(expenses)} />
        <MetricCard detail={`${openComandas.length} comandas abertas`} label="Lançamentos pendentes" tone="amber" value={pending.toString()} />
      </section>

      <section className="surface-card partner-finance-card">
        <div className="section-heading">
          <div>
            <p className="eyebrow">SERVIÇOS TERCEIROS · {monthLabel}</p>
            <h2>Repasses de terceiros</h2>
          </div>
          <button className="button button-quiet button-small" onClick={onOpenPartners} type="button">
            Abrir parceiros
          </button>
        </div>
        <div className="partner-finance-stats">
          <div>
            <span>Atendimentos</span>
            <strong>{partnerSummary.totalAttendances}</strong>
          </div>
          <div>
            <span>Repasse estúdio</span>
            <strong className="is-green">{formatBRL(partnerSummary.totalStudioFeeCents)}</strong>
          </div>
          <div>
            <span>Pendente</span>
            <strong className={partnerSummary.pendingStudioFeeCents > 0 ? 'is-amber' : 'is-green'}>
              {formatBRL(partnerSummary.pendingStudioFeeCents)}
            </strong>
          </div>
        </div>
      </section>

      <section className="surface-card">
        <div className="section-heading finance-heading">
          <div className="segmented-control" role="tablist" aria-label="Módulo financeiro">
            <button aria-selected={tab === 'transactions'} className={tab === 'transactions' ? 'segment is-selected' : 'segment'} onClick={() => setTab('transactions')} role="tab" type="button">Lançamentos</button>
            <button aria-selected={tab === 'comandas'} className={tab === 'comandas' ? 'segment is-selected' : 'segment'} onClick={() => setTab('comandas')} role="tab" type="button">Comandas <span className="segment-count">{openComandas.length}</span></button>
          </div>
          <span className="result-count">{tab === 'transactions' ? transactions.length : comandas.length} registros</span>
        </div>

        {tab === 'transactions' ? (
          transactions.length ? (
            <div className="table-scroll">
              <table className="data-table">
                <thead><tr><th>Lançamento</th><th>Categoria</th><th>Competência</th><th>Valor</th><th>Status</th><th><span className="sr-only">Ações</span></th></tr></thead>
                <tbody>
                  {transactions.map((transaction) => (
                    <tr key={transaction.id}>
                      <td><div className="transaction-title"><span className={transaction.type === 'DESPESA' ? 'transaction-mark is-expense' : 'transaction-mark'}>{transaction.type === 'DESPESA' ? '↗' : '↙'}</span><span><strong>{transaction.title}</strong><small>{transaction.studentName || transaction.paymentMethod}</small></span></div></td>
                      <td>{CATEGORIES.find(([key]) => key === transaction.category)?.[1] ?? transaction.category}</td>
                      <td>{transaction.competenceMonth || transaction.dueDate || '—'}</td>
                      <td><strong className={transaction.type === 'DESPESA' ? 'expense-value' : 'income-value'}>{transaction.type === 'DESPESA' ? '−' : '+'} {formatBRL(transaction.amountCents)}</strong></td>
                      <td><select aria-label={`Status de ${transaction.title}`} className={`status-select status-${transaction.status.toLowerCase()}`} onChange={(event) => void changeTransactionStatus(transaction, event.target.value)} value={transaction.status}><option value="PAGO">Pago</option><option value="PENDENTE">Pendente</option></select></td>
                      <td><div className="row-actions"><button className="icon-button" onClick={() => { setEditing(transaction); setTransactionModal(true) }} title="Editar lançamento" type="button">✎</button><button className="icon-button icon-danger" onClick={() => void removeTransaction(transaction)} title="Remover lançamento" type="button">×</button></div></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : <EmptyState description="Registre receitas e despesas para acompanhar o caixa." title="Nenhum lançamento ainda" />
        ) : (
          comandas.length ? (
            <div className="table-scroll">
              <table className="data-table">
                <thead><tr><th>Aluno</th><th>Itens</th><th>Quantidade</th><th>Total</th><th>Status</th><th><span className="sr-only">Ações</span></th></tr></thead>
                <tbody>
                  {comandas.map((comanda) => (
                    <tr key={comanda.id}>
                      <td><div className="person-cell"><span className="avatar avatar-peach">{comanda.studentName.slice(0, 1).toUpperCase()}</span><strong>{comanda.studentName}</strong></div></td>
                      <td className="comanda-items">{comanda.itemsSummary}</td>
                      <td>{comanda.itemsCount}</td>
                      <td><strong>{formatBRL(comanda.totalCents)}</strong></td>
                      <td><span className={`status-pill status-${comanda.status.toLowerCase()}`}>{comanda.status === 'ABERTA' ? 'Aberta' : 'Fechada'}</span></td>
                      <td><div className="row-actions">{comanda.status === 'ABERTA' ? <><button className="icon-button" onClick={() => { setEditingComanda(comanda); setComandaModal(true) }} title="Editar comanda" type="button">✎</button><button className="mini-action" onClick={() => setClosingComanda(comanda)} type="button">Fechar comanda</button></> : null}<button className="icon-button icon-danger" onClick={() => void removeComanda(comanda)} title="Remover comanda" type="button">×</button></div></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : <EmptyState description="Acompanhe consumos avulsos e serviços do seu espaço." title="Nenhuma comanda aberta" />
        )}
      </section>

      {transactionModal ? (
        <Modal description="Registre uma receita ou despesa." onClose={() => { setTransactionModal(false); setEditing(null) }} title={editing ? 'Editar lançamento' : 'Novo lançamento'}>
          <form className="form-grid" onSubmit={(event) => void submitTransaction(event)}>
            <FormField className="span-2" label="Descrição"><input defaultValue={editing?.title ?? ''} maxLength={100} name="title" required /></FormField>
            <FormField label="Tipo"><select defaultValue={editing?.type ?? 'RECEITA'} name="type"><option value="RECEITA">Receita</option><option value="DESPESA">Despesa</option></select></FormField>
            <FormField label="Categoria"><select defaultValue={editing?.category ?? 'MENSALIDADE'} name="category">{CATEGORIES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></FormField>
            <FormField label="Valor (R$)"><input defaultValue={editing ? (editing.amountCents / 100).toFixed(2) : ''} max="1000000" min="0.01" name="amount" required step="0.01" type="number" /></FormField>
            <FormField label="Status"><select defaultValue={editing?.status ?? 'PENDENTE'} name="status"><option value="PAGO">Pago</option><option value="PENDENTE">Pendente</option></select></FormField>
            <FormField label="Forma de pagamento"><select defaultValue={editing?.paymentMethod ?? 'PIX'} name="paymentMethod">{PAYMENT_METHODS.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></FormField>
            <FormField label="Competência"><input defaultValue={editing?.competenceMonth ?? monthKey} maxLength={16} name="competenceMonth" placeholder="AAAA-MM" /></FormField>
            <FormField label="Aluno (opcional)"><select defaultValue={editing?.studentName ?? ''} name="studentName"><option value="">Não vinculado</option>{students.map((student) => <option key={student.id} value={student.name}>{student.name}</option>)}</select></FormField>
            <FormField label="Vencimento"><input defaultValue={editing?.dueDate ?? ''} name="dueDate" type="date" /></FormField>
            <FormField className="span-2" label="Observações"><textarea defaultValue={editing?.notes ?? ''} maxLength={300} name="notes" rows={3} /></FormField>
            <div className="form-actions span-2"><button className="button button-quiet" onClick={() => { setTransactionModal(false); setEditing(null) }} type="button">Cancelar</button><button className="button button-primary" disabled={busy} type="submit">{busy ? 'Salvando…' : 'Salvar lançamento'}</button></div>
          </form>
        </Modal>
      ) : null}
      {comandaModal ? (
        <Modal description="Registre os itens consumidos pelo aluno." onClose={() => { setComandaModal(false); setEditingComanda(null) }} title={editingComanda ? 'Editar comanda' : 'Nova comanda'}>
          <form className="form-grid" onSubmit={(event) => void submitComanda(event)}>
            <FormField className="span-2" label="Aluno"><select defaultValue={editingComanda?.studentName ?? ''} disabled={Boolean(editingComanda)} name="studentName" required><option disabled value="">Selecione um aluno</option>{students.map((student) => <option key={student.id} value={student.name}>{student.name}</option>)}</select></FormField>
            <FormField className="span-2" label="Itens / descrição"><textarea defaultValue={editingComanda?.itemsSummary ?? ''} maxLength={300} name="itemsSummary" required rows={3} /></FormField>
            <FormField label="Quantidade de itens"><input defaultValue={editingComanda?.itemsCount ?? 1} max="100" min="1" name="itemsCount" type="number" /></FormField>
            <FormField label="Valor total (R$)"><input defaultValue={editingComanda ? (editingComanda.totalCents / 100).toFixed(2) : ''} max="1000000" min="0" name="total" required step="0.01" type="number" /></FormField>
            <div className="form-actions span-2"><button className="button button-quiet" onClick={() => { setComandaModal(false); setEditingComanda(null) }} type="button">Cancelar</button><button className="button button-primary" disabled={busy} type="submit">{busy ? 'Salvando…' : editingComanda ? 'Salvar comanda' : 'Criar comanda'}</button></div>
          </form>
        </Modal>
      ) : null}
      {tuitionModal ? (
        <Modal description="Gera cobranças pendentes para alunos ativos ou pendentes, sem duplicar uma competência já lançada." onClose={() => setTuitionModal(false)} title="Gerar mensalidades">
          <form className="form-grid" onSubmit={(event) => void submitTuition(event)}>
            <FormField className="span-2" label="Competência">
              <input defaultValue={monthLabel} maxLength={16} name="competenceMonth" placeholder="MM/AAAA" required />
            </FormField>
            <div className="form-actions span-2"><button className="button button-quiet" onClick={() => setTuitionModal(false)} type="button">Cancelar</button><button className="button button-primary" disabled={busy} type="submit">{busy ? 'Gerando…' : 'Gerar cobranças'}</button></div>
          </form>
        </Modal>
      ) : null}
      {closingComanda ? (
        <Modal description={`Registrar o recebimento de ${formatBRL(closingComanda.totalCents)}.`} onClose={() => setClosingComanda(null)} title="Fechar comanda">
          <form className="form-grid" onSubmit={(event) => void submitCloseComanda(event)}>
            <FormField className="span-2" label="Forma de pagamento">
              <select defaultValue="PIX" name="paymentMethod">{PAYMENT_METHODS.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select>
            </FormField>
            <div className="form-actions span-2"><button className="button button-quiet" onClick={() => setClosingComanda(null)} type="button">Cancelar</button><button className="button button-primary" disabled={busy} type="submit">{busy ? 'Fechando…' : 'Confirmar recebimento'}</button></div>
          </form>
        </Modal>
      ) : null}
    </div>
  )
}
