<template>
  <div class="z-page">
    <PageHeader title="Statistikat" :subtitle="auth.isSuperadmin ? 'Përdorimi i gjithë platformës.' : 'Përdorimi nga mësuesit tuaj.'">
      <v-btn-toggle v-model="days" mandatory color="primary" variant="outlined" density="comfortable" rounded="pill" divided>
        <v-btn :value="7">7 ditë</v-btn><v-btn :value="30">30 ditë</v-btn><v-btn :value="90">90 ditë</v-btn>
      </v-btn-toggle>
    </PageHeader>
    <v-alert v-if="error" type="error" variant="tonal" class="mb-4">{{ error }}</v-alert>

    <StatRow :items="stats" :loading="!usage" />
    <div class="cols">
      <UsageChart :daily="usage?.daily ?? []" title="Sipas ditës" />
      <section class="z-panel">
        <div class="z-panel__head"><h2 class="z-panel__title">Gjuhët që zgjodhën studentët</h2></div>
        <ul v-if="languages.length" class="langs">
          <li v-for="[lang, count] in languages" :key="lang">
            <LanguageBadge :lang="lang" /><span>{{ count }}</span>
            <i :style="{ width: `${(count / languages[0][1]) * 100}%` }" />
          </li>
        </ul>
        <p v-else class="z-soft px-5 pb-5">Ende asnjë student në këtë periudhë.</p>
      </section>
    </div>

    <section v-if="auth.isSuperadmin" class="z-panel">
      <div class="z-panel__head"><h2 class="z-panel__title">Shërbimet AI</h2></div>
      <v-table v-if="usage?.byProvider?.length" class="table">
        <thead><tr><th>Shërbimi</th><th>Lloji</th><th class="text-right">Thirrje</th><th class="text-right">Dështime</th><th class="text-right">Sasia</th><th class="text-right">Vonesa</th><th class="text-right">Kosto</th></tr></thead>
        <tbody>
          <tr v-for="p in usage.byProvider" :key="p.providerCode + p.providerType">
            <td>{{ p.providerCode }}</td><td>{{ TYPES[p.providerType] ?? p.providerType }}</td>
            <td class="text-right">{{ p.calls }}</td><td class="text-right" :class="{ 'text-error': p.failures }">{{ p.failures }}</td>
            <td class="text-right">{{ quantity(p) }}</td><td class="text-right">{{ p.avgLatencyMs }} ms</td><td class="text-right">${{ (p.costCents / 100).toFixed(2) }}</td>
          </tr>
        </tbody>
      </v-table>
      <p v-else class="z-soft px-5 pb-5">Asnjë thirrje në këtë periudhë.</p>
    </section>
  </div>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import StatRow from '../../components/shared/StatRow.vue'
import UsageChart from '../../components/admin/UsageChart.vue'
import LanguageBadge from '../../components/shared/LanguageBadge.vue'
import { useAuthStore } from '../../stores/auth.js'
import { adminApi } from '../../services/providerApi.js'
import { apiErrorMessage } from '../../services/api.js'
import { formatMinutes } from '../../data/format.js'

const TYPES = { STT: 'Zë në tekst', TRANSLATION: 'Përkthim', TTS: 'Tekst në zë' }
const auth = useAuthStore()
const days = ref(30)
const usage = ref(null)
const error = ref('')

watch(days, async (period) => {
  try {
    const result = await adminApi.usage(period)
    if (period !== days.value) return // a newer choice is on its way
    usage.value = result
    error.value = ''
  } catch (e) {
    error.value = apiErrorMessage(e, 'Statistikat nuk u ngarkuan.')
  }
}, { immediate: true })

const languages = computed(() => Object.entries(usage.value?.participantsByLanguage ?? {}).sort((a, b) => b[1] - a[1]).slice(0, 8))
const stats = computed(() => [
  { label: 'Sesione', value: usage.value?.sessions ?? 0 },
  { label: 'Kohë live', value: formatMinutes(usage.value?.totalMinutes) },
  { label: 'Studentë', value: usage.value?.participants ?? 0 },
  ...(auth.isSuperadmin ? [{ label: 'Kosto e vlerësuar', value: `$${((usage.value?.estimatedCostCents ?? 0) / 100).toFixed(2)}` }] : []),
])
function quantity(p) {
  if (p.providerType === 'STT') return `${Math.round(p.units / 60000)} min`
  return p.units >= 1000 ? `${(p.units / 1000).toFixed(1)} mijë shkronja` : `${p.units} shkronja`
}
</script>

<style scoped>
.cols { display: grid; grid-template-columns: minmax(0, 3fr) minmax(0, 2fr); gap: 24px; margin-bottom: 24px; }
.langs { list-style: none; margin: 0; padding: 0 20px 16px; }
.langs li { display: grid; grid-template-columns: 1fr auto; gap: 4px; padding: 7px 0; font-size: .9375rem; }
.langs i { grid-column: 1 / -1; height: 5px; border-radius: 3px; background: var(--z-blue); }
.table { background: transparent; border-radius: 0 0 16px 16px; }
.table td, .table th { white-space: nowrap; }
@media (max-width: 960px) { .cols { grid-template-columns: minmax(0, 1fr); } }
</style>
