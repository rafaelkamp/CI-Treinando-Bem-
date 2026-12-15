import { getApp, getApps, initializeApp } from 'firebase/app'
import type { FirebaseApp } from 'firebase/app'
import { getAuth } from 'firebase/auth'
import type { Auth } from 'firebase/auth'
import { getFirestore } from 'firebase/firestore'
import type { Firestore } from 'firebase/firestore'

// Mantenha estes padrões em sincronia com app/google-services.json e com o app Android.
// Eles podem ser sobrescritos por variáveis de ambiente no build/deploy.
const DEFAULT_FIREBASE_API_KEY = 'AIzaSyBu7UtdqsIk1iFP0nY64jiCnkj66WtCgHU'
const DEFAULT_FIREBASE_PROJECT_ID = 'gen-lang-client-0263030068'
const DEFAULT_FIRESTORE_DATABASE_ID =
  'ai-studio-android-treinand-d8a5000c-9498-421d-9d64-77a593f70dd3'

const env = import.meta.env
const projectId = env.VITE_FIREBASE_PROJECT_ID?.trim() || DEFAULT_FIREBASE_PROJECT_ID
const appId = env.VITE_FIREBASE_APP_ID?.trim() ?? ''
const config = {
  apiKey: env.VITE_FIREBASE_API_KEY?.trim() || DEFAULT_FIREBASE_API_KEY,
  authDomain:
    env.VITE_FIREBASE_AUTH_DOMAIN?.trim() ||
    `${projectId}.firebaseapp.com`,
  projectId,
  ...(appId ? { appId } : {}),
}

export const missingFirebaseConfig = [
  ['VITE_FIREBASE_API_KEY', config.apiKey],
  ['VITE_FIREBASE_PROJECT_ID', config.projectId],
]
  .filter(([, value]) => !value)
  .map(([name]) => name)

const firestoreDatabaseId =
  env.VITE_FIRESTORE_DATABASE_ID?.trim() || DEFAULT_FIRESTORE_DATABASE_ID

let firebaseApp: FirebaseApp | null = null
let firebaseAuth: Auth | null = null
let firestore: Firestore | null = null

if (missingFirebaseConfig.length === 0) {
  firebaseApp = getApps().length > 0 ? getApp() : initializeApp(config)
  firebaseAuth = getAuth(firebaseApp)
  firestore = getFirestore(firebaseApp, firestoreDatabaseId)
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
