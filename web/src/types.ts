export type UserRole =
  | 'ADMIN_TOTAL'
  | 'ADMIN_SEM_FINANCEIRO'
  | 'PROFESSOR'
  | 'ALUNO'

export interface StudioSession {
  uid: string
  email: string
  displayName: string
  workspaceOwnerUid: string
  role: UserRole
  linkedStudentName: string
  active: boolean
}

export interface Student {
  id: string
  userId: string
  name: string
  phone: string
  email: string
  modality: string
  planName: string
  monthlyFeeCents: number
  status: string
  dueDay: number
  checkInsCount: number
  notes: string
  enrollmentCode?: string
  enrollmentDate?: string
  cpf?: string
  birthDate?: string
  address?: string
  emergencyContact?: string
}

export interface GymClass {
  id: string
  userId: string
  title: string
  modality: string
  instructor: string
  dayOfWeek: string
  timeSlot: string
  room: string
  wodDescription: string
  enrolledCount: number
  maxCapacity: number
  reservedStudentNames: string[]
  waitlistStudentNames: string[]
  classStatus: string
}

export interface FinancialTransaction {
  id: string
  userId: string
  title: string
  category: string
  type: string
  amountCents: number
  status: string
  paymentMethod: string
  studentName: string
  dueDate?: string
  competenceMonth?: string
  notes?: string
}

export interface Comanda {
  id: string
  userId: string
  studentName: string
  itemsSummary: string
  itemsCount: number
  totalCents: number
  status: string
}

export interface WorkoutPlan {
  id: string
  userId: string
  title: string
  studentName: string
  modality: string
  level: string
  exercisesText: string
  durationMinutes: number
}

export interface PhysicalAssessment {
  id: string
  userId: string
  studentName: string
  weightKg: number
  heightCm: number
  bodyFatPercent: number
  waistCm: number
  notes: string
}

export interface StudioUser {
  id: string
  email: string
  displayName: string
  role: UserRole
  active: boolean
  studioOwnerUid: string
  linkedStudentName: string
  createdByEmail: string
}

export interface PartnerServiceAttendance {
  id: string
  userId: string
  providerName: string
  serviceType: string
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

// [código, rótulo, rótulo curto, espaço padrão, percentual padrão do espaço]
export const PARTNER_SERVICES = [
  ['MASSOTERAPIA', 'Massoterapia', 'Massoterapia', 'Sala Massoterapia', 30],
  ['TREINO_FUNCIONAL', 'Treino Funcional', 'Funcional', 'Arena Funcional', 30],
  ['MUSCULACAO', 'Musculação', 'Musculação', 'Salão Musculação', 25],
  ['OUTROS', 'Outros Serviços', 'Outros', 'Espaço Integrado', 30],
] as const

export type PartnerServiceCode = (typeof PARTNER_SERVICES)[number][0]

export const PARTNER_SETTLEMENT_STATUSES = [
  ['PENDENTE', 'Repasse Pendente'],
  ['ACERTADO', 'Repasse Acertado'],
] as const

export const PAYMENT_METHODS = [
  ['PIX', 'Pix'],
  ['CARTAO', 'Cartão'],
  ['DINHEIRO', 'Dinheiro'],
  ['BOLETO', 'Boleto'],
] as const

export function partnerServiceInfo(raw: string) {
  return PARTNER_SERVICES.find(([code]) => code === raw) ?? PARTNER_SERVICES[0]
}

export function partnerServiceLabel(raw: string): string {
  return partnerServiceInfo(raw)[1]
}

export const MODALITIES = [
  ['MUSCULACAO', 'Musculação'],
  ['FUNCIONAL', 'Funcional'],
  ['CROSS', 'Cross'],
  ['PILATES', 'Pilates'],
  ['PERSONAL', 'Personal'],
  ['LUTAS', 'Lutas'],
] as const

export const DAYS = [
  ['SEG', 'Segunda'],
  ['TER', 'Terça'],
  ['QUA', 'Quarta'],
  ['QUI', 'Quinta'],
  ['SEX', 'Sexta'],
  ['SAB', 'Sábado'],
  ['DOM', 'Domingo'],
] as const

export const ROLE_LABELS: Record<UserRole, string> = {
  ADMIN_TOTAL: 'Administrador total',
  ADMIN_SEM_FINANCEIRO: 'Administrativo',
  PROFESSOR: 'Professor',
  ALUNO: 'Aluno',
}

export function isAdmin(role: UserRole): boolean {
  return role === 'ADMIN_TOTAL'
}

export function canManageStudents(role: UserRole): boolean {
  return role === 'ADMIN_TOTAL' || role === 'ADMIN_SEM_FINANCEIRO'
}

export function canManageSchedule(role: UserRole): boolean {
  return role !== 'ALUNO'
}

export function canManageTraining(role: UserRole): boolean {
  return role !== 'ALUNO'
}

export function formatBRL(cents: number): string {
  return new Intl.NumberFormat('pt-BR', {
    style: 'currency',
    currency: 'BRL',
  }).format((Number.isFinite(cents) ? cents : 0) / 100)
}

export function parseBRL(value: string): number {
  const raw = value.trim().replace(/[R$\s]/g, '')
  const normalized = raw.includes(',')
    ? raw.replace(/\./g, '').replace(',', '.')
    : raw
  const amount = Number(normalized)
  return Number.isFinite(amount) && amount >= 0 ? Math.round(amount * 100) : 0
}

export function normalizeCompetenceMonth(value: string): string {
  const monthFirst = value.trim().match(/^(\d{1,2})[/-](\d{4})$/)
  if (monthFirst) {
    return `${monthFirst[2]}-${monthFirst[1].padStart(2, '0')}`
  }
  const yearFirst = value.trim().match(/^(\d{4})-(\d{1,2})$/)
  if (yearFirst) {
    return `${yearFirst[1]}-${yearFirst[2].padStart(2, '0')}`
  }
  return value.trim().toLowerCase()
}

export function labelFor(options: readonly (readonly [string, string])[], value: string): string {
  return options.find(([key]) => key === value)?.[1] ?? value
}
