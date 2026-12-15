import {
  addDoc,
  collection,
  deleteDoc,
  doc,
  serverTimestamp,
  updateDoc,
  writeBatch,
} from 'firebase/firestore'
import { requireFirestore } from '../firebase'
import { normalizeCompetenceMonth } from '../types'
import type { Comanda, FinancialTransaction, Student } from '../types'

export async function saveWorkspaceRecord(
  ownerUid: string,
  collectionName: string,
  id: string | undefined,
  fields: Record<string, unknown>,
): Promise<string> {
  const db = requireFirestore()
  const records = collection(db, 'users', ownerUid, collectionName)

  if (id) {
    await updateDoc(doc(records, id), {
      ...fields,
      updatedAt: serverTimestamp(),
    })
    return id
  }

  const created = await addDoc(records, {
    ...fields,
    userId: ownerUid,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  })
  return created.id
}

export async function removeWorkspaceRecord(
  ownerUid: string,
  collectionName: string,
  id: string,
): Promise<void> {
  await deleteDoc(doc(requireFirestore(), 'users', ownerUid, collectionName, id))
}

export async function closeComandaAndRecordPayment(
  ownerUid: string,
  comanda: Comanda,
  paymentMethod: string,
): Promise<void> {
  const db = requireFirestore()
  const batch = writeBatch(db)
  batch.update(doc(db, 'users', ownerUid, 'comandas', comanda.id), {
    status: 'FECHADA',
    updatedAt: serverTimestamp(),
  })

  if (comanda.totalCents > 0) {
    const transaction = doc(collection(db, 'users', ownerUid, 'transactions'))
    batch.set(transaction, {
      userId: ownerUid,
      title: `Comanda: ${comanda.studentName}`.slice(0, 100),
      category: 'COMANDA',
      type: 'RECEITA',
      amountCents: comanda.totalCents,
      status: 'PAGO',
      paymentMethod,
      studentName: comanda.studentName,
      dueDate: '',
      competenceMonth: '',
      notes: comanda.itemsSummary.slice(0, 300),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  }

  await batch.commit()
}

export async function generateMonthlyTuition(
  ownerUid: string,
  students: Student[],
  existingTransactions: FinancialTransaction[],
  competenceMonth: string,
): Promise<number> {
  const month = competenceMonth.trim().slice(0, 16)
  const monthPattern = /^(0?[1-9]|1[0-2])\/\d{4}$|^\d{4}-(0?[1-9]|1[0-2])$/
  if (!monthPattern.test(month)) {
    throw new Error('Use o formato MM/AAAA ou AAAA-MM para a competência.')
  }
  const normalizedMonth = normalizeCompetenceMonth(month)
  const [, year, numericMonth] = normalizedMonth.match(/^(\d{4})-(\d{2})$/) ?? []
  const monthAliases = year && numericMonth
    ? new Set([
      normalizedMonth,
      `${numericMonth}/${year}`,
      `${Number(numericMonth)}/${year}`,
      `${year}-${numericMonth}`,
    ])
    : new Set([month.toLowerCase()])

  const alreadyBilled = new Set(
    existingTransactions
      .filter((transaction) =>
        transaction.category === 'MENSALIDADE' &&
        transaction.type === 'RECEITA' &&
        (normalizeCompetenceMonth(transaction.competenceMonth ?? '') === normalizedMonth ||
          [...monthAliases].some((alias) => transaction.title.toLowerCase().includes(alias.toLowerCase()))),
      )
      .map((transaction) => transaction.studentName.trim().toLowerCase()),
  )
  const toCreate = students
    .filter((student) =>
      (student.status === 'ATIVO' || student.status === 'PENDENTE') &&
      student.monthlyFeeCents > 0 &&
      !alreadyBilled.has(student.name.trim().toLowerCase()),
    )
    .slice(0, 400)
  if (!toCreate.length) return 0

  const db = requireFirestore()
  const batch = writeBatch(db)
  const transactions = collection(db, 'users', ownerUid, 'transactions')
  for (const student of toCreate) {
    const transaction = doc(transactions)
    const dueDay = String(Math.max(1, Math.min(31, student.dueDay))).padStart(2, '0')
    batch.set(transaction, {
      userId: ownerUid,
      title: `Mensalidade ${month} - ${student.name}`.slice(0, 100),
      category: 'MENSALIDADE',
      type: 'RECEITA',
      amountCents: student.monthlyFeeCents,
      status: 'PENDENTE',
      paymentMethod: 'PIX',
      studentName: student.name.trim().slice(0, 80),
      dueDate: `${dueDay}/${month}`.slice(0, 20),
      competenceMonth: month,
      notes: `${student.planName} - Vencimento dia ${student.dueDay}`.slice(0, 300),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  }
  await batch.commit()
  return toCreate.length
}

export function workspaceCollectionPath(
  ownerUid: string,
  collectionName: string,
): string[] {
  return ['users', ownerUid, collectionName]
}

export function studioUsersCollectionPath(): string[] {
  return ['studio_users']
}
