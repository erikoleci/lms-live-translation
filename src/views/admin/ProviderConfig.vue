<template>
  <v-container fluid class="pa-3 pa-sm-4 pa-md-6">
    <div class="d-flex align-center flex-wrap ga-3 mb-4 mb-sm-6">
      <v-btn icon="mdi-arrow-left" variant="text" size="small" to="/admin" class="mr-1" aria-label="Kthehu" />
      <div class="flex-grow-1">
        <h1 class="text-h6 text-sm-h5 font-weight-bold">Konfigurimi i providerëve AI</h1>
        <p class="text-body-2 text-medium-emphasis">STT, përkthimi dhe TTS — prioriteti, fallback-u dhe limitet ndryshojnë pa ndryshuar kodin</p>
      </div>
      <v-btn color="primary" variant="flat" prepend-icon="mdi-plus" rounded="lg" @click="openCreate">Shto provider</v-btn>
    </div>

    <v-alert v-if="error" type="error" variant="tonal" rounded="xl" class="mb-4">{{ error }}</v-alert>
    <v-alert type="info" variant="tonal" rounded="xl" class="mb-4" density="compact">
      Pa provider STT në server, mësuesi përdor njohjen e të folurit të shfletuesit (falas). Pa provider TTS, studentët përdorin zërin e pajisjes.
      Çelësat API vendosen vetëm në server (variabla mjedisi) dhe nuk dërgohen kurrë te shfletuesi.
    </v-alert>

    <v-tabs v-model="activeType" color="primary" class="mb-4 mb-sm-6" show-arrows>
      <v-tab value="ALL"><v-icon start>mdi-view-grid</v-icon> Të gjithë
        <v-chip size="x-small" class="ml-2" variant="tonal">{{ providerStore.providers.length }}</v-chip></v-tab>
      <v-tab v-for="t in TYPES" :key="t" :value="t"><v-icon start>{{ typeIcon(t) }}</v-icon> {{ t }}
        <v-chip size="x-small" class="ml-2" :color="typeColor(t)" variant="tonal">{{ providerStore.getByType(t).length }}</v-chip></v-tab>
    </v-tabs>

    <v-row>
      <v-col v-for="provider in filteredProviders" :key="provider.id" cols="12" sm="6" lg="4">
        <ProviderCard :provider="provider" @toggle="toggle" @edit="openEdit" @remove="askRemove" />
      </v-col>
    </v-row>

    <!-- Fallback chain -->
    <v-card rounded="xl" elevation="0" border class="mt-6">
      <v-card-title class="text-body-1 font-weight-bold pt-4 px-4">
        <v-icon start color="primary">mdi-backup-restore</v-icon>Zinxhiri i fallback-ut (aktivët)
      </v-card-title>
      <v-card-text class="px-4 pb-4">
        <div v-for="type in TYPES" :key="type" class="mb-4">
          <p class="text-caption font-weight-bold text-uppercase text-medium-emphasis mb-2">{{ type }}</p>
          <div class="d-flex align-center ga-2 flex-wrap">
            <template v-for="(p, i) in chain(type)" :key="p.id">
              <v-chip size="small" :color="typeColor(type)" variant="tonal" :prepend-icon="typeIcon(type)">
                {{ p.displayName }}<span class="ml-1 text-disabled">P{{ p.priority }}</span>
              </v-chip>
              <v-icon v-if="i < chain(type).length - 1" size="14" color="grey">mdi-arrow-right</v-icon>
            </template>
            <span v-if="!chain(type).length" class="text-caption text-disabled">
              {{ type === 'STT' ? 'Shfletuesi (Web Speech API)' : type === 'TTS' ? 'Zëri i pajisjes së studentit' : 'Asnjë — përkthimi nuk do të funksionojë' }}
            </span>
          </div>
        </div>
      </v-card-text>
    </v-card>

    <!-- Create / edit dialog -->
    <v-dialog v-model="dialog" max-width="560" scrollable>
      <v-card v-if="editing" rounded="xl">
        <v-card-title class="pt-6 px-6">
          <v-icon start color="primary">{{ editing.id ? 'mdi-pencil' : 'mdi-plus' }}</v-icon>{{ editing.id ? 'Ndrysho provider-in' : 'Provider i ri' }}
        </v-card-title>
        <v-card-text class="px-6">
          <v-row dense>
            <v-col cols="12" sm="6"><v-select v-model="editing.providerType" :items="TYPES" label="Lloji" :disabled="!!editing.id" /></v-col>
            <v-col cols="12" sm="6"><v-combobox v-model="editing.providerCode" :items="knownCodes(editing.providerType)" label="Kodi" :disabled="!!editing.id" /></v-col>
            <v-col cols="12"><v-text-field v-model="editing.displayName" label="Emri" /></v-col>
            <v-col cols="6"><v-text-field v-model.number="editing.priority" type="number" label="Prioriteti (më i ulëti = i pari)" /></v-col>
            <v-col cols="6"><v-text-field v-model.number="editing.timeoutMs" type="number" label="Timeout (ms)" /></v-col>
            <v-col cols="12"><v-select v-model="editing.supportedLanguages" :items="['IT', 'EN', 'SQ']" multiple chips label="Gjuhët e mbështetura" /></v-col>
            <v-col cols="12"><v-combobox v-model="editing.supportedVoices" multiple chips closable-chips label="Zërat (vetëm TTS)" :disabled="editing.providerType !== 'TTS'" /></v-col>
            <v-col cols="12"><v-select v-model="editing.fallbackProviderCode" :items="fallbackOptions" clearable label="Provider-i rezervë (fallback)" /></v-col>
            <v-col cols="12" sm="6"><v-text-field v-model="editing.credentialsRef" label="Referenca e kredencialeve" hint="p.sh. openai, azure-speech" persistent-hint /></v-col>
            <v-col cols="12" sm="6"><v-text-field v-model.number="editing.costLimitDollars" type="number" min="0" step="1" prefix="$" label="Limiti mujor i kostos" /></v-col>
            <v-col cols="12"><v-text-field v-model="editing.endpointUrl" label="Endpoint URL (worker lokal / self-hosted)" placeholder="http://localhost:8000" /></v-col>
            <v-col cols="12"><v-switch v-model="editing.enabled" color="success" label="Aktiv" hide-details /></v-col>
          </v-row>
        </v-card-text>
        <v-card-actions class="px-6 pb-6 ga-2">
          <v-spacer />
          <v-btn variant="text" @click="dialog = false">Anulo</v-btn>
          <v-btn color="primary" variant="flat" rounded="lg" :loading="saving" @click="save">Ruaj</v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>

    <v-dialog v-model="removeDialog" max-width="380">
      <v-card rounded="xl">
        <v-card-title class="pt-5 px-6">Të hiqet provider-i?</v-card-title>
        <v-card-text class="px-6">Konfigurimi fshihet përgjithmonë. Për ta ndalur përkohësisht, thjesht çaktivizojeni.</v-card-text>
        <v-card-actions class="px-6 pb-5"><v-spacer />
          <v-btn variant="text" @click="removeDialog = false">Anulo</v-btn>
          <v-btn color="error" variant="flat" @click="remove">Fshi</v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>

    <v-snackbar v-model="snack.show" :color="snack.color" timeout="2500">{{ snack.text }}</v-snackbar>
  </v-container>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useProviderStore } from '../../stores/provider.js'
