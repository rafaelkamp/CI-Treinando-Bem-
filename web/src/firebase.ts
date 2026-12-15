import { getApp, getApps, initializeApp } from 'firebase/app'
import type { FirebaseApp } from 'firebase/app'
import { getAuth } from 'firebase/auth'
import type { Auth } from 'firebase/auth'
import { getFirestore } from 'firebase/firestore'
import type { Firestore } from 'firebase/firestore'

const env = import.meta.env
const projectId = env.VITE_FIREBASE_PROJECT_ID?.trim() ?? ''
const config = {
  apiKey: env.VITE_FIREBASE_API_KEY?.trim() ?? '',
  authDomain:
    env.VITE_FIREBASE_AUTH_DOMAIN?.trim() ||
    (projectId ? `${projectId}.firebaseapp.com` : ''),
  projectId,
  appId: env.VITE_FIREBASE_APP_ID?.trim() ?? '',
}

export const missingFirebaseConfig = [
  ['VITE_FIREBASE_API_KEY', config.apiKey],
  ['VITE_FIREBASE_PROJECT_ID', config.projectId],
  ['VITE_FIREBASE_APP_ID', config.appId],
]
  .filter(([, value]) => !value)
  .map(([name]) => name)

let firebaseApp: FirebaseApp | null = null
let firebaseAuth: Auth | null = null
let firestore: Firestore | null = null

if (missingFirebaseConfig.length === 0) {
  firebaseApp = getApps().length > 0 ? getApp() : initializeApp(config)
  firebaseAuth = getAuth(firebaseApp)
  firestore = getFirestore(
    firebaseApp,
    env.VITE_FIRESTORE_DATABASE_ID?.trim() ||
      '(default)',
  )
}

export function requireAuth(): Auth {
  if (!firebaseAuth) {
    throw new Error('Firebase Auth não foi configurado para este app web.')
  }
  return firebaseAuth
}

export function requireFirestore(): Firestore {
  if (!firestore) {
    throw new Error('Cloud Firestore não foi configurado para este app web.')
  }
  return firestore
}
