<template>
  <v-container fluid class="pa-3 pa-sm-4 pa-md-6">

    <div class="d-flex align-center flex-wrap gap-3 mb-4 mb-sm-6">
      <div class="flex-grow-1">
        <h1 class="text-h6 text-sm-h5 font-weight-bold">Paneli i Administratorit</h1>
        <p class="text-body-2 text-medium-emphasis">Përmbledhje e sistemit — 30 ditët e fundit</p>
      </div>
      <v-btn color="primary" variant="tonal" prepend-icon="mdi-tune" to="/admin/settings" rounded="lg">Cilësimet</v-btn>
      <v-btn color="primary" variant="tonal" prepend-icon="mdi-server-network" to="/admin/providers" rounded="lg">Providers</v-btn>
    </div>

    <v-alert v-if="error" type="error" variant="tonal" rounded="xl" class="mb-4">{{ error }}</v-alert>

    <!-- KPI row -->
    <v-row class="mb-4 mb-sm-6">
      <v-col v-for="kpi in kpis" :key="kpi.label" cols="6" sm="3">
        <v-card rounded="xl" elevation="0" border class="pa-3 pa-sm-4">
          <div class="d-flex align-center justify-space-between mb-2">
            <v-avatar :color="`${kpi.color}-lighten-4`" size="36" rounded="lg">
              <v-icon :color="kpi.color" size="18">{{ kpi.icon }}</v-icon>
            </v-avatar>
          </div>
          <p class="text-h5 font-weight-bold mb-0">{{ kpi.value }}</p>
          <p class="text-caption text-medium-emphasis">{{ kpi.label }}</p>
        </v-card>
      </v-col>
    </v-row>

    <v-row>
      <!-- Usage chart -->
      <v-col cols="12" md="8">
        <UsageChart :daily="usage?.daily ?? []" title="Përdorimi ditor" />

        <!-- Live sessions -->
        <v-card rounded="xl" elevation="0" border class="mt-4">
          <v-card-title class="text-body-1 font-weight-bold pt-4 px-4">
            <v-icon start color="success">mdi-broadcast</v-icon>Sesione në vazhdim
          </v-card-title>
          <v-card-text class="px-4 pb-4">
            <p v-if="!liveSessions.length" class="text-caption text-disabled ma-0">Asnjë sesion aktiv tani.</p>
            <v-list v-else density="compact" class="pa-0">
              <v-list-item v-for="s in liveSessions" :key="s.id" rounded="lg" border class="mb-1">
                <v-list-item-title class="text-body-2 font-weight-bold">{{ s.title }}</v-list-item-title>
                <v-list-item-subtitle class="text-caption">{{ s.teacherId }} · {{ s.participantCount }} studentë · {{ s.joinCode }}</v-list-item-subtitle>
                <template #append>
                  <StatusChip :status="s.status" class="mr-2" />
                  <v-btn size="small" variant="tonal" prepend-icon="mdi-monitor-eye" :to="`/admin/monitor/${s.id}`">Monitoro</v-btn>
                </template>
              </v-list-item>
            </v-list>
          </v-card-text>
        </v-card>
      </v-col>

      <!-- Provider health -->
      <v-col cols="12" md="4">
        <v-card rounded="xl" elevation="0" border height="100%">
          <v-card-title class="text-body-1 font-weight-bold pt-4 px-4">
            <v-icon start color="primary">mdi-server-network</v-icon>
            Providers
          </v-card-title>
          <v-card-text class="px-4 pb-2">
            <div v-if="!providerStore.providers.length" class="text-center py-8">
              <v-icon size="40" color="grey-lighten-2">mdi-server-off</v-icon>
              <p class="text-caption text-disabled mt-2">Nuk ka providers të konfiguruar.</p>
              <v-btn size="small" variant="tonal" to="/admin/providers" class="mt-2" rounded="lg">Konfiguro</v-btn>
            </div>
            <v-list v-else density="compact" nav class="pa-0">
              <v-list-item
                v-for="p in providerStore.providers" :key="p.id"
                :border="true" rounded="lg" class="mb-1 px-2"
              >
                <template #prepend>
                  <v-icon size="14" :color="p.enabled ? 'success' : 'grey'" class="mr-2">
                    {{ p.enabled ? 'mdi-check-circle' : 'mdi-minus-circle' }}
                  </v-icon>
                </template>
                <v-list-item-title class="text-body-2">{{ p.displayName }}</v-list-item-title>
                <template #append>
                  <div class="d-flex align-center gap-1">
                    <v-chip size="x-small" :color="typeColor(p.providerType)" variant="tonal">{{ p.providerType }}</v-chip>
                    <span class="text-caption text-disabled">P{{ p.priority }}</span>
                  </div>
                </template>
              </v-list-item>
            </v-list>
          </v-card-text>
          <v-card-actions v-if="providerStore.providers.length" class="px-4 pb-4 pt-0">
            <v-btn variant="tonal" size="small" to="/admin/providers" prepend-icon="mdi-cog" block rounded="lg">Konfiguro</v-btn>
          </v-card-actions>
        </v-card>
      </v-col>
    </v-row>

    <v-row class="mt-2">
      <!-- Languages -->
      <v-col cols="12" sm="6">
        <v-card rounded="xl" elevation="0" border>
          <v-card-title class="text-body-1 font-weight-bold pt-4 px-4">
            <v-icon start color="primary">mdi-translate</v-icon>
            Gjuhët e aktivizuara
          </v-card-title>
          <v-card-text class="px-4 pb-3">
            <v-list density="compact" nav class="pa-0">
              <v-list-item v-for="lang in languages" :key="lang.code" class="px-0">
                <template #prepend>
                  <span style="font-size:22px; line-height:1" class="mr-3">{{ lang.flag }}</span>
                </template>
                <v-list-item-title class="text-body-2 font-weight-bold">{{ lang.name }}</v-list-item-title>
                <v-list-item-subtitle class="text-caption">{{ lang.code }}</v-list-item-subtitle>
                <template #append>
                  <div class="d-flex gap-1">
                    <v-chip size="x-small" :color="lang.source ? 'success' : 'grey'" variant="tonal">Burim</v-chip>
                    <v-chip size="x-small" :color="lang.target ? 'purple' : 'grey'" variant="tonal">Përkthim</v-chip>
                    <v-chip size="x-small" color="teal" variant="tonal">{{ lang.voices }} zëra</v-chip>
                  </div>
                </template>
              </v-list-item>
            </v-list>
          </v-card-text>
        </v-card>
      </v-col>

      <!-- Policy -->
      <v-col cols="12" sm="6">
        <v-card rounded="xl" elevation="0" border>
          <v-card-title class="text-body-1 font-weight-bold pt-4 px-4">
            <v-icon start color="primary">mdi-shield-check</v-icon>
            Politikat
          </v-card-title>
          <v-card-text class="px-4 pb-3">
            <v-list density="compact" nav class="pa-0">
              <v-list-item v-for="policy in policies" :key="policy.label" class="px-0">
                <v-list-item-title class="text-body-2 font-weight-bold">{{ policy.label }}</v-list-item-title>
                <v-list-item-subtitle class="text-caption">{{ policy.description }}</v-list-item-subtitle>
                <template #append>
                  <v-chip size="small" color="primary" variant="tonal" class="font-weight-bold">{{ policy.value }}</v-chip>
                </template>
              </v-list-item>
            </v-list>
          </v-card-text>
        </v-card>
      </v-col>
    </v-row>

  </v-container>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useProviderStore } from '../../stores/provider.js'
