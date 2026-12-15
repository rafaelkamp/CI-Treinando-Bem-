import { useEffect, useMemo, useState } from 'react'
import type { FormEvent } from 'react'
import { onAuthStateChanged, signInWithPopup, signOut } from 'firebase/auth'
import type { User } from 'firebase/auth'
import { ErrorBanner, LoadingLine } from './components/ui'
import { missingFirebaseConfig, requireAuth } from './firebase'
import { closeComandaAndRecordPayment, generateMonthlyTuition, removeWorkspaceRecord, saveWorkspaceRecord, studioUsersCollectionPath, workspaceCollectionPath } from './lib/firestore'
import {
  savePartnerAttendance,
  settlePartnerMonthBatch,
  togglePartnerSettlement,
} from './lib/partners'
import {
  authErrorMessage,
  createGoogleProvider,
  loginWithEmail,
  refreshEmailVerification,
  registerWithEmail,
  requestPasswordReset,
  resendVerificationEmail,
  resolveSession,
} from './lib/session'
import { removeStudioUser, saveStudioUser } from './lib/studioUsers'
import { useDocuments } from './hooks/useDocuments'
import { DashboardPage } from './pages/DashboardPage'
import { FinancePage } from './pages/FinancePage'
import { PartnersPage } from './pages/PartnersPage'
import { SchedulePage } from './pages/SchedulePage'
import { StudentsPage } from './pages/StudentsPage'
import { TrainingPage } from './pages/TrainingPage'
import { UsersPage } from './pages/UsersPage'
import type {
  Comanda,
  FinancialTransaction,
  GymClass,
  PartnerServiceAttendance,
  PhysicalAssessment,
  Student,
  StudioSession,
  StudioUser,
  WorkoutPlan,
} from './types'
import { ROLE_LABELS, isAdmin } from './types'
import { APP_VERSION_CODE, APP_VERSION_NAME } from './version'
import brandLogo from './assets/logo-black-3.webp'
import './App.css'

type AppPage = 'overview' | 'students' | 'schedule' | 'training' | 'finance' | 'partners' | 'users'
type Toast = { message: string; type: 'success' | 'error' } | null

const navigation: { id: AppPage; label: string; icon: string }[] = [
  { id: 'overview', label: 'Visão geral', icon: '⌂' },
  { id: 'students', label: 'Alunos', icon: '♙' },
  { id: 'schedule', label: 'Agenda', icon: '▦' },
  { id: 'training', label: 'Treinos', icon: '✦' },
  { id: 'finance', label: 'Financeiro', icon: '◷' },
  { id: 'partners', label: 'Parceiros', icon: '⇄' },
  { id: 'users', label: 'Usuários', icon: '♧' },
]

function getErrorMessage(error: unknown): string {
  return error instanceof Error ? error.message : 'Ocorreu um erro inesperado.'
}

function BrandLogo({ className = '' }: { className?: string }) {
  return (
    <span className={`brand-logo ${className}`.trim()} role="img" aria-label="Treinando Bem">
      <img alt="" src={brandLogo} />
    </span>
  )
}

function SetupScreen() {
  return (
    <main className="setup-screen">
      <div className="setup-card">
        <BrandLogo className="card-logo" />
        <p className="eyebrow">TREINANDO BEM · CONFIGURAÇÃO</p>
        <h1>Conecte seu projeto Firebase</h1>
        <p>Cadastre o app Web no mesmo projeto Firebase do Android e configure estas variáveis no arquivo <code>web/.env</code> ou nas variáveis do deploy:</p>
        <ul>{missingFirebaseConfig.map((name) => <li key={name}><code>{name}</code></li>)}</ul>
        <p className="setup-muted">O banco Firestore nomeado já está definido no exemplo de ambiente. Não publique chaves de conta de serviço no frontend.</p>
      </div>
    </main>
  )
}