import { useConfigStore } from '../../stores/config.js'
import { apiErrorMessage } from '../../services/api.js'
import ProviderCard from '../../components/admin/ProviderCard.vue'

const TYPES = ['STT', 'TRANSLATION', 'TTS']
const KNOWN = {
  STT: ['DEEPGRAM', 'GROQ_WHISPER', 'WHISPER_LOCAL', 'OPENAI_WHISPER', 'AZURE_SPEECH'],
  TRANSLATION: ['GOOGLE_FREE', 'MYMEMORY_FREE', 'LIBRETRANSLATE', 'OPENAI_TRANSLATION', 'AZURE_TRANSLATOR'],
  TTS: ['GOOGLE_FREE_TTS', 'PIPER_LOCAL', 'OPENAI_TTS', 'AZURE_TTS'],
}

const providerStore = useProviderStore()
const configStore = useConfigStore()
const activeType = ref('ALL')
const dialog = ref(false)
const removeDialog = ref(false)
const removeId = ref(null)
const editing = ref(null)
const saving = ref(false)
const error = ref('')
const snack = ref({ show: false, text: '', color: 'success' })

onMounted(() => {
  providerStore.fetchProviders().catch(e => { error.value = apiErrorMessage(e, 'Nevojitet roli admin.') })
})

