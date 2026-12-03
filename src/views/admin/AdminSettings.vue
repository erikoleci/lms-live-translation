<template>
  <v-container class="pa-3 pa-sm-4 pa-md-6" max-width="960">
    <div class="d-flex align-center flex-wrap gap-3 mb-4 mb-sm-6">
      <v-btn icon="mdi-arrow-left" variant="text" size="small" to="/admin" aria-label="Kthehu" />
      <div class="flex-grow-1">
        <h1 class="text-h6 text-sm-h5 font-weight-bold">Cilësimet e sistemit</h1>
        <p class="text-body-2 text-medium-emphasis">Gjuhët, zërat, limitet, ruajtja e të dhënave dhe privatësia</p>
      </div>
      <v-btn color="primary" variant="flat" prepend-icon="mdi-content-save" rounded="lg" :loading="saving" :disabled="!form" @click="save">Ruaj</v-btn>
    </div>

    <v-alert v-if="error" type="error" variant="tonal" rounded="xl" class="mb-4">{{ error }}</v-alert>
    <v-progress-linear v-if="!form && !error" indeterminate color="primary" />

    <template v-if="form">
      <v-row>
        <v-col cols="12" md="6">
          <v-card rounded="xl" border elevation="0" class="h-100">
            <v-card-title class="text-body-1 font-weight-bold pt-4"><v-icon start color="primary">mdi-translate</v-icon>Gjuhët</v-card-title>
            <v-card-text>
              <v-select v-model="form.enabledSourceLanguages" :items="langItems" multiple chips closable-chips label="Gjuhët burim (mësuesi)" class="mb-3" />
              <v-select v-model="form.enabledTargetLanguages" :items="langItems" multiple chips closable-chips label="Gjuhët e përkthimit" />
            </v-card-text>
          </v-card>
        </v-col>
        <v-col cols="12" md="6">
          <v-card rounded="xl" border elevation="0" class="h-100">
            <v-card-title class="text-body-1 font-weight-bold pt-4"><v-icon start color="primary">mdi-account-voice</v-icon>Zërat për gjuhë</v-card-title>
            <v-card-text>
              <v-combobox v-for="l in ['IT', 'EN', 'SQ']" :key="l" v-model="form.voicesPerLanguage[l]" multiple chips closable-chips
                :label="`${LANGUAGE_META[l].flag} ${LANGUAGE_META[l].label}`" hint="p.sh. it-female-1, it-male-1" class="mb-2" />
            </v-card-text>
          </v-card>
        </v-col>
        <v-col cols="12" md="6">
          <v-card rounded="xl" border elevation="0" class="h-100">
            <v-card-title class="text-body-1 font-weight-bold pt-4"><v-icon start color="primary">mdi-timer-cog-outline</v-icon>Sesionet</v-card-title>
            <v-card-text>
              <v-text-field v-model.number="form.sessionMaxDurationMinutes" type="number" min="1" label="Kohëzgjatja maksimale (minuta)" class="mb-3" />
              <v-text-field v-model.number="form.maxParticipantsPerSession" type="number" min="1" label="Maksimumi i studentëve për sesion" class="mb-3" />
              <v-text-field v-model.number="budgetDollars" type="number" min="0" step="0.5" prefix="$" label="Buxheti i kostos për sesion (providers me pagesë)" />
            </v-card-text>
          </v-card>
        </v-col>
        <v-col cols="12" md="6">
          <v-card rounded="xl" border elevation="0" class="h-100">
            <v-card-title class="text-body-1 font-weight-bold pt-4"><v-icon start color="primary">mdi-shield-lock-outline</v-icon>Privatësia & ruajtja</v-card-title>
            <v-card-text>
              <v-switch v-model="form.storeTranscripts" color="primary" density="compact" hide-details label="Lejo ruajtjen e transkripteve" />
              <v-text-field v-model.number="form.transcriptRetentionDays" type="number" min="1" label="Ruajtja e transkripteve (ditë)" class="my-2"
                :disabled="!form.storeTranscripts" hint="p.sh. 30 / 90 / 180" persistent-hint />
              <v-switch v-model="form.allowRecording" color="primary" density="compact" hide-details label="Lejo regjistrimin e audios së mësuesit" />
              <v-text-field v-model.number="form.recordingRetentionDays" type="number" min="1" label="Ruajtja e regjistrimeve (ditë)" class="my-2"
                :disabled="!form.allowRecording" />
              <v-switch v-model="form.allowTranscriptExport" color="primary" density="compact" hide-details label="Lejo shkarkimin e transkriptit nga studentët" />
            </v-card-text>
          </v-card>
        </v-col>
        <v-col cols="12" md="6">
          <v-card rounded="xl" border elevation="0" class="h-100">
            <v-card-title class="text-body-1 font-weight-bold pt-4"><v-icon start color="primary">mdi-backup-restore</v-icon>Fallback</v-card-title>
            <v-card-text>
              <v-select v-model="form.ttsFailureBehavior" :items="ttsBehaviors" label="Kur dështon TTS" />
              <p class="text-caption text-medium-emphasis">Rradha e provider-ëve dhe fallback-u për STT/përkthim/TTS konfigurohen te
                <router-link to="/admin/providers">Providers</router-link>.</p>
            </v-card-text>
          </v-card>
        </v-col>
        <v-col cols="12" md="6">
          <v-card rounded="xl" border elevation="0" class="h-100">
            <v-card-title class="text-body-1 font-weight-bold pt-4"><v-icon start color="primary">mdi-school-outline</v-icon>Integrimi me LMS</v-card-title>
            <v-card-text>
              <v-switch v-model="form.lmsIntegrationEnabled" color="primary" density="compact" hide-details label="Aktivizo kontrollin e kurseve nga LMS" />
              <v-text-field v-model="form.lmsBaseUrl" label="URL e LMS (TILI)" class="mt-2" :disabled="!form.lmsIntegrationEnabled" />
              <p class="text-caption text-medium-emphasis">SSO me Keycloak aktivizohet në server (OIDC_ENABLED=true).</p>
            </v-card-text>
          </v-card>
        </v-col>
      </v-row>
    </template>
    <v-snackbar v-model="snack" color="success" timeout="2500">Cilësimet u ruajtën</v-snackbar>
  </v-container>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { adminApi } from '../../services/providerApi.js'
