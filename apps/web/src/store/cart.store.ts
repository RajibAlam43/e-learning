import { create } from 'zustand'
import { createJSONStorage, persist } from 'zustand/middleware'

export interface CartItem {
  itemType: 'COURSE' | 'COLLECTION'
  id: string
  title: string
  slug: string
  priceBdt: number | null
  thumbnailUrl?: string | null
}

// Persistence is optional: a blocked store, corrupt JSON or quota error must
// never prevent the cart UI from rendering, only from surviving a reload.
const storage = createJSONStorage(() => ({
  getItem: (name: string) => {
    try {
      const value = localStorage.getItem(name)
      if (value) JSON.parse(value)
      return value
    } catch {
      try { localStorage.removeItem(name) } catch { /* Storage is unavailable. */ }
      return null
    }
  },
  setItem: (name: string, value: string) => {
    try { localStorage.setItem(name, value) } catch { /* Continue without persistence. */ }
  },
  removeItem: (name: string) => {
    try { localStorage.removeItem(name) } catch { /* Continue without persistence. */ }
  },
}))

interface CartState {
  items: CartItem[]
  hasHydrated: boolean
  addItem: (item: CartItem) => void
  removeItem: (itemType: CartItem['itemType'], id: string) => void
  clear: () => void
  has: (itemType: CartItem['itemType'], id: string) => boolean
  setHasHydrated: (value: boolean) => void
}

export const useCartStore = create<CartState>()(
  persist(
    (set, get) => ({
      items: [],
      hasHydrated: false,

      addItem: (item) => {
        if (get().has(item.itemType, item.id)) return
        set((state) => ({ items: [...state.items, item] }))
      },

      removeItem: (itemType, id) => {
        set((state) => ({
          items: state.items.filter((i) => !(i.itemType === itemType && i.id === id)),
        }))
      },

      clear: () => set({ items: [] }),

      has: (itemType, id) => get().items.some((i) => i.itemType === itemType && i.id === id),

      setHasHydrated: (hasHydrated) => set({ hasHydrated }),
    }),
    {
      name: 'lms-cart',
      storage,
      onRehydrateStorage: () => (state) => { state?.setHasHydrated(true) },
    },
  ),
)
