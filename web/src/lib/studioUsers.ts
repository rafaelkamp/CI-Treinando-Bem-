import {
  deleteDoc,
  doc,
  getDoc,
  serverTimestamp,
  setDoc,
  updateDoc,
} from 'firebase/firestore'
import { requireFirestore } from '../firebase'
import type { StudioSession, UserRole } from '../types'

export async function saveStudioUser(
  session: StudioSession,
  email: string,
  profile: {
    displayName: string
    role: UserRole
    active: boolean
    linkedStudentName: string
  },
  isNew: boolean,
): Promise<void> {
  const normalizedEmail = email.trim().toLowerCase()
  const profileRef = doc(requireFirestore(), 'studio_users', normalizedEmail)
  const fields = {
    displayName: profile.displayName.trim().slice(0, 80),
    role: profile.role,
    active: profile.active,
    studioOwnerUid: session.workspaceOwnerUid,
    linkedStudentName: profile.linkedStudentName.trim().slice(0, 80),
  }

  const existing = await getDoc(profileRef)
  if (isNew && !existing.exists()) {
    await setDoc(profileRef, {
      email: normalizedEmail,
      ...fields,
      createdByEmail: session.email,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
    return
  }

  await updateDoc(profileRef, {
    ...fields,
    updatedAt: serverTimestamp(),
  })
}

export async function removeStudioUser(email: string): Promise<void> {
  await deleteDoc(doc(requireFirestore(), 'studio_users', email.trim().toLowerCase()))
}
