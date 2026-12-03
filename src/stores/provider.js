import { defineStore } from 'pinia'
import { ref } from 'vue'
import { providerApi, adminApi } from '../services/providerApi.js'

export const useProviderStore = defineStore('provider', () => {
  const providers = ref([])
  const usage = ref(null)
  const loading = ref(false)

  async function fetchProviders() {
    loading.value = true
    try {
      providers.value = await providerApi.list()
      return providers.value
    } finally {
      loading.value = false
    }
  }

  function replace(updated) {
    const idx = providers.value.findIndex(p => p.id === updated.id)
    if (idx !== -1) providers.value[idx] = updated
    else providers.value.push(updated)
    return updated
  }

  async function toggleProvider(id) {
    const p = providers.value.find(x => x.id === id)
    if (!p) return
    return replace(await providerApi.update(id, { providerCode: p.providerCode, providerType: p.providerType, enabled: !p.enabled }))
  }

  async function updateProvider(id, patch) {
    const p = providers.value.find(x => x.id === id)
    if (!p) return
    return replace(await providerApi.update(id, { providerCode: p.providerCode, providerType: p.providerType, ...patch }))
  }

  async function createProvider(payload) {
    return replace(await providerApi.create(payload))
  }

  async function removeProvider(id) {
    await providerApi.remove(id)
    providers.value = providers.value.filter(p => p.id !== id)
  }

  function getByType(type) {
    return providers.value.filter(p => p.providerType === type)
  }

  async function fetchUsage(days = 30) {
    usage.value = await adminApi.usage(days)
    return usage.value
  }

  return { providers, usage, loading, fetchProviders, toggleProvider, updateProvider, createProvider, removeProvider, getByType, fetchUsage }
})