function LoginScreen({
  onGoogleLogin,
  onEmailLogin,
  onEmailSignUp,
  onPasswordReset,
  error,
  notice,
  busy,
}: {
  onGoogleLogin: () => void
  onEmailLogin: (email: string, password: string) => void
  onEmailSignUp: (name: string, email: string, password: string) => void
  onPasswordReset: (email: string) => void
  error: string | null
  notice: string | null
  busy: boolean
}) {
  const [mode, setMode] = useState<'login' | 'signup'>('login')
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [localError, setLocalError] = useState<string | null>(null)

  function changeMode(nextMode: 'login' | 'signup') {
    setMode(nextMode)
    setLocalError(null)
    setConfirmPassword('')
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const cleanEmail = email.trim().toLowerCase()
    if (!cleanEmail || !cleanEmail.includes('@')) {
      setLocalError('Informe um endereço de e-mail válido.')
      return
    }
    if (!password) {
      setLocalError('Informe a senha.')
      return
    }
    if (mode === 'signup') {
      if (password.length < 6) {
        setLocalError('A senha deve ter pelo menos 6 caracteres.')
        return
      }
      if (password !== confirmPassword) {
        setLocalError('As senhas não coincidem.')
        return
      }
    }
    setLocalError(null)
    if (mode === 'login') {
      onEmailLogin(cleanEmail, password)
    } else {
      onEmailSignUp(name.trim(), cleanEmail, password)
    }
  }

  function handlePasswordReset() {
    const cleanEmail = email.trim().toLowerCase()
    if (!cleanEmail || !cleanEmail.includes('@')) {
      setLocalError('Informe seu e-mail acima para recuperar a senha.')
      return
    }
    setLocalError(null)
    onPasswordReset(cleanEmail)
  }

  const displayedError = localError ?? error

  return (
    <main className="login-screen">
      <div className="login-decoration decoration-one" />
      <div className="login-decoration decoration-two" />
      <section className="login-card">
        <BrandLogo className="card-logo" />
        <p className="eyebrow">TREINANDO BEM · GESTÃO INTEGRADA</p>
        <h1>Seu espaço,<br /><span>em movimento.</span></h1>
        <p className="login-description">Acompanhe alunos, aulas e evolução em uma experiência simples e conectada.</p>
        {displayedError ? <ErrorBanner message={displayedError} /> : null}
        {notice ? <div className="login-notice" role="status">{notice}</div> : null}

        <div className="login-tabs" role="tablist" aria-label="Formas de acesso">
          <button
            aria-selected={mode === 'login'}
            className={mode === 'login' ? 'login-tab is-active' : 'login-tab'}
            disabled={busy}
            onClick={() => changeMode('login')}
            role="tab"
            type="button"
          >
            Entrar
          </button>
          <button
            aria-selected={mode === 'signup'}
            className={mode === 'signup' ? 'login-tab is-active' : 'login-tab'}
            disabled={busy}
            onClick={() => changeMode('signup')}
            role="tab"
            type="button"
          >
            Criar conta
          </button>
        </div>

        <form className="login-form" onSubmit={handleSubmit}>
          {mode === 'signup' ? (
            <label className="login-field">
              <span>Nome (opcional)</span>
              <input
                autoComplete="name"
                disabled={busy}
                maxLength={80}
                onChange={(event) => {
                  setLocalError(null)
                  setName(event.target.value)
                }}
                placeholder="Seu nome"
                value={name}
              />
            </label>
          ) : null}
          <label className="login-field">
            <span>E-mail</span>
            <input
              autoComplete="email"
              disabled={busy}
              inputMode="email"
              onChange={(event) => {
                setLocalError(null)
                setEmail(event.target.value)
              }}
              placeholder="voce@exemplo.com"
              type="email"
              value={email}
            />
          </label>
          <label className="login-field">
            <span>Senha</span>
            <input
              autoComplete={mode === 'login' ? 'current-password' : 'new-password'}
              disabled={busy}
              minLength={6}
              onChange={(event) => {
                setLocalError(null)
                setPassword(event.target.value)
              }}
              placeholder="Mínimo de 6 caracteres"
              type="password"
              value={password}
            />
          </label>
          {mode === 'signup' ? (
            <label className="login-field">
              <span>Confirmar senha</span>
              <input
                autoComplete="new-password"
                disabled={busy}
                onChange={(event) => {
                  setLocalError(null)
                  setConfirmPassword(event.target.value)
                }}
                placeholder="Repita a senha"
                type="password"
                value={confirmPassword}
              />
            </label>
          ) : null}
          <button className="button button-primary login-submit" disabled={busy} type="submit">
            {busy ? 'Aguarde…' : mode === 'login' ? 'Entrar com e-mail' : 'Criar conta'}
          </button>
          {mode === 'login' ? (
            <div className="login-links">
              <button className="text-button" disabled={busy} onClick={handlePasswordReset} type="button">
                Esqueci minha senha
              </button>
            </div>
          ) : (
            <p className="login-form-hint">Ao criar a conta, enviaremos um link para confirmar seu e-mail.</p>
          )}
        </form>

        <div className="login-divider"><span>ou continuar com</span></div>

        <button className="google-login" disabled={busy} onClick={onGoogleLogin} type="button">
          <svg aria-hidden="true" height="19" viewBox="0 0 48 48" width="19">
            <path fill="#EA4335" d="M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5z" />
            <path fill="#4285F4" d="M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.26 5.48-4.73 7.18l7.64 5.92c4.46-4.12 7.13-10.2 7.13-17.57z" />
            <path fill="#FBBC05" d="M10.53 28.59A14.4 14.4 0 0 1 9.75 24c0-1.59.27-3.13.76-4.59l-7.98-6.19A23.9 23.9 0 0 0 0 24c0 3.88.93 7.55 2.56 10.78l7.97-6.19z" />
            <path fill="#34A853" d="M24 48c6.48 0 11.93-2.13 15.9-5.8l-7.64-5.92c-2.12 1.42-4.84 2.27-8.26 2.27-6.26 0-11.57-4.22-13.47-9.91l-7.98 6.19C6.51 42.62 14.62 48 24 48z" />
          </svg>
          {busy ? 'Conectando…' : 'Continuar com Google'}
        </button>
        <p className="login-footnote">Use Google ou e-mail e senha. Contas da equipe precisam estar autorizadas pelo administrador.</p>
      </section>
      <div className="login-footer"><span>Treinando Bem</span><span>Movimento que transforma.</span></div>
    </main>
  )
}