const filteredProviders = computed(() => activeType.value === 'ALL' ? providerStore.providers : providerStore.getByType(activeType.value))

/** Mirrors the backend chain order: priority, following fallback codes. */
function chain(type) {
  const enabled = providerStore.getByType(type).filter(p => p.enabled).sort((a, b) => a.priority - b.priority)
  const byCode = Object.fromEntries(enabled.map(p => [p.providerCode, p]))
  const out = []
  const seen = new Set()
  for (const p of enabled) {
    let cur = p
    while (cur && !seen.has(cur.providerCode)) {
      seen.add(cur.providerCode)
      out.push(cur)
      cur = byCode[cur.fallbackProviderCode]
    }
  }
  return out
}

function knownCodes(type) { return KNOWN[type] ?? [] }
const fallbackOptions = computed(() => providerStore.getByType(editing.value?.providerType)
  .filter(p => p.providerCode !== editing.value?.providerCode).map(p => p.providerCode))

const typeColors = { STT: 'blue', TRANSLATION: 'purple', TTS: 'teal' }
const typeIcons = { STT: 'mdi-microphone-settings', TRANSLATION: 'mdi-translate', TTS: 'mdi-speaker-wireless' }
function typeColor(t) { return typeColors[t] }
function typeIcon(t) { return typeIcons[t] }

function openCreate() {
  editing.value = {
    providerType: activeType.value === 'ALL' ? 'TRANSLATION' : activeType.value, providerCode: '', displayName: '',
    priority: 100, timeoutMs: 8000, supportedLanguages: ['IT', 'EN', 'SQ'], supportedVoices: [], fallbackProviderCode: null,
    credentialsRef: '', costLimitDollars: null, endpointUrl: '', enabled: true,
  }
  dialog.value = true
}

function openEdit(id) {
  const p = providerStore.providers.find(x => x.id === id)
  if (!p) return
  editing.value = { ...p, costLimitDollars: p.costLimitCents != null ? p.costLimitCents / 100 : null }
  dialog.value = true
}

async function save() {
  const e = editing.value
  const payload = {
    providerCode: (e.providerCode || '').trim().toUpperCase(),
    providerType: e.providerType,
    displayName: e.displayName ?? '',
    priority: e.priority,
    timeoutMs: e.timeoutMs,
    enabled: e.enabled,
    supportedLanguages: e.supportedLanguages,
    supportedVoices: e.supportedVoices,
    fallbackProviderCode: e.fallbackProviderCode ?? '',
    credentialsRef: e.credentialsRef ?? '',
    costLimitCents: e.costLimitDollars === null || e.costLimitDollars === '' ? -1 : Math.round(Number(e.costLimitDollars) * 100),
    endpointUrl: e.endpointUrl ?? '',
  }
  saving.value = true
  try {
    if (e.id) await providerStore.updateProvider(e.id, payload)
    else await providerStore.createProvider(payload)
    dialog.value = false
    configStore.load(true)
    snack.value = { show: true, text: 'Provider-i u ruajt', color: 'success' }
  } catch (err) {
    snack.value = { show: true, text: apiErrorMessage(err), color: 'error' }
  } finally {
    saving.value = false
  }
}

async function toggle(id) {
  try {
    await providerStore.toggleProvider(id)
    configStore.load(true)
  } catch (err) {
    snack.value = { show: true, text: apiErrorMessage(err), color: 'error' }
  }
}

function askRemove(id) { removeId.value = id; removeDialog.value = true }
async function remove() {
  try {
    await providerStore.removeProvider(removeId.value)
    configStore.load(true)
  } catch (err) {
    snack.value = { show: true, text: apiErrorMessage(err), color: 'error' }
  } finally {
    removeDialog.value = false
  }
}
</script>
