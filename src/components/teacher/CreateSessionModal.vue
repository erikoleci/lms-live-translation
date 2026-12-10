<template>
  <v-dialog v-model="model" max-width="560" persistent scrollable>
    <v-card rounded="xl">

      <!-- Header -->
      <v-sheet color="primary" rounded="t-xl" class="px-6 py-5">
        <div class="d-flex align-center ga-3">
          <v-avatar color="white" size="40" rounded="lg">
            <v-icon color="primary" size="22">mdi-plus-circle</v-icon>
          </v-avatar>
          <div>
            <div class="text-h6 font-weight-bold text-white">Sesion i Ri</div>
            <div class="text-caption text-white opacity-80">Plotëso të dhënat e sesionit</div>
          </div>
          <v-spacer />
          <v-btn icon="mdi-close" variant="text" color="white" @click="model = false" />
        </div>
      </v-sheet>

      <v-card-text class="pa-6">
        <v-form ref="formRef">

          <!-- Step 1: Info bazë -->
          <div class="text-caption font-weight-bold text-medium-emphasis mb-3 text-uppercase" style="letter-spacing:0.8px">
            📋 Informacioni Bazë
          </div>

          <v-text-field
            v-model="form.title"
            label="Titulli i Sesionit"
            placeholder="p.sh. Hyrje në Machine Learning"
            prepend-inner-icon="mdi-text"
            :rules="[r => !!r || 'Titulli është i detyrueshëm']"
            variant="outlined"
            rounded="lg"
            class="mb-3"
          />

          <v-select
            v-model="form.courseId"
            label="Kursi"
            prepend-inner-icon="mdi-book-open-outline"
            :items="courses"
            item-title="name"
            item-value="id"
            variant="outlined"
            rounded="lg"
            class="mb-4"
          />

          <v-divider class="mb-4" />

          <!-- Step 2: Gjuhët -->
          <div class="text-caption font-weight-bold text-medium-emphasis mb-3 text-uppercase" style="letter-spacing:0.8px">
            🌍 Gjuhët
          </div>

          <v-switch
            v-model="form.autoDetectSource"
            color="primary" density="compact" class="mb-1"
            label="Zbulim automatik i gjuhës (STT në server e gjen vetë)"
            :disabled="!configStore.serverStt"
            hide-details
          />
          <v-autocomplete
            v-model="form.sourceLanguage"
            label="Gjuha e Mësuesit (burim)"
            prepend-inner-icon="mdi-microphone"
            :items="languageItems"
            :disabled="form.autoDetectSource"
            variant="outlined"
            rounded="lg"
            class="mb-3 mt-2"
            :hint="form.autoDetectSource ? 'Do të zbulohet automatikisht ndërsa flisni' : 'Gjuha në të cilën do të flisni'"
            persistent-hint
          />

          <v-autocomplete
            v-model="form.targetLanguages"
            label="Gjuhët e përkthimit (opsionale)"
            prepend-inner-icon="mdi-translate"
            :items="targetLangItems"
            multiple
            chips
            closable-chips
            variant="outlined"
            rounded="lg"
            class="mb-4"
            hint="Zgjidh gjuhët që do të përkthehen; studentët zgjedhin mes tyre. Lëre bosh = shfaqet vetëm gjuha që flet, pa përkthim."
            persistent-hint
          />

          <v-divider class="mb-4" />

          <!-- Step 3: Aksesi -->
          <div class="text-caption font-weight-bold text-medium-emphasis mb-3 text-uppercase" style="letter-spacing:0.8px">
            🔐 Aksesi & Limitet
          </div>

          <v-row class="mb-3">
            <v-col cols="12" sm="6">
              <v-select
                v-model="form.accessMode"
                label="Mënyra e Aksesit"
                prepend-inner-icon="mdi-shield-account"
                :items="accessModes"
                variant="outlined"
                rounded="lg"
              />
            </v-col>
            <v-col cols="12" sm="6">
              <v-text-field
                v-model.number="form.maxParticipants"
                label="Max Studentë"
                type="number"
                prepend-inner-icon="mdi-account-group"
                min="1"
                max="1000"
                variant="outlined"
                rounded="lg"
              />
            </v-col>
          </v-row>

          <!-- Switches -->
          <v-sheet rounded="xl" border class="pa-4">
            <v-switch
              v-model="form.studentTranscriptDownloadEnabled"
              label="Studentët mund të shkarkojnë transcript-in"
              color="primary"
              density="compact"
              hide-details
              class="mb-2"
            />
            <v-switch
              v-model="form.transcriptStorageEnabled"
              label="Ruaj transkriptin pas sesionit"
              color="primary"
              density="compact"
              hide-details
              class="mb-2"
              :disabled="configStore.config && !configStore.config.storeTranscripts"
            />
            <v-switch
              v-model="form.recordingEnabled"
              label="Regjistro audio e mësuesit (server-side)"
              color="primary"
              density="compact"
              hide-details
              :disabled="configStore.config && !configStore.config.allowRecording"
            />
            <p class="text-caption text-medium-emphasis mt-2 mb-0">
              Audio nuk ruhet si parazgjedhje. Regjistrimet nuk janë kurrë të dukshme për studentët.
            </p>
          </v-sheet>
          <v-alert v-if="error" type="error" variant="tonal" density="compact" rounded="lg" class="mt-4">{{ error }}</v-alert>

        </v-form>
      </v-card-text>

      <v-divider />
      <v-card-actions class="px-6 py-4 ga-2">
        <v-btn variant="text" rounded="lg" size="large" @click="model = false">Anulo</v-btn>
        <v-spacer />
        <v-btn color="primary" variant="flat" prepend-icon="mdi-play-circle"
          size="large" rounded="xl" :loading="saving" @click="submit">
          Krijo & Hap
        </v-btn>
      </v-card-actions>
    </v-card>
  </v-dialog>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { useSessionStore } from '../../stores/session.js'
