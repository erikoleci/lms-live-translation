<template>
  <v-sheet
    class="d-flex align-center justify-center pa-4"
    style="min-height:100vh; background: linear-gradient(135deg, #1565C0 0%, #0288D1 50%, #00BCD4 100%)"
  >
    <v-card rounded="2xl" elevation="12" max-width="440" width="100%">

      <!-- Header me logo -->
      <div class="d-flex flex-column align-center pa-8 pb-5">
        <v-avatar size="80" rounded="2xl" class="mb-4" elevation="4">
          <v-img src="/zana.png" alt="ZANA" cover />
        </v-avatar>
        <h1 class="text-h5 font-weight-bold text-center mb-1">Hyr në Sesion Live</h1>
        <p class="text-body-2 text-medium-emphasis text-center">
          Fute kodin e sesionit ose skano QR-kodin
        </p>
      </div>

      <v-card-text class="px-6 pb-2">

        <!-- Session found -->
        <v-alert v-if="info" type="success" variant="tonal" rounded="xl" density="compact" class="mb-4" icon="mdi-broadcast">
          <div class="text-body-2 font-weight-bold">{{ info.title }}</div>
          <div class="text-caption">
            {{ statusLabel(info.status) }} · {{ info.currentParticipants }}/{{ info.maxParticipants }} studentë
            <span v-if="info.accessMode === 'CLOSED'"> · 🔒 vetëm me llogari LMS</span>
          </div>
        </v-alert>

        <!-- Kodi i sesionit — i madh dhe i qartë -->
        <div class="text-center mb-2">
          <span class="text-caption font-weight-bold text-medium-emphasis text-uppercase" style="letter-spacing:0.8px">
            Kodi i Sesionit
          </span>
        </div>
        <v-text-field
          :model-value="form.code"
          placeholder="p.sh. K7QX9P"
          prepend-inner-icon="mdi-key-variant"
          :rules="[r => !!r || 'Kodi është i detyrueshëm', r => r.length >= 4 || 'Kodi shumë i shkurtër']"
          variant="outlined"
          rounded="xl"
          class="mb-3"
          style="font-size:20px; letter-spacing:4px; font-weight:700"
          autofocus
          maxlength="8"
          aria-label="Kodi i sesionit"
          @update:model-value="onCodeInput"
        />

        <v-text-field
          v-model="form.name"
          label="Emri juaj (opsional)"
          placeholder="Anonim"
          prepend-inner-icon="mdi-account-outline"
          variant="outlined"
          rounded="xl"
          class="mb-5"
        />

        <!-- Zgjedhja e gjuhës — e qartë vizualisht -->
        <div class="text-caption font-weight-bold text-medium-emphasis text-uppercase mb-3" style="letter-spacing:0.8px">
          🌍 Gjuha e Caption-eve
        </div>
        <v-autocomplete
          v-model="form.language"
          :items="languageOptions"
          item-title="label"
          item-value="value"
          variant="outlined"
          rounded="xl"
          prepend-inner-icon="mdi-translate"
          label="Gjuha jote"
          hide-details
          class="mb-4"
        >
          <template #selection="{ item }">
            <span style="font-size:18px" class="mr-2">{{ item.raw?.flag }}</span>{{ item.raw?.label ?? item.title }}
          </template>
          <template #item="{ props: ip, item }">
            <v-list-item v-bind="ip" :title="item.raw?.label ?? item.title">
              <template #prepend><span style="font-size:18px" class="mr-2">{{ item.raw?.flag }}</span></template>
            </v-list-item>
          </template>
        </v-autocomplete>

        <v-switch v-model="form.audioEnabled" color="primary" density="compact" hide-details class="mb-1"
          label="Dua edhe audio të përkthyer (zë i gjeneruar nga AI)" />

        <!-- Consent notice (spec 11) -->
        <v-sheet rounded="xl" border class="pa-3 mb-4">
          <div class="d-flex ga-2 mb-1">
            <v-icon color="info" size="18">mdi-robot-outline</v-icon>
            <span class="text-caption">
              Ky sesion përdor inteligjencë artificiale për të transkriptuar dhe përkthyer fjalët e mësuesit në kohë reale
              dhe, nëse e aktivizoni, për të gjeneruar audio me zë sintetik. Teksti i përkthyer mund të ketë gabime.
              <span v-if="info?.recordingEnabled"> Audio e mësuesit regjistrohet nga institucioni.</span>
              Nuk regjistrohet zëri juaj.
            </span>
          </div>
          <v-checkbox v-model="form.consent" color="primary" density="compact" hide-details
            label="E kuptoj dhe pranoj përpunimin me AI" />
        </v-sheet>

        <v-alert v-if="errorText" type="error" variant="tonal" density="compact" rounded="xl" class="mb-3">{{ errorText }}</v-alert>

        <v-btn
          color="primary" size="x-large" block :loading="joining" :disabled="!form.consent"
          prepend-icon="mdi-login" rounded="xl" class="mb-4" elevation="3"
          @click="submit"
        >
          Hyr në Sesion
        </v-btn>

      </v-card-text>

      <v-divider />
      <div class="pa-4 text-center">
        <span class="text-caption text-medium-emphasis">
          Jeni mësues?
          <v-btn variant="text" size="small" to="/teacher" color="primary" class="px-1">
            Shko te Dashboard →
          </v-btn>
        </span>
      </div>
    </v-card>

    <!-- Dialog: Sesioni plot -->
    <v-dialog v-model="fullDialog" max-width="360">
      <v-card rounded="xl">
        <v-card-text class="pa-8 text-center">
          <v-icon size="56" color="warning" class="mb-4">mdi-account-group</v-icon>
          <h3 class="text-h6 font-weight-bold mb-2">Sesioni është i plotë</h3>
          <p class="text-body-2 text-medium-emphasis">
            Ky sesion ka arritur numrin maksimal të studentëve.
          </p>
        </v-card-text>
        <v-card-actions class="px-6 pb-6">
          <v-btn block color="warning" variant="flat" rounded="xl" size="large" @click="fullDialog = false">OK</v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>

    <!-- Dialog: Sesion i pagjendur -->
    <v-dialog v-model="errorDialog" max-width="360">
      <v-card rounded="xl">
        <v-card-text class="pa-8 text-center">
          <v-icon size="56" color="error" class="mb-4">mdi-alert-circle-outline</v-icon>
          <h3 class="text-h6 font-weight-bold mb-2">Sesioni ka përfunduar</h3>
          <p class="text-body-2 text-medium-emphasis">
            Sesioni me kodin <strong>{{ form.code }}</strong> ka përfunduar ose ka skaduar, ose kodi është i gabuar. Kontrolloni kodin ose kërkoni mësuesin për një kod të ri.
          </p>
        </v-card-text>
        <v-card-actions class="px-6 pb-6">
          <v-btn block color="primary" variant="flat" rounded="xl" size="large" @click="errorDialog = false">
            Provo Sërish
          </v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>

  </v-sheet>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useSessionStore } from '../../stores/session.js'
