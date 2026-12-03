<template>
  <v-container fluid class="pa-3 pa-sm-4 pa-md-6">
    <div class="d-flex align-center flex-wrap gap-3 mb-4 mb-sm-6">
      <v-btn icon="mdi-arrow-left" variant="text" size="small" to="/admin" aria-label="Kthehu" />
      <div class="flex-grow-1">
        <h1 class="text-h6 text-sm-h5 font-weight-bold">Statistikat e përdorimit</h1>
        <p class="text-body-2 text-medium-emphasis">Sesione, minuta, studentë dhe thirrje te providers (pa ruajtur audio)</p>
      </div>
      <v-select v-model="days" :items="periods" density="compact" hide-details style="max-width:180px" rounded="lg" />
      <v-btn icon="mdi-refresh" variant="tonal" size="small" :loading="loading" aria-label="Rifresko" @click="load" />
    </div>

    <v-alert v-if="error" type="error" variant="tonal" rounded="xl" class="mb-4">{{ error }}</v-alert>

    <v-row class="mb-2">
      <v-col v-for="kpi in kpis" :key="kpi.label" cols="6" md="3">
        <v-card rounded="xl" elevation="0" border class="pa-4">
          <v-avatar :color="kpi.color" size="36" rounded="lg" class="mb-2"><v-icon color="white" size="18">{{ kpi.icon }}</v-icon></v-avatar>
          <p class="text-h5 font-weight-bold mb-0">{{ kpi.value }}</p>
          <p class="text-caption text-medium-emphasis">{{ kpi.label }}</p>
        </v-card>
      </v-col>
    </v-row>

    <UsageChart :daily="usage?.daily ?? []" :title="`Ditore — ${days} ditët e fundit`" class="mb-4" />

    <v-row>
      <v-col cols="12" md="8">
        <v-card rounded="xl" elevation="0" border>
          <v-card-title class="text-body-1 font-weight-bold pt-4 px-4">
            <v-icon start color="primary">mdi-server-network</v-icon>Sipas provider-it
          </v-card-title>
          <v-table density="comfortable">
            <thead>
              <tr>
                <th>Provider</th><th>Lloji</th><th class="text-right">Thirrje</th><th class="text-right">Dështime</th>
                <th class="text-right">Njësi</th><th class="text-right">Vonesa mes.</th><th class="text-right">Kosto</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="p in usage?.byProvider ?? []" :key="p.providerCode + p.providerType">
                <td class="font-weight-medium">{{ p.providerCode }}</td>
                <td><v-chip size="x-small" variant="tonal" :color="typeColor(p.providerType)">{{ p.providerType }}</v-chip></td>
                <td class="text-right">{{ p.calls }}</td>
                <td class="text-right" :class="p.failures ? 'text-error' : ''">{{ p.failures }}</td>
                <td class="text-right">{{ formatUnits(p) }}</td>
                <td class="text-right">{{ p.avgLatencyMs }} ms</td>
                <td class="text-right">${{ (p.costCents / 100).toFixed(2) }}</td>
              </tr>
              <tr v-if="!(usage?.byProvider?.length)"><td colspan="7" class="text-center text-disabled">Asnjë thirrje në këtë periudhë.</td></tr>
            </tbody>
          </v-table>
        </v-card>
      </v-col>
      <v-col cols="12" md="4">
        <v-card rounded="xl" elevation="0" border>
          <v-card-title class="text-body-1 font-weight-bold pt-4 px-4">
            <v-icon start color="primary">mdi-translate</v-icon>Gjuhët e studentëve
          </v-card-title>
          <v-card-text>
            <div v-for="(count, lang) in usage?.participantsByLanguage ?? {}" :key="lang" class="d-flex align-center gap-2 mb-2">
              <LanguageBadge :lang="lang" />
              <v-progress-linear :model-value="(count / maxLang) * 100" color="primary" height="8" rounded class="flex-grow-1" />
              <span class="text-caption font-weight-bold" style="min-width:28px">{{ count }}</span>
            </div>
            <p v-if="!Object.keys(usage?.participantsByLanguage ?? {}).length" class="text-caption text-disabled ma-0">Nuk ka të dhëna.</p>
          </v-card-text>
        </v-card>
      </v-col>
    </v-row>
  </v-container>
</template>

<script setup>
import { ref, computed, watch, onMounted } from 'vue'
import { adminApi } from '../../services/providerApi.js'
import { apiErrorMessage } from '../../services/api.js'
import UsageChart from '../../components/admin/UsageChart.vue'
import LanguageBadge from '../../components/shared/LanguageBadge.vue'

const days = ref(30)
const periods = [{ title: '7 ditë', value: 7 }, { title: '30 ditë', value: 30 }, { title: '90 ditë', value: 90 }]
const usage = ref(null)
const loading = ref(false)
const error = ref('')

async function load() {
  loading.value = true
  try {
    usage.value = await adminApi.usage(days.value)
    error.value = ''
  } catch (e) {
    error.value = apiErrorMessage(e)
  } finally {
    loading.value = false
  }
}
onMounted(load)
watch(days, load)

const kpis = computed(() => [
  { label: 'Sesione', value: usage.value?.sessions ?? 0, icon: 'mdi-video-wireless', color: 'primary' },
  { label: 'Orë live', value: `${Math.floor((usage.value?.totalMinutes ?? 0) / 60)}h ${(usage.value?.totalMinutes ?? 0) % 60}m`, icon: 'mdi-clock-outline', color: 'success' },
  { label: 'Studentë', value: usage.value?.participants ?? 0, icon: 'mdi-account-group', color: 'blue' },
  { label: 'Kosto e vlerësuar', value: `$${((usage.value?.estimatedCostCents ?? 0) / 100).toFixed(2)}`, icon: 'mdi-cash', color: 'orange' },
])
const maxLang = computed(() => Math.max(1, ...Object.values(usage.value?.participantsByLanguage ?? {})))

function typeColor(t) { return { STT: 'blue', TRANSLATION: 'purple', TTS: 'teal' }[t] }
function formatUnits(p) {
  if (p.providerType === 'STT') return `${Math.round(p.units / 60000)} min`
  return p.units >= 1000 ? `${(p.units / 1000).toFixed(1)}K kar.` : `${p.units} kar.`
}
</script>
