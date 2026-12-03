import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { configApi } from '../services/providerApi.js'

export const LANGUAGE_META = {
  SQ: { label: 'Shqip', english: 'Albanian', flag: '🇦🇱', color: 'red', short: 'SHQ', bcp47: 'sq-AL' },
  EN: { label: 'English', english: 'English', flag: '🇬🇧', color: 'blue', short: 'ENG', bcp47: 'en-US' },
  IT: { label: 'Italiano', english: 'Italian', flag: '🇮🇹', color: 'green', short: 'ITA', bcp47: 'it-IT' },
}

/** Voice codes look like "it-female-1" -> "Femër 1" */
export function voiceLabel(code) {
  if (!code) return ''
  if (code === 'device') return 'Zëri i pajisjes'
  const [, gender, n] = code.split('-')
  return `${gender === 'male' ? 'Mashkull' : 'Femër'} ${n ?? ''}`.trim()
}

/** Public runtime configuration from GET /api/config (enabled languages, voices, server STT/TTS). */
export const useConfigStore = defineStore('config', () => {
  const config = ref(null)
  const loading = ref(false)
  const error = ref(null)

  const sourceLanguages = computed(() => config.value?.enabledSourceLanguages ?? ['IT', 'EN', 'SQ'])
  const targetLanguages = computed(() => config.value?.enabledTargetLanguages ?? ['IT', 'EN', 'SQ'])
  const serverStt = computed(() => !!config.value?.serverStt)
  const serverTts = computed(() => !!config.value?.serverTts)

  function voicesFor(lang) {
    return config.value?.voicesPerLanguage?.[lang] ?? []
  }

  async function load(force = false) {
    if (config.value && !force) return config.value
    loading.value = true
    try {
      config.value = await configApi.get()
      error.value = null
    } catch (e) {
      error.value = e
    } finally {
      loading.value = false
    }
    return config.value
  }

  return { config, loading, error, sourceLanguages, targetLanguages, serverStt, serverTts, voicesFor, load }
})
