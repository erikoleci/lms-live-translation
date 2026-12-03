<template>
  <v-container class="pa-3 pa-sm-4 pa-md-6" max-width="900">
    <div class="d-flex align-center flex-wrap ga-3 mb-4 mb-sm-6">
      <v-btn icon="mdi-arrow-left" variant="text" size="small" to="/teacher" class="mr-1" />
      <div class="flex-grow-1">
        <h1 class="text-h6 font-weight-bold">Transkripti i sesionit</h1>
        <p v-if="session" class="text-body-2 text-medium-emphasis">{{ session.title }}</p>
      </div>
      <div class="d-flex ga-2 flex-wrap d-print-none">
        <v-btn variant="tonal" prepend-icon="mdi-download" rounded="lg" size="small" @click="exportAs('txt')">.txt</v-btn>
        <v-btn variant="tonal" prepend-icon="mdi-subtitles-outline" rounded="lg" size="small" @click="exportAs('srt')">.srt</v-btn>
        <v-btn variant="tonal" prepend-icon="mdi-closed-caption-outline" rounded="lg" size="small" @click="exportAs('vtt')">.vtt</v-btn>
        <v-btn color="primary" variant="flat" prepend-icon="mdi-file-pdf-box" rounded="lg" size="small" @click="exportPdf">PDF</v-btn>
        <v-btn v-if="recording" variant="tonal" color="secondary" prepend-icon="mdi-waveform" rounded="lg" size="small" @click="downloadRecording">Regjistrimi</v-btn>
      </div>
    </div>

    <div v-if="!session" class="text-center py-12">
      <v-icon size="64" color="grey-lighten-2">mdi-file-search</v-icon>
      <p class="text-h6 mt-4 text-medium-emphasis">{{ loadError || 'Sesioni nuk u gjet' }}</p>
    </div>

    <template v-else>
      <v-card rounded="xl" elevation="0" border class="mb-4">
        <v-card-text class="pa-4">
          <v-row>
            <v-col cols="6" sm="3"><p class="text-caption text-medium-emphasis">Statusi</p><StatusChip :status="session.status" /></v-col>
            <v-col cols="6" sm="3"><p class="text-caption text-medium-emphasis">Burimi</p><LanguageBadge :lang="session.sourceLanguage" /></v-col>
            <v-col cols="6" sm="3"><p class="text-caption text-medium-emphasis">Kohëzgjatja</p><p class="text-body-2 font-weight-bold">{{ duration }}</p></v-col>
            <v-col cols="6" sm="3"><p class="text-caption text-medium-emphasis">Segmente</p><p class="text-body-2 font-weight-bold">{{ segments.length }}</p></v-col>
          </v-row>
        </v-card-text>
      </v-card>

      <v-tabs v-model="activeTab" color="primary" class="mb-4">
        <v-tab value="original"><LanguageBadge :lang="session.sourceLanguage" class="mr-2" /> Origjinali</v-tab>
        <v-tab v-for="lang in session.targetLanguages" :key="lang" :value="lang">
          <LanguageBadge :lang="lang" class="mr-2" /> {{ langLabel(lang) }}
        </v-tab>
        <v-tab value="all"><v-icon start>mdi-view-list</v-icon> Të gjitha</v-tab>
      </v-tabs>

      <div class="d-flex flex-column ga-1">
        <v-sheet
          v-for="seg in finalSegments" :key="seg.id"
          rounded="lg" border
          class="pa-3 pa-sm-4"
        >
          <div class="d-flex align-center ga-2 mb-1">
            <span class="text-caption text-disabled font-weight-medium" style="font-family:'Courier New',monospace">{{ formatOffset(seg.startOffsetMs) }}</span>
            <v-chip v-if="seg.confidence" size="x-small" variant="text">{{ Math.round((seg.confidence ?? 0) * 100) }}%</v-chip>
          </div>
          <template v-if="activeTab === 'original' || activeTab === 'all'">
            <p class="text-body-2 font-weight-medium ma-0 mb-1" style="font-size:15px; line-height:1.6">{{ seg.originalText }}</p>
          </template>
          <template v-if="activeTab !== 'original'">
            <div v-for="tr in filteredTranslations(seg)" :key="tr.id">
              <div class="d-flex align-center ga-1 mb-1"><LanguageBadge :lang="tr.targetLanguage" /></div>
              <p class="text-body-2 text-medium-emphasis font-italic ma-0 mb-2" style="font-size:14px">{{ tr.translatedText }}</p>
            </div>
          </template>
        </v-sheet>
      </div>

      <div v-if="!segments.length" class="text-center py-12">
        <v-icon size="48" color="grey-lighten-2">mdi-text-search</v-icon>
        <p class="text-body-2 text-disabled mt-3">Nuk ka segmente të transkriptit (ose janë fshirë sipas politikës së ruajtjes).</p>
      </div>
    </template>

    <v-snackbar v-model="snack.show" :color="snack.color" timeout="3000" location="bottom">{{ snack.text }}</v-snackbar>
  </v-container>