function VerifyEmailScreen({
  email,
  error,
  notice,
  busy,
  onCheck,
  onResend,
  onLogout,
}: {
  email: string
  error: string | null
  notice: string | null
  busy: boolean
  onCheck: () => void
  onResend: () => void
  onLogout: () => void
}) {
  return (
    <main className="login-screen">
      <div className="login-decoration decoration-one" />
      <div className="login-decoration decoration-two" />
      <section className="login-card verify-card">
        <BrandLogo className="card-logo" />
        <p className="eyebrow">CONFIRMAÇÃO DE E-MAIL</p>
        <h1>Confirme seu e-mail.</h1>
        <p className="login-description">
          Enviamos um link de confirmação para <strong>{email}</strong>. Abra a caixa de entrada
          (verifique também o spam), clique no link e depois confirme abaixo.
        </p>
        {error ? <ErrorBanner message={error} /> : null}
        {notice ? <div className="login-notice" role="status">{notice}</div> : null}
        <button className="button button-primary login-submit" disabled={busy} onClick={onCheck} type="button">
          {busy ? 'Verificando…' : 'Já confirmei'}
        </button>
        <button className="button button-quiet login-submit" disabled={busy} onClick={onResend} type="button">
          Reenviar e-mail de confirmação
        </button>
        <button className="text-button login-switch" disabled={busy} onClick={onLogout} type="button">
          Sair / usar outra conta
        </button>
      </section>
      <div className="login-footer"><span>Treinando Bem</span><span>Movimento que transforma.</span></div>
    </main>
  )
}

