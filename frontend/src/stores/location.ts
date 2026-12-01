import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import {
  DEFAULT_LOCATION,
  normalizeLocation,
  type LocationSelection,
} from '../lib/regions'

const STORAGE_KEY = 'curtain_location'

function initialLocation(): LocationSelection {
  try {
    const stored = localStorage.getItem(STORAGE_KEY)
    return stored
      ? normalizeLocation(JSON.parse(stored) as Partial<LocationSelection>)
      : { ...DEFAULT_LOCATION }
  } catch {
    return { ...DEFAULT_LOCATION }
  }
}

export const useLocationStore = defineStore('location', () => {
  const selection = ref<LocationSelection>(initialLocation())
  const districtLabel = computed(() => selection.value.districtName || '全城')

  function setLocation(next: Partial<LocationSelection>) {
    selection.value = normalizeLocation(next)
    localStorage.setItem(STORAGE_KEY, JSON.stringify(selection.value))
  }

  return { selection, districtLabel, setLocation }
})
