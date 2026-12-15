import {
  GoogleAuthProvider,
  createUserWithEmailAndPassword,
  reload,
  sendEmailVerification,
  sendPasswordResetEmail,
  signInWithEmailAndPassword,
  updateProfile,
} from 'firebase/auth'
import type { Auth, User } from 'firebase/auth'
import {
  doc,
  getDoc,
  serverTimestamp,
  setDoc,
  updateDoc,
} from 'firebase/firestore'
import { requireFirestore } from '../firebase'
import type { StudioSession, UserRole } from '../types'

export const MASTER_ADMIN_EMAIL = 'rafaelkamp@gmail.com'

const roleValues: UserRole[] = [
  'ADMIN_TOTAL',
  'ADMIN_SEM_FINANCEIRO',
  'PROFESSOR',
  'ALUNO',
]

function parseRole(value: unknown): UserRole {
  return typeof value === 'string' && roleValues.includes(value as UserRole)
    ? (value as UserRole)
    : 'ALUNO'
}

export function createGoogleProvider(): GoogleAuthProvider {
  const provider = new GoogleAuthProvider()
  provider.setCustomParameters({ prompt: 'select_account' })
  return provider
}

export async function loginWithEmail(
  auth: Auth,
  email: string,
  password: string,
): Promise<User> {
  const credential = await signInWithEmailAndPassword(
    auth,
    email.trim().toLowerCase(),
    password,
  )
  return credential.user
}

export async function registerWithEmail(
  auth: Auth,
  displayName: string,
  email: string,
  password: string,
): Promise<User> {
  const normalizedEmail = email.trim().toLowerCase()
  const credential = await createUserWithEmailAndPassword(
    auth,
    normalizedEmail,
    password,
  )
  const cleanName =
    displayName.trim().slice(0, 80) ||
    normalizedEmail.split('@')[0] ||
    'Usuário'
  try {
    await updateProfile(credential.user, { displayName: cleanName })
  } catch {
    // O nome é opcional; a conta já foi criada e pode seguir para a verificação.
  }
  try {
    await sendEmailVerification(credential.user)
  } catch {
    // O usuário poderá reenviar o e-mail na tela de confirmação.
  }
  return credential.user
}

export async function resendVerificationEmail(user: User): Promise<void> {
  await sendEmailVerification(user)
}

export async function refreshEmailVerification(user: User): Promise<boolean> {
  await reload(user)
  if (user.emailVerified) {
    await user.getIdToken(true)
  }
  return user.emailVerified
}

export async function requestPasswordReset(
  auth: Auth,
  email: string,
): Promise<void> {
  await sendPasswordResetEmail(auth, email.trim().toLowerCase())
}

function firebaseErrorCode(error: unknown): string {
  if (typeof error === 'object' && error !== null && 'code' in error) {
    const code = (error as { code?: unknown }).code
    return typeof code === 'string' ? code : ''
  }
  return ''
}

export function authErrorMessage(error: unknown): string {
  const code = firebaseErrorCode(error)
  switch (code) {
    case 'auth/unauthorized-domain':
      return 'Este domínio ainda não está autorizado no Firebase Authentication. Adicione rafaelkamp.github.io em Authentication → Settings → Authorized domains no Firebase Console ou entre com e-mail e senha.'
    case 'auth/operation-not-allowed':
      return 'Este método de login não está ativado no Firebase Console. Ative Google e/ou Email/Password em Authentication → Sign-in method.'
    case 'auth/invalid-credential':
    case 'auth/wrong-password':
    case 'auth/user-not-found':
      return 'E-mail ou senha inválidos.'
    case 'auth/invalid-email':
      return 'Informe um endereço de e-mail válido.'
    case 'auth/missing-password':
      return 'Informe a senha.'
    case 'auth/email-already-in-use':
      return 'Este e-mail já está cadastrado. Tente entrar ou usar "Esqueci minha senha".'
    case 'auth/weak-password':
      return 'A senha deve ter pelo menos 6 caracteres.'
    case 'auth/too-many-requests':
      return 'Muitas tentativas. Aguarde alguns minutos e tente novamente.'
    case 'auth/user-disabled':
      return 'Esta conta está desativada no Firebase Authentication.'
    case 'auth/network-request-failed':
      return 'Sem conexão com a internet. Verifique sua rede e tente novamente.'
    case 'auth/popup-blocked':
      return 'O navegador bloqueou a janela do Google. Permita pop-ups ou entre com e-mail e senha.'
    case 'auth/popup-closed-by-user':
    case 'auth/cancelled-popup-request':
      return 'Login com Google cancelado.'
    case 'auth/account-exists-with-different-credential':
      return 'Este e-mail já usa outro método de login. Use o método original ou redefina a senha.'
    default:
      return error instanceof Error
        ? error.message
        : 'Ocorreu um erro inesperado. Tente novamente.'
  }
}

export async function resolveSession(user: User): Promise<StudioSession> {
  const email = user.email?.trim().toLowerCase()
  if (!email || !user.emailVerified) {
    throw new Error(
      'Confirme seu e-mail pelo link enviado antes de entrar no aplicativo.',
    )
  }

  const db = requireFirestore()
  const profileRef = doc(db, 'studio_users', email)
  const profileSnapshot = await getDoc(profileRef)
  const displayName =
    user.displayName?.trim().slice(0, 80) || email.split('@')[0] || 'Usuário'

  if (email === MASTER_ADMIN_EMAIL) {
    if (!profileSnapshot.exists()) {
      await setDoc(profileRef, {
        email,
        displayName,
        role: 'ADMIN_TOTAL',
        active: true,
        studioOwnerUid: user.uid,
        linkedStudentName: '',
        createdByEmail: email,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      })
    } else {
      const profile = profileSnapshot.data()
      if (
        profile.role !== 'ADMIN_TOTAL' ||
        profile.active !== true ||
        profile.studioOwnerUid !== user.uid
      ) {
        await updateDoc(profileRef, {
          displayName: profile.displayName || displayName,
          role: 'ADMIN_TOTAL',
          active: true,
          studioOwnerUid: user.uid,
          linkedStudentName: '',
          updatedAt: serverTimestamp(),
        })
      }
    }

    return {
      uid: user.uid,
      email,
      displayName,
      workspaceOwnerUid: user.uid,
      role: 'ADMIN_TOTAL',
      linkedStudentName: '',
      active: true,
    }
  }

  if (!profileSnapshot.exists()) {
    await setDoc(profileRef, {
      email,
      displayName,
      role: 'ALUNO',
      active: true,
      studioOwnerUid: user.uid,
      linkedStudentName: displayName,
      createdByEmail: email,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })

    return {
      uid: user.uid,
      email,
      displayName,
      workspaceOwnerUid: user.uid,
      role: 'ALUNO',
      linkedStudentName: displayName,
      active: true,
    }
  }

  const profile = profileSnapshot.data()
  return {
    uid: user.uid,
    email,
    displayName: profile.displayName || displayName,
    workspaceOwnerUid: profile.studioOwnerUid || user.uid,
    role: parseRole(profile.role),
    linkedStudentName: profile.linkedStudentName || displayName,
    active: profile.active !== false,
  }
}