import { adminApi } from '../../services/providerApi.js'
import { apiErrorMessage } from '../../services/api.js'
import { LANGUAGE_META } from '../../stores/config.js'
import UsageChart from '../../components/admin/UsageChart.vue'
import StatusChip from '../../components/shared/StatusChip.vue'

const providerStore = useProviderStore()
const usage = ref(null)
const settings = ref(null)
const liveSessions = ref([])
const error = ref('')
let timer = null

async function load() {
  try {
    const [u, s, l] = await Promise.all([adminApi.usage(30), adminApi.settings(), adminApi.liveSessions()])
    usage.value = u
    settings.value = s
    liveSessions.value = l
    error.value = ''
  } catch (e) {
    error.value = apiErrorMessage(e, 'Të dhënat e adminit nuk u ngarkuan (nevojitet roli admin).')
  }
}

onMounted(() => {
  providerStore.fetchProviders().catch(() => {})
  load()
  timer = setInterval(() => adminApi.liveSessions().then(l => { liveSessions.value = l }).catch(() => {}), 10000)
})
onUnmounted(() => clearInterval(timer))

const kpis = computed(() => [
  { label: 'Sesione aktive', value: usage.value?.activeSessions ?? 0, icon: 'mdi-broadcast', color: 'success' },
  { label: 'Studentë (30 ditë)', value: usage.value?.participants ?? 0, icon: 'mdi-account-group', color: 'blue' },
  { label: 'Minuta live', value: usage.value?.totalMinutes ?? 0, icon: 'mdi-clock-outline', color: 'purple' },
  { label: 'Kosto e vlerësuar', value: `$${((usage.value?.estimatedCostCents ?? 0) / 100).toFixed(2)}`, icon: 'mdi-cash', color: 'orange' },
])

const languages = computed(() => ['IT', 'EN', 'SQ'].map(code => ({
  code,
  name: LANGUAGE_META[code].label,
  flag: LANGUAGE_META[code].flag,
  source: settings.value?.enabledSourceLanguages?.includes(code),
  target: settings.value?.enabledTargetLanguages?.includes(code),
  voices: settings.value?.voicesPerLanguage?.[code]?.length ?? 0,
})))

const policies = computed(() => {
  const s = settings.value
  if (!s) return []
  return [
    { label: 'Maksimumi i studentëve', description: 'Për sesion', value: s.maxParticipantsPerSession },
    { label: 'Ruajtja e transkriptit', description: s.storeTranscripts ? 'Fshihet automatikisht pas' : 'Transkriptet nuk ruhen', value: s.storeTranscripts ? `${s.transcriptRetentionDays} ditë` : 'Joaktiv' },
    { label: 'Regjistrimi i audios', description: 'Mbajtja e regjistrimeve', value: s.allowRecording ? `${s.recordingRetentionDays} ditë` : 'I ndaluar' },
    { label: 'Kohëzgjatja maksimale', description: 'Sesioni mbyllet pas', value: `${s.sessionMaxDurationMinutes} min` },
    { label: 'Buxheti për sesion', description: 'Providers me pagesë', value: `$${(s.costBudgetPerSessionCents / 100).toFixed(2)}` },
  ]
})

const typeColors = { STT: 'blue', TRANSLATION: 'purple', TTS: 'teal' }
function typeColor(t) { return typeColors[t] }
</script>