function ConfiguredApp() {
  const [user, setUser] = useState<User | null>(null)
  const [session, setSession] = useState<StudioSession | null>(null)
  const [authLoading, setAuthLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  const [authError, setAuthError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  const [page, setPage] = useState<AppPage>('overview')
  const [toast, setToast] = useState<Toast>(null)
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false)
  const [partnerQuickAdd, setPartnerQuickAdd] = useState(false)
  const auth = useMemo(() => requireAuth(), [])

  useEffect(() => {
    let active = true
    const unsubscribe = onAuthStateChanged(auth, (nextUser) => {
      if (!active) return
      setAuthError(null)
      setUser(nextUser)
      setSession(null)
      if (!nextUser) {
        setAuthLoading(false)
        return
      }
      if (!nextUser.emailVerified) {
        setAuthLoading(false)
        return
      }

      setAuthLoading(true)
      void resolveSession(nextUser)
        .then((resolved) => {
          if (active) setSession(resolved)
        })
        .catch((error: unknown) => {
          if (active) setAuthError(getErrorMessage(error))
        })
        .finally(() => {
          if (active) setAuthLoading(false)
        })
    }, (error) => {
      if (active) {
        setAuthError(getErrorMessage(error))
        setAuthLoading(false)
      }
    })
    return () => {
      active = false
      unsubscribe()
    }
  }, [auth])

  useEffect(() => {
    if (!toast) return
    const timeout = window.setTimeout(() => setToast(null), 4200)
    return () => window.clearTimeout(timeout)
  }, [toast])

  const ownerUid = session?.workspaceOwnerUid ?? ''
  const isReady = Boolean(session?.active)
  const studentsState = useDocuments<Student>(
    isReady ? workspaceCollectionPath(ownerUid, 'students') : [],
    isReady && session?.role !== 'ALUNO',
  )
  const classesState = useDocuments<GymClass>(
    isReady ? workspaceCollectionPath(ownerUid, 'classes') : [],
    isReady,
  )
  const transactionsState = useDocuments<FinancialTransaction>(
    isReady ? workspaceCollectionPath(ownerUid, 'transactions') : [],
    isReady && isAdmin(session!.role),
  )
  const comandasState = useDocuments<Comanda>(
    isReady ? workspaceCollectionPath(ownerUid, 'comandas') : [],
    isReady && isAdmin(session!.role),
  )
  const workoutsState = useDocuments<WorkoutPlan>(
    isReady ? workspaceCollectionPath(ownerUid, 'workouts') : [],
    isReady,
  )
  const assessmentsState = useDocuments<PhysicalAssessment>(
    isReady ? workspaceCollectionPath(ownerUid, 'assessments') : [],
    isReady,
  )
  const partnerAttendancesState = useDocuments<PartnerServiceAttendance>(
    isReady ? workspaceCollectionPath(ownerUid, 'partner_attendances') : [],
    isReady && session?.role !== 'ALUNO',
  )
  const usersState = useDocuments<StudioUser>(
    studioUsersCollectionPath(),
    isReady && isAdmin(session!.role),
  )

  const notify = (message: string, type: 'success' | 'error' = 'success') => {
    setToast({ message, type })
  }
  const errors = [
    studentsState.error,
    classesState.error,
    transactionsState.error,
    comandasState.error,
    workoutsState.error,
    assessmentsState.error,
    partnerAttendancesState.error,
    usersState.error,
  ].filter(Boolean)
  const dataLoading = [
    studentsState.loading,
    classesState.loading,
    transactionsState.loading,
    comandasState.loading,
    workoutsState.loading,
    assessmentsState.loading,
    partnerAttendancesState.loading,
    usersState.loading,
  ].some(Boolean)

  async function loginWithGoogle() {
    setBusy(true)
    setAuthError(null)
    setNotice(null)
    try {
      await signInWithPopup(auth, createGoogleProvider())
    } catch (error) {
      setAuthError(authErrorMessage(error))
    } finally {
      setBusy(false)
    }
  }

  async function loginWithEmailPassword(email: string, password: string) {
    setBusy(true)
    setAuthError(null)
    setNotice(null)
    try {
      await loginWithEmail(auth, email, password)
    } catch (error) {
      setAuthError(authErrorMessage(error))
    } finally {
      setBusy(false)
    }
  }

  async function signUpWithEmail(name: string, email: string, password: string) {
    setBusy(true)
    setAuthError(null)
    setNotice(null)
    try {
      await registerWithEmail(auth, name, email, password)
      setNotice('Conta criada! Enviamos um link de confirmação para o seu e-mail.')
    } catch (error) {
      setAuthError(authErrorMessage(error))
    } finally {
      setBusy(false)
    }
  }

  async function sendPasswordReset(email: string) {
    setBusy(true)
    setAuthError(null)
    setNotice(null)
    try {
      await requestPasswordReset(auth, email)
      setNotice('Enviamos um e-mail com o link para redefinir sua senha.')
    } catch (error) {
      const code =
        typeof error === 'object' && error !== null && 'code' in error
          ? (error as { code?: unknown }).code
          : ''
      if (code === 'auth/user-not-found') {
        setNotice('Se este e-mail estiver cadastrado, enviaremos o link para redefinir sua senha.')
      } else {
        setAuthError(authErrorMessage(error))
      }
    } finally {
      setBusy(false)
    }
  }

  async function resendVerification() {
    if (!user) return
    setBusy(true)
    setAuthError(null)
    setNotice(null)
    try {
      await resendVerificationEmail(user)
      setNotice('Enviamos um novo link de confirmação para o seu e-mail.')
    } catch (error) {
      setAuthError(authErrorMessage(error))
    } finally {
      setBusy(false)
    }
  }

  async function checkVerification() {
    if (!user) return
    setBusy(true)
    setAuthError(null)
    setNotice(null)
    try {
      const verified = await refreshEmailVerification(user)
      if (!verified) {
        setNotice('Ainda não identificamos a confirmação. Abra o link do e-mail e tente novamente.')
        return
      }
      setAuthLoading(true)
      const resolved = await resolveSession(user)
      setSession(resolved)
    } catch (error) {
      setAuthError(authErrorMessage(error))
    } finally {
      setBusy(false)
      setAuthLoading(false)
      setUser(auth.currentUser)
    }
  }

  async function logout() {
    try {
      await signOut(auth)
      setPage('overview')
      setPartnerQuickAdd(false)
      setMobileMenuOpen(false)
      setNotice(null)
      setAuthError(null)
    } catch (error) {
      notify(getErrorMessage(error), 'error')
    }
  }

  async function saveRecord(
    collectionName: string,
    id: string | undefined,
    fields: Record<string, unknown>,
  ) {
    if (!session) throw new Error('Sua sessão expirou. Entre novamente.')
    await saveWorkspaceRecord(session.workspaceOwnerUid, collectionName, id, fields)
  }

  async function deleteRecord(collectionName: string, id: string) {
    if (!session) throw new Error('Sua sessão expirou. Entre novamente.')
    await removeWorkspaceRecord(session.workspaceOwnerUid, collectionName, id)
  }

  function navigate(nextPage: AppPage) {
    if (nextPage !== 'partners') setPartnerQuickAdd(false)
    setPage(nextPage)
    setMobileMenuOpen(false)
  }

  if (authLoading) {
    return <main className="auth-loading"><LoadingLine label={user ? 'Validando seu acesso…' : 'Carregando…'} /></main>
  }

  if (!user) {
    return (
      <LoginScreen
        busy={busy}
        error={authError}
        notice={notice}
        onEmailLogin={(email, password) => void loginWithEmailPassword(email, password)}
        onEmailSignUp={(name, email, password) => void signUpWithEmail(name, email, password)}
        onGoogleLogin={() => void loginWithGoogle()}
        onPasswordReset={(email) => void sendPasswordReset(email)}
      />
    )
  }

  if (!session && !user.emailVerified) {
    return (
      <VerifyEmailScreen
        busy={busy}
        email={user.email ?? ''}
        error={authError}
        notice={notice}
        onCheck={() => void checkVerification()}
        onLogout={() => void logout()}
        onResend={() => void resendVerification()}
      />
    )
  }

  if (!session) {
    return (
      <main className="login-screen">
        <section className="login-card access-denied">
          <BrandLogo className="card-logo" />
          <p className="eyebrow">ACESSO RESTRITO</p>
          <h1>Não foi possível validar seu perfil.</h1>
          <ErrorBanner message={authError ?? 'Verifique sua conexão e tente novamente.'} />
          <button className="button button-primary" onClick={() => void logout()} type="button">Sair da conta</button>
        </section>
      </main>
    )
  }

  if (!session.active) {
    return (
      <main className="login-screen">
        <section className="login-card access-denied">
          <BrandLogo className="card-logo" />
          <p className="eyebrow">ACESSO DESATIVADO</p>
          <h1>Fale com o administrador do espaço.</h1>
          <p className="login-description">Este perfil está desativado. Entre em contato com a equipe para recuperar o acesso.</p>
          <button className="button button-primary" onClick={() => void logout()} type="button">Sair da conta</button>
        </section>
      </main>
    )
  }

  const visibleNavigation = navigation.filter(({ id }) => {
    if (id === 'students' || id === 'partners') return session.role !== 'ALUNO'
    if (id === 'finance' || id === 'users') return isAdmin(session.role)
    return true
  })

  return (
    <div className="app-shell">
      {mobileMenuOpen ? <button aria-label="Fechar menu" className="mobile-backdrop" onClick={() => setMobileMenuOpen(false)} type="button" /> : null}
      <aside className={`sidebar ${mobileMenuOpen ? 'sidebar-open' : ''}`}>
        <div className="sidebar-brand">
          <div className="sidebar-logo-badge">
            <BrandLogo />
          </div>
          <small>GESTÃO INTEGRADA</small>
        </div>
        <div className="workspace-label">ESPAÇO DE TRABALHO</div>
        <nav className="main-nav" aria-label="Navegação principal">
          {visibleNavigation.map((item) => (
            <button
              aria-current={page === item.id ? 'page' : undefined}
              className={page === item.id ? 'nav-item nav-active' : 'nav-item'}
              key={item.id}
              onClick={() => navigate(item.id)}
              type="button"
            >
              <span className="nav-icon" aria-hidden="true">{item.icon}</span>
              {item.label}
              {item.id === 'finance' && transactionsState.items.some((tx) => tx.status === 'PENDENTE') ? <span className="nav-dot" /> : null}
            </button>
          ))}
        </nav>
        <div className="sidebar-bottom">
          <div className="sidebar-help"><span>✦</span><p><strong>Treino com propósito.</strong><small>Seu espaço, seu ritmo.</small></p></div>
          <div className="sidebar-version">Versão {APP_VERSION_NAME} · build {APP_VERSION_CODE}</div>
          <button className="user-menu" onClick={() => void logout()} title="Sair da conta" type="button">
            <span className="avatar avatar-lilac">{session.displayName.slice(0, 1).toUpperCase()}</span>
            <span className="user-menu-text"><strong>{session.displayName}</strong><small>{ROLE_LABELS[session.role]}</small></span>
            <span className="logout-icon" aria-hidden="true">↗</span>
          </button>
        </div>
      </aside>

      <main className="main-panel">
        <header className="topbar">
          <button aria-label="Abrir menu" className="mobile-menu-button" onClick={() => setMobileMenuOpen(true)} type="button">☰</button>
          <div className="breadcrumb"><span>Treinando Bem</span><span aria-hidden="true">/</span><strong>{visibleNavigation.find((item) => item.id === page)?.label ?? 'Visão geral'}</strong></div>
          <div className="topbar-right">
            <span className="sync-status"><span /> {errors.length ? 'Atenção aos dados' : dataLoading ? 'Sincronizando dados' : 'Dados sincronizados'}</span>
            <span className="topbar-avatar">{session.displayName.slice(0, 1).toUpperCase()}</span>
          </div>
        </header>
        <div className="content-area">
          {errors.length ? <ErrorBanner message={errors[0] ?? 'Falha ao carregar dados.'} /> : null}
          {dataLoading ? <LoadingLine label="Sincronizando dados em tempo real…" /> : null}
          {page === 'overview' ? (
            <DashboardPage
              assessments={assessmentsState.items}
              classes={classesState.items}
              comandas={comandasState.items}
              onNavigate={(target) => navigate(target as AppPage)}
              onOpenPartners={() => navigate('partners')}
              onQuickAddPartner={() => {
                setPartnerQuickAdd(true)
                navigate('partners')
              }}
              partnerAttendances={partnerAttendancesState.items}
              session={session}
              students={studentsState.items}
              transactions={transactionsState.items}
              workouts={workoutsState.items}
            />
          ) : null}
          {page === 'students' && session.role !== 'ALUNO' ? (
            <StudentsPage
              onDelete={(id) => deleteRecord('students', id)}
              onNotify={notify}
              onSave={(id, fields) => saveRecord('students', id, fields)}
              session={session}
              students={studentsState.items}
            />
          ) : null}
          {page === 'schedule' ? (
            <SchedulePage
              classes={classesState.items}
              onDelete={(id) => deleteRecord('classes', id)}
              onNotify={notify}
              onSave={(id, fields) => saveRecord('classes', id, fields)}
              session={session}
            />
          ) : null}
          {page === 'training' ? (
            <TrainingPage
              assessments={assessmentsState.items}
              onDeleteAssessment={(id) => deleteRecord('assessments', id)}
              onDeleteWorkout={(id) => deleteRecord('workouts', id)}
              onNotify={notify}
              onSaveAssessment={(id, fields) => saveRecord('assessments', id, fields)}
              onSaveWorkout={(id, fields) => saveRecord('workouts', id, fields)}
              session={session}
              workouts={workoutsState.items}
            />
          ) : null}
          {page === 'finance' && isAdmin(session.role) ? (
            <FinancePage
              comandas={comandasState.items}
              onCloseComanda={(comanda, method) => closeComandaAndRecordPayment(session.workspaceOwnerUid, comanda, method)}
              onDeleteComanda={(id) => deleteRecord('comandas', id)}
              onDeleteTransaction={(id) => deleteRecord('transactions', id)}
              onNotify={notify}
              onGenerateTuition={(month) => generateMonthlyTuition(session.workspaceOwnerUid, studentsState.items, transactionsState.items, month)}
              onOpenPartners={() => navigate('partners')}
              onSaveComanda={(id, fields) => saveRecord('comandas', id, fields)}
              onSaveTransaction={(id, fields) => saveRecord('transactions', id, fields)}
              partnerAttendances={partnerAttendancesState.items}
              students={studentsState.items}
              tuitionDataReady={!studentsState.loading && !transactionsState.loading}
              transactions={transactionsState.items}
            />
          ) : null}
          {page === 'partners' && session.role !== 'ALUNO' ? (
            <PartnersPage
              attendances={partnerAttendancesState.items}
              loading={partnerAttendancesState.loading}
              onDeleteAttendance={(id) => deleteRecord('partner_attendances', id)}
              onNotify={notify}
              onSaveAttendance={(id, input) =>
                savePartnerAttendance(session.workspaceOwnerUid, id, input, isAdmin(session.role))
              }
              onSettleBatch={(month, provider, recordInCashFlow, method) =>
                settlePartnerMonthBatch(
                  session.workspaceOwnerUid,
                  partnerAttendancesState.items,
                  month,
                  provider,
                  recordInCashFlow,
                  method,
                )
              }
              onStartWithNewFormHandled={() => setPartnerQuickAdd(false)}
              onToggleSettlement={(attendance) => togglePartnerSettlement(session.workspaceOwnerUid, attendance)}
              startWithNewForm={partnerQuickAdd}
              students={studentsState.items}
              session={session}
            />
          ) : null}
          {page === 'users' && isAdmin(session.role) ? (
            <UsersPage
              onDelete={removeStudioUser}
              onNotify={notify}
              onSave={(email, profile, isNew) => saveStudioUser(session, email, profile, isNew)}
              session={session}
              users={usersState.items}
            />
          ) : null}
        </div>
      </main>
      {toast ? <div className={`toast toast-${toast.type}`} role="status"><span>{toast.type === 'success' ? '✓' : '!'}</span>{toast.message}</div> : null}
    </div>
  )
}

export default function App() {
  return missingFirebaseConfig.length ? <SetupScreen /> : <ConfiguredApp />
}