</template>

<script setup>
import { computed, ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { useSessionStore } from '../../stores/session.js'
import { LANGUAGE_META } from '../../stores/config.js'
import { sessionApi } from '../../services/sessionApi.js'
import { staffApi, downloadWith, apiErrorMessage } from '../../services/api.js'
import StatusChip from '../../components/shared/StatusChip.vue'
import LanguageBadge from '../../components/shared/LanguageBadge.vue'

const route = useRoute()
const sessionStore = useSessionStore()
const sessionId = route.params.id
const session = computed(() => sessionStore.getSession(sessionId))
const segments = computed(() => sessionStore.getTranscript(sessionId))
const finalSegments = computed(() => segments.value.filter(s => s.isFinal))
const activeTab = ref('original')
const snack = ref({ show: false, text: '', color: 'success' })
const loadError = ref('')
const recording = ref(null)

onMounted(async () => {
  try {
    await sessionStore.fetchSession(sessionId)
    await sessionStore.fetchTranscript(sessionId)
    if (session.value?.recordingEnabled) recording.value = await sessionApi.recordingMeta(sessionId).catch(() => null)
  } catch (e) {
    loadError.value = apiErrorMessage(e)
  }
})

const duration = computed(() => {
  if (!session.value?.startedAt) return '—'
  const end = session.value.endedAt ? new Date(session.value.endedAt) : new Date()
  const ms = end.getTime() - new Date(session.value.startedAt).getTime()
  return `${Math.floor(ms / 60000)}m ${Math.floor((ms % 60000) / 1000)}s`
})

function langLabel(lang) { return LANGUAGE_META[lang]?.label ?? lang }
function formatOffset(ms) {
  const s = Math.floor((ms ?? 0) / 1000)
  return `${String(Math.floor(s / 60)).padStart(2, '0')}:${String(s % 60).padStart(2, '0')}`
}
function filteredTranslations(seg) {
  if (!seg.translations) return []
  if (activeTab.value === 'all') return seg.translations
  return seg.translations.filter(t => t.targetLanguage === activeTab.value)
}

async function exportAs(format) {
  const language = ['original', 'all'].includes(activeTab.value) ? '' : `&language=${activeTab.value}`
  try {
    await downloadWith(staffApi, `/api/sessions/${sessionId}/transcript?format=${format}${language}`, `transcript.${format}`)
    snack.value = { show: true, text: `Transkripti u eksportua (.${format})`, color: 'success' }
  } catch (e) {
    snack.value = { show: true, text: apiErrorMessage(e), color: 'error' }
  }
}

/** Print-to-PDF of the current view (the browser's "Save as PDF"). */
function exportPdf() { window.print() }

async function downloadRecording() {
  try {
    await downloadWith(staffApi, `/api/sessions/${sessionId}/recording`, 'recording.wav')
  } catch (e) {
    snack.value = { show: true, text: apiErrorMessage(e), color: 'error' }
  }
}
</script>
