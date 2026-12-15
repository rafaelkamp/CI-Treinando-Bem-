import { useEffect, useState } from 'react'
import { collection, onSnapshot } from 'firebase/firestore'
import { requireFirestore } from '../firebase'

export interface DocumentsState<T> {
  items: T[]
  loading: boolean
  error: string | null
}

interface InternalDocumentsState<T> extends DocumentsState<T> {
  pathKey: string
}

export function useDocuments<T extends { id: string }>(
  path: string[],
  enabled = true,
): DocumentsState<T> {
  const pathKey = path.join('/')
  const [state, setState] = useState<InternalDocumentsState<T>>({
    items: [],
    loading: enabled,
    error: null,
    pathKey,
  })
  useEffect(() => {
    if (!enabled) return
    let active = true
    const unsubscribe = onSnapshot(
      collection(requireFirestore(), pathKey),
      (snapshot) => {
        if (active) {
          setState({
            items: snapshot.docs.map(
              (item) => ({ ...item.data(), id: item.id }) as T,
            ),
            loading: false,
            error: null,
            pathKey,
          })
        }
      },
      (error) => {
        if (active) {
          setState((current) => ({
            ...current,
            loading: false,
            error: error.message || 'Não foi possível carregar os dados.',
            pathKey,
          }))
        }
      },
    )

    return () => {
      active = false
      unsubscribe()
    }
  }, [enabled, pathKey])

  const samePath = state.pathKey === pathKey
  return {
    items: enabled && samePath ? state.items : [],
    loading: enabled && (!samePath || state.loading),
    error: enabled && samePath ? state.error : null,
  }
}