import { useParticipantStore } from '../../stores/participant.js'
import { LANGUAGE_META, useConfigStore } from '../../stores/config.js'
import { sessionApi } from '../../services/sessionApi.js'
import { apiErrorMessage } from '../../services/api.js'

const route = useRoute()
const router = useRouter()
const sessionStore = useSessionStore()
const participantStore = useParticipantStore()
const configStore = useConfigStore()

const joining = ref(false)
const errorDialog = ref(false)
const fullDialog = ref(false)
const errorText = ref('')
const info = ref(null)
const form = ref({ code: '', name: '', language: 'SQ', consent: false, audioEnabled: false })

const STATUS_LABELS = { CREATED: 'Ende pa filluar', WAITING: 'Duke pritur mësuesin', ACTIVE: 'Live tani', PAUSED: 'Në pauzë', ENDED: 'Përfunduar', EXPIRED: 'Skaduar', FAILED: 'Gabim' }
function statusLabel(s) { return STATUS_LABELS[s] ?? s }

/** Languages offered by this session (source + targets); all three before the code is known. */
const languageOptions = computed(() => languages.value)
const languages = computed(() => {
  // Students may pick ANY supported language; the session's declared targets just come first.
  const declared = info.value ? [info.value.sourceLanguage, ...(info.value.targetLanguages ?? [])] : []
  const all = configStore.targetLanguages?.length ? configStore.targetLanguages : ['SQ', 'EN', 'IT']
  const codes = [...new Set([...declared, ...all])]
  return codes.map(v => ({ value: v, flag: LANGUAGE_META[v]?.flag ?? '🌐', label: LANGUAGE_META[v]?.label ?? v }))
})

