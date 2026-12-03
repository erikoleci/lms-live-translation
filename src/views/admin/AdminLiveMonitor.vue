<template>
  <v-container fluid class="pa-3 pa-sm-4 pa-md-6">
    <div class="d-flex align-center flex-wrap gap-3 mb-4">
      <v-btn icon="mdi-arrow-left" variant="text" size="small" to="/admin" aria-label="Kthehu" />
      <div class="flex-grow-1">
        <h1 class="text-h6 font-weight-bold">Monitorimi live</h1>
        <p class="text-body-2 text-medium-emphasis">{{ session?.title ?? sessionId }}</p>
      </div>
      <StatusChip v-if="session" :status="session.status" />
      <ConnectionStatus :status="socket.status.value" />
    </div>

    <v-alert v-if="error" type="error" variant="tonal" rounded="xl" class="mb-4">{{ error }}</v-alert>

    <v-row>
      <v-col cols="12" md="4">
        <v-card rounded="xl" border elevation="0" class="mb-4">
          <v-card-text>
            <div class="d-flex justify-space-between mb-1"><span class="text-caption">Mësuesi</span><strong class="text-caption">{{ session?.teacherId }}</strong></div>
            <div class="d-flex justify-space-between mb-1"><span class="text-caption">Studentë të lidhur</span><strong class="text-caption">{{ session?.participantCount ?? 0 }}</strong></div>
            <div class="d-flex justify-space-between mb-1"><span class="text-caption">Segmente</span><strong class="text-caption">{{ counts.segments }}</strong></div>
            <div class="d-flex justify-space-between mb-1"><span class="text-caption">Përkthime</span><strong class="text-caption">{{ counts.translations }}</strong></div>
            <div class="d-flex justify-space-between mb-1"><span class="text-caption">Audio TTS</span><strong class="text-caption">{{ counts.tts }}</strong></div>
            <div class="d-flex justify-space-between"><span class="text-caption">Gabime provider</span><strong class="text-caption" :class="counts.errors ? 'text-error' : ''">{{ counts.errors }}</strong></div>
          </v-card-text>
        </v-card>
        <v-card rounded="xl" border elevation="0">
          <v-card-title class="text-body-2 font-weight-bold">Eventet e fundit</v-card-title>
          <v-list density="compact" class="pa-0" style="max-height:360px; overflow:auto">
            <v-list-item v-for="(e, i) in events" :key="i" class="text-caption">
              <v-chip size="x-small" :color="eventColor(e.event)" variant="tonal" class="mr-2">{{ e.event }}</v-chip>
              <span class="text-medium-emphasis">{{ e.summary }}</span>
            </v-list-item>
          </v-list>
        </v-card>
      </v-col>
      <v-col cols="12" md="8">
        <v-card rounded="xl" border elevation="0">
          <v-card-title class="text-body-2 font-weight-bold">Transkripti live</v-card-title>
          <v-card-text style="max-height:70vh; overflow:auto">
            <div v-for="seg in segments" :key="seg.id" class="mb-3">
              <p class="text-body-2 ma-0"><span class="text-disabled mr-1">#{{ seg.sequenceNo }}</span>{{ seg.originalText }}</p>
              <p v-for="t in seg.translations" :key="t.targetLanguage" class="text-caption text-medium-emphasis font-italic ma-0">
                [{{ t.targetLanguage }}] {{ t.translatedText }}
              </p>
            </div>
            <p v-if="!segments.length" class="text-caption text-disabled">Ende asnjë segment.</p>
          </v-card-text>
        </v-card>
      </v-col>
    </v-row>
  </v-container>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { useSessionStore } from '../../stores/session.js'
import { useWebSocket } from '../../composables/useWebSocket.js'
import { sessionApi } from '../../services/sessionApi.js'
import { wsUrl, apiErrorMessage } from '../../services/api.js'
import StatusChip from '../../components/shared/StatusChip.vue'
import ConnectionStatus from '../../components/shared/ConnectionStatus.vue'

/** Admin monitoring channel (spec 6.2: WS /ws/admin/live-sessions/{sessionId}). */
const route = useRoute()
const sessionId = route.params.id
const store = useSessionStore()
const session = computed(() => store.getSession(sessionId))
const segments = computed(() => store.getTranscript(sessionId))
const events = ref([])
const counts = ref({ segments: 0, translations: 0, tts: 0, errors: 0 })
const error = ref('')

const socket = useWebSocket(async () => {
  const { adminToken } = await sessionApi.wsToken(sessionId)
  return wsUrl(`/ws/admin/live-sessions/${sessionId}?token=${encodeURIComponent(adminToken ?? '')}`)
})

socket.on('*', (event, p) => {
  if (event === 'HEARTBEAT') return
  if (event === 'TRANSCRIPT_FINAL') counts.value.segments++
  if (event === 'TRANSLATION_FINAL') counts.value.translations++
  if (event === 'TTS_AUDIO_CHUNK_READY') counts.value.tts++
  if (event === 'ERROR') counts.value.errors++
  if (event === 'TRANSCRIPT_PARTIAL' || event === 'TRANSLATION_PARTIAL') return
  events.value.unshift({ event, summary: summarize(event, p) })
  events.value = events.value.slice(0, 100)
})
socket.on('TRANSCRIPT_PARTIAL', upsertSeg)
socket.on('TRANSCRIPT_FINAL', upsertSeg)
socket.on('TRANSLATION_FINAL', (p) => store.upsertTranslation(sessionId, {
  id: p.translationId, transcriptSegmentId: p.transcriptSegmentId, targetLanguage: p.targetLanguage, translatedText: p.text, isFinal: true,
}))
socket.on('SESSION_STATUS_CHANGED', (p) => store.applyLiveStatus(sessionId, p))
socket.on('PARTICIPANT_JOINED', (p) => store.applyLiveStatus(sessionId, p))
socket.on('PARTICIPANT_LEFT', (p) => store.applyLiveStatus(sessionId, p))

function upsertSeg(p) {
  store.upsertSegment(sessionId, { id: p.segmentId, sequenceNo: p.sequenceNo, sourceLanguage: p.sourceLanguage, originalText: p.text, isFinal: p.isFinal })
}

function summarize(event, p) {
  switch (event) {
    case 'TRANSCRIPT_FINAL': return `#${p.sequenceNo} ${p.text?.slice(0, 60)}`
    case 'TRANSLATION_FINAL': return `#${p.sequenceNo} → ${p.targetLanguage}`
    case 'TTS_AUDIO_CHUNK_READY': return `${p.language} / ${p.voiceCode}`
    case 'PARTICIPANT_JOINED':
    case 'PARTICIPANT_LEFT': return `${p.participantCount} të lidhur`
    case 'SESSION_STATUS_CHANGED': return p.status
    case 'ERROR': return `${p.scope}: ${p.message}`
    default: return ''
  }
}
function eventColor(e) { return e === 'ERROR' ? 'error' : e.startsWith('TRANSCRIPT') ? 'primary' : e.startsWith('TRANSLATION') ? 'purple' : e.startsWith('TTS') ? 'teal' : 'grey' }

onMounted(async () => {
  try {
    await store.fetchSession(sessionId)
    await store.fetchTranscript(sessionId).catch(() => {})
    socket.connect()
  } catch (e) {
    error.value = apiErrorMessage(e, 'Nevojitet roli admin.')
  }
})
</script>
