<template>
  <v-dialog v-model="model" max-width="560" :fullscreen="xs" scrollable>
    <v-card :rounded="xs ? 0 : 'xl'">
      <v-card-title class="d-flex align-center pt-5 px-6">
        <span class="text-h6 font-weight-bold">Sesion i ri</span><v-spacer />
        <v-btn icon="mdi-close" variant="text" aria-label="Mbyll" class="mr-n3" @click="model = false" />
      </v-card-title>

      <v-card-text class="px-6">
        <v-form ref="formRef" @submit.prevent="submit">
          <v-text-field v-model="form.title" label="Titulli i leksionit" placeholder="p.sh. Hyrje në biologji" maxlength="255" autofocus
            :rules="[v => !!v?.trim() || 'Shkruani titullin']" class="mb-2 mt-2" />
          <v-combobox v-model="form.courseId" :items="courses" label="Kursi (opsional)" maxlength="100" hide-details class="mb-6" />

          <v-autocomplete v-model="form.sourceLanguage" :items="languageItems" :disabled="form.autoDetectSource" label="Ju flisni" hide-details
            prepend-inner-icon="mdi-microphone-outline" />
          <v-checkbox v-if="configStore.serverStt" v-model="form.autoDetectSource" label="Gjeje vetë gjuhën ndërsa flas" color="primary" density="compact" hide-details />
          <v-autocomplete v-model="form.targetLanguages" :items="targetLangItems" multiple chips closable-chips label="Përkthe në" class="mt-4"
            prepend-inner-icon="mdi-translate" hint="Studentët zgjedhin mes këtyre gjuhëve. Bosh do të thotë pa përkthim." persistent-hint />

          <v-btn variant="text" class="mt-4 ml-n4" :append-icon="more ? 'mdi-chevron-up' : 'mdi-chevron-down'" :aria-expanded="more" @click="more = !more">Më shumë opsione</v-btn>
          <div v-show="more" class="pt-2">
            <v-select v-if="configStore.config?.authMode === 'oidc'" v-model="form.accessMode" :items="accessModes" label="Kush mund të hyjë" />
            <v-text-field v-model.number="form.maxParticipants" label="Maksimumi i studentëve" type="number" min="1" :max="maxParticipants" hide-details class="mb-2" />
            <v-switch v-model="form.studentTranscriptDownloadEnabled" label="Studentët mund ta shkarkojnë transkriptin" color="primary" density="compact" hide-details />
            <v-switch v-model="form.transcriptStorageEnabled" label="Ruaj transkriptin pas leksionit" color="primary" density="compact" hide-details
              :disabled="configStore.config && !configStore.config.storeTranscripts" />
            <v-switch v-model="form.recordingEnabled" label="Regjistro zërin tim (studentët nuk e marrin)" color="primary" density="compact" hide-details
              :disabled="configStore.config && !configStore.config.allowRecording" />
          </div>
          <v-alert v-if="error" type="error" variant="tonal" density="compact" class="mt-4" role="alert">{{ error }}</v-alert>
        </v-form>
      </v-card-text>

      <v-card-actions class="px-6 pb-5 pt-3">
        <v-spacer />
        <v-btn variant="text" size="large" @click="model = false">Anulo</v-btn>
        <v-btn color="primary" variant="flat" size="large" class="px-6" :loading="saving" @click="submit">Krijo sesionin</v-btn>
      </v-card-actions>
    </v-card>
  </v-dialog>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { useSessionStore } from '../../stores/session.js'
import { useDisplay } from 'vuetify'
import { useConfigStore, LANGUAGE_META } from '../../stores/config.js'
import { apiErrorMessage } from '../../services/api.js'

const model = defineModel()
const emit = defineEmits(['created'])
const sessionStore = useSessionStore()
const { xs } = useDisplay()
const more = ref(false)
const configStore = useConfigStore()
const formRef = ref()
const saving = ref(false)
const error = ref('')

const maxParticipants = computed(() => configStore.config?.maxParticipantsPerSession ?? 300)

/** Teachers usually repeat the same course and languages, so the last session fills them in. */
function defaults() {
  const last = sessionStore.sessions[0]
  return {
    title: '',
    courseId: last?.courseId ?? null,
    sourceLanguage: last?.sourceLanguage ?? 'IT',
    autoDetectSource: false,
    targetLanguages: [...(last?.targetLanguages ?? [])],
    accessMode: 'OPEN',
    maxParticipants: maxParticipants.value,
    recordingEnabled: false,
    studentTranscriptDownloadEnabled: true,
    transcriptStorageEnabled: true,
  }
}
const form = ref(defaults())

watch(model, async (open) => {
  if (!open) return
  error.value = ''
  more.value = false
  await configStore.load()
  form.value = { ...defaults(), title: form.value.title }
})

const courses = computed(() => [...new Set(sessionStore.sessions.map(s => s.courseId).filter(Boolean))])
const langItem = (v) => ({ title: `${LANGUAGE_META[v]?.flag ?? ''} ${LANGUAGE_META[v]?.label ?? v}`, value: v })
const languageItems = computed(() => configStore.sourceLanguages.map(langItem))
const targetLangItems = computed(() => configStore.targetLanguages.filter(l => l !== form.value.sourceLanguage).map(langItem))
watch(() => form.value.sourceLanguage, (src) => {
  form.value.targetLanguages = form.value.targetLanguages.filter(l => l !== src)
})

const accessModes = [
  { title: 'Kushdo që ka kodin', value: 'OPEN' },
  { title: 'Vetëm përdorues me llogari', value: 'CLOSED' },
]

function resetForm() {
  form.value = defaults()
  formRef.value?.resetValidation()
}

async function submit() {
  const { valid } = await formRef.value.validate()
  if (!valid) return
  saving.value = true
  error.value = ''
  try {
    const payload = { ...form.value, title: form.value.title.trim(), courseId: form.value.courseId?.trim() || null, sourceLanguage: form.value.autoDetectSource ? 'AUTO' : form.value.sourceLanguage }
    const session = await sessionStore.createSession(payload)
    model.value = false
    resetForm()
    emit('created', session.id)
  } catch (e) {
    error.value = apiErrorMessage(e, 'Sesioni nuk u krijua. Kontrolloni lidhjen me serverin.')
  } finally {
    saving.value = false
  }
}
</script>