let lookupTimer = null
function onCodeInput(v) {
  form.value.code = (v ?? '').toUpperCase().replace(/\s/g, '')
  info.value = null
  clearTimeout(lookupTimer)
  if (form.value.code.length >= 6) lookupTimer = setTimeout(lookup, 250)
}

async function lookup() {
  try {
    info.value = await sessionApi.joinInfoByCode(form.value.code)
    if (!languages.value.find(l => l.value === form.value.language)) form.value.language = languages.value[0]?.value
    errorText.value = ''
  } catch {
    info.value = null
  }
}

onMounted(async () => {
  configStore.load()
  // Rejoin after a page reload with the same participant/token instead of joining twice
  if (route.params.code) {
    form.value.code = String(route.params.code).toUpperCase()
    await lookup()
    const existing = info.value && participantStore.forSession(info.value.sessionId)
    if (existing && !['ENDED', 'EXPIRED', 'FAILED'].includes(info.value.status)) {
      router.replace(`/student/session/${info.value.sessionId}`)
    }
  }
})

async function submit() {
  errorText.value = ''
  if (!form.value.code || form.value.code.length < 4) { errorText.value = 'Shkruani kodin e sesionit.'; return }
  if (!form.value.consent) { errorText.value = 'Duhet të pranoni njoftimin për AI.'; return }
  joining.value = true
  try {
    const data = info.value?.joinCode === form.value.code ? info.value : await sessionApi.joinInfoByCode(form.value.code)
    info.value = data
    if (['ENDED', 'FAILED', 'EXPIRED'].includes(data.status)) { errorDialog.value = true; return }
    if (data.currentParticipants >= data.maxParticipants) { fullDialog.value = true; return }
    sessionStore.upsertLocal({
      id: data.sessionId, title: data.title, courseId: data.courseId, joinCode: data.joinCode,
      sourceLanguage: data.sourceLanguage, targetLanguages: data.targetLanguages, status: data.status,
      accessMode: data.accessMode, maxParticipants: data.maxParticipants, participantCount: data.currentParticipants,
      studentTranscriptDownloadEnabled: data.studentTranscriptDownloadEnabled,
    })
    const voices = data.voices?.[form.value.language] ?? []
    await participantStore.joinSession(data.sessionId, {
      name: form.value.name,
      language: form.value.language,
      audioEnabled: form.value.audioEnabled,
      voiceCode: voices[0] ?? null,
      consentAccepted: true,
    })
    sessionStorage.setItem('zana.joinInfo', JSON.stringify(data))
    router.push(`/student/session/${data.sessionId}`)
  } catch (e) {
    const status = e?.response?.status
    if (status === 404) errorDialog.value = true
    else if (status === 409) fullDialog.value = true
    else if (status === 401) errorText.value = 'Ky sesion është privat: hyni me llogarinë tuaj të LMS.'
    else errorText.value = apiErrorMessage(e, 'Nuk u arrit të hyni në sesion.')
  } finally {
    joining.value = false
  }
}
</script>
