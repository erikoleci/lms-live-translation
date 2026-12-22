import { defineStore } from 'pinia'
import { ref } from 'vue'

export const useUiStore = defineStore('ui', () => {
  const darkMode = ref(false)
  const highContrastMode = ref(false)
  const captionFontSize = ref(18)

  function toggleDarkMode() {
    darkMode.value = !darkMode.value
  }

  function setCaptionFontSize(size) {
    captionFontSize.value = Math.min(36, Math.max(12, size))
  }

  function toggleHighContrast() {
    highContrastMode.value = !highContrastMode.value
  }

  return { darkMode, highContrastMode, captionFontSize, toggleDarkMode, toggleHighContrast, setCaptionFontSize }
}, { persist: { pick: ['darkMode', 'highContrastMode', 'captionFontSize'] } })