import { useWorkspaceStore } from '../../stores/workspace.js'
import { useConfigStore, LANGUAGE_META } from '../../stores/config.js'
import { apiErrorMessage } from '../../services/api.js'

const model = defineModel()
const emit = defineEmits(['created'])
const sessionStore = useSessionStore()
const workspaceStore = useWorkspaceStore()
const configStore = useConfigStore()
const formRef = ref()
const saving = ref(false)
const error = ref('')

function defaults() {
  return {
    title: '',
    courseId: workspaceStore.courses[0]?.id ?? null,
    sourceLanguage: 'IT',
    autoDetectSource: false,
    targetLanguages: [],
    accessMode: 'OPEN',
    maxParticipants: configStore.config?.maxParticipantsPerSession ?? 300,
    recordingEnabled: false,
    studentTranscriptDownloadEnabled: true,
    transcriptStorageEnabled: true,
  }
}
const form = ref(defaults())

watch(model, (open) => { if (open) { configStore.load(); error.value = '' } })

const courses = computed(() => workspaceStore.courses)
const langItem = (v) => ({ title: `${LANGUAGE_META[v]?.flag ?? ''} ${LANGUAGE_META[v]?.label ?? v}`, value: v })
const languageItems = computed(() => configStore.sourceLanguages.map(langItem))
const targetLangItems = computed(() => configStore.targetLanguages.filter(l => l !== form.value.sourceLanguage).map(langItem))
watch(() => form.value.sourceLanguage, (src) => {
  form.value.targetLanguages = form.value.targetLanguages.filter(l => l !== src)
})

const accessModes = [
  { title: '🔓 I Hapur — kushdo me QR/link', value: 'OPEN' },
  { title: '🔒 I Mbyllur — vetëm përdorues të autentikuar', value: 'CLOSED' },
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
    const payload = { ...form.value, title: form.value.title.trim(), sourceLanguage: form.value.autoDetectSource ? 'AUTO' : form.value.sourceLanguage }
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