import { apiErrorMessage } from '../../services/api.js'
import { LANGUAGE_META, useConfigStore } from '../../stores/config.js'

const form = ref(null)
const error = ref('')
const saving = ref(false)
const snack = ref(false)
const configStore = useConfigStore()

const langItems = ['IT', 'EN', 'SQ'].map(v => ({ title: `${LANGUAGE_META[v].flag} ${LANGUAGE_META[v].label}`, value: v }))
const ttsBehaviors = [{ title: 'Çaktivizo audion, mbaj caption-et (spec)', value: 'DISABLE_AUDIO_KEEP_CAPTIONS' }]

const budgetDollars = computed({
  get: () => (form.value?.costBudgetPerSessionCents ?? 0) / 100,
  set: (v) => { form.value.costBudgetPerSessionCents = Math.round(Number(v || 0) * 100) },
})

onMounted(async () => {
  try {
    const s = await adminApi.settings()
    form.value = { ...s, voicesPerLanguage: { IT: [], EN: [], SQ: [], ...(s.voicesPerLanguage ?? {}) } }
  } catch (e) {
    error.value = apiErrorMessage(e, 'Nevojitet roli admin.')
  }
})

async function save() {
  saving.value = true
  error.value = ''
  try {
    form.value = { ...form.value, ...(await adminApi.updateSettings(form.value)) }
    configStore.load(true)
    snack.value = true
  } catch (e) {
    error.value = apiErrorMessage(e)
  } finally {
    saving.value = false
  }
}
</script>
