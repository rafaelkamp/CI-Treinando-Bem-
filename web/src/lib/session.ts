import { GoogleAuthProvider } from 'firebase/auth'
import type { User } from 'firebase/auth'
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

export async function resolveSession(user: User): Promise<StudioSession> {
  const email = user.email?.trim().toLowerCase()
  if (!email || !user.emailVerified) {
    throw new Error('Entre com uma conta Google verificada para continuar.')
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

export function createGoogleProvider(): GoogleAuthProvider {
  const provider = new GoogleAuthProvider()
  provider.setCustomParameters({ prompt: 'select_account' })
  return provider
}
