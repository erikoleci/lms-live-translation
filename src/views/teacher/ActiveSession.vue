<template>
  <v-layout v-if="session">

    <!-- APP BAR -->
    <v-app-bar flat border="b" height="56" density="compact">
      <v-app-bar-nav-icon v-if="smAndDown" @click="sidebarOpen = !sidebarOpen" />
      <v-btn v-else icon="mdi-arrow-left" variant="text" to="/teacher" />

      <v-avatar size="28" rounded="lg" class="ml-1 mr-2">
        <v-img src="/zana.png" alt="ZANA" cover />
      </v-avatar>

      <v-app-bar-title>
        <div class="d-flex align-center ga-2">
          <span class="text-body-1 font-weight-bold text-truncate">{{ session.title }}</span>
          <StatusChip :status="session.status" />
        </div>
        <div class="text-caption text-medium-emphasis d-none d-sm-block">{{ session.courseName }}</div>
      </v-app-bar-title>

      <template #append>
        <div class="d-flex align-center ga-1 pr-1">
          <span class="text-caption d-none d-sm-flex align-center ga-1 mr-1">
            <v-icon size="14" color="primary">mdi-account-group</v-icon>
            <strong>{{ session.participantCount }}</strong>
            <span class="text-disabled">/ {{ session.maxParticipants }}</span>
          </span>
          <v-btn
            v-if="!sessionStore.micActive"
            size="small" rounded="lg" color="success" variant="flat"
            :disabled="isTerminal"
            :loading="micLoading"
            aria-label="Fillo transmetimin live"
            @click="startLive"
          >
            <v-icon size="16" :start="!smAndDown">mdi-microphone</v-icon>
            <span class="d-none d-sm-inline">{{ session.status === 'PAUSED' ? 'Vazhdo' : 'Fillo' }}</span>
          </v-btn>
          <v-btn
            v-else
            size="small" rounded="lg" color="error" variant="tonal"
            aria-label="Mbyll mikrofonin"
            @click="stopMic"
          >
            <v-icon size="16" :start="!smAndDown">mdi-microphone-off</v-icon>
            <span class="d-none d-sm-inline">Mbyll mik.</span>
          </v-btn>
          <ConnectionStatus :status="wsStatus" />
          <v-btn
            size="small" rounded="lg"
            :color="qrFloat ? 'primary' : 'default'"
            :variant="qrFloat ? 'flat' : 'tonal'"
            @click="qrFloat = !qrFloat"
          >
            <v-icon size="16" :start="!smAndDown">mdi-qrcode</v-icon>
            <span class="d-none d-sm-inline">QR</span>
          </v-btn>
          <v-menu>
            <template #activator="{ props: menuProps }">
              <v-btn
                size="small" variant="tonal" rounded="lg"
                :disabled="!segments.length"
                v-bind="menuProps"
              >
                <v-icon size="16" :start="!smAndDown">mdi-download</v-icon>
                <span class="d-none d-sm-inline">Eksporto</span>
                <v-icon size="14" end>mdi-chevron-down</v-icon>
              </v-btn>
            </template>
            <v-list density="compact" rounded="lg">
              <v-list-item prepend-icon="mdi-file-document-outline" title="Eksporto .txt" @click="downloadTranscript('txt')" />
              <v-list-item prepend-icon="mdi-subtitles-outline" title="Eksporto .srt" @click="downloadTranscript('srt')" />
              <v-list-item prepend-icon="mdi-closed-caption-outline" title="Eksporto .vtt" @click="downloadTranscript('vtt')" />
            </v-list>
          </v-menu>
          <v-btn
            :icon="uiStore.darkMode ? 'mdi-weather-sunny' : 'mdi-weather-night'"
            variant="text" size="small"
            :aria-label="uiStore.darkMode ? 'Temë e çelët' : 'Temë e errët'"
            @click="uiStore.toggleDarkMode()"
          />
        </div>
      </template>
    </v-app-bar>

    <!-- SESSION CONTROLS DRAWER -->
    <v-navigation-drawer
      v-model="sidebarOpen"
      :permanent="!smAndDown"
      :temporary="smAndDown"
      width="272"
      border="e"
    >
      <v-container class="pa-3 d-flex flex-column ga-3">

        <!-- MIC -->
        <v-card rounded="xl" border flat>
          <v-card-title class="text-body-2 font-weight-bold px-3 pt-3 pb-1">
            <v-icon start size="16" color="primary">mdi-microphone</v-icon>Mikrofoni
          </v-card-title>
          <v-card-text class="px-3 pb-3">
            <!-- Mic indicator -->
            <div class="d-flex justify-center mb-3">
              <v-progress-circular
                v-if="sessionStore.micActive && !sessionStore.isMuted"
                indeterminate color="success" size="72" width="3"
              >
                <v-icon color="success" size="28">mdi-microphone</v-icon>
              </v-progress-circular>
              <v-avatar
                v-else
                size="72" rounded="circle"
                :color="sessionStore.isMuted ? 'warning-lighten-4' : 'grey-lighten-3'"
              >
                <v-icon size="28" :color="sessionStore.isMuted ? 'warning' : 'grey'">
                  {{ sessionStore.isMuted ? 'mdi-microphone-off' : 'mdi-microphone' }}
                </v-icon>
              </v-avatar>
            </div>

            <p class="text-caption text-center mb-2" :class="micStatusTextClass">{{ micStatusLabel }}</p>

            <!-- Level bar -->
            <v-sheet color="grey-lighten-4" rounded="lg" class="pa-2 d-flex align-center ga-2 mb-3">
              <v-icon size="16" :color="sessionStore.micActive ? 'success' : 'grey'">mdi-microphone</v-icon>
              <v-progress-linear
                :model-value="sessionStore.micActive && !sessionStore.isMuted ? sessionStore.audioLevel : 0"
                :color="sessionStore.audioLevel > 75 ? 'warning' : 'success'"
                rounded height="8" class="flex-grow-1"
              />
              <span class="text-caption text-medium-emphasis" style="min-width:30px">{{ Math.round(sessionStore.audioLevel) }}%</span>
            </v-sheet>

            <!-- Mic buttons -->
            <div class="d-flex ga-2">
              <v-btn
                v-if="!sessionStore.micActive"
                color="success" variant="flat" size="large"
                class="flex-grow-1" prepend-icon="mdi-microphone"
                :disabled="isTerminal"
                :loading="micLoading"
                @click="startLive"
              >{{ session.status === 'PAUSED' ? 'Vazhdo' : 'Fillo' }}</v-btn>
              <template v-else>
                <v-btn
                  :color="sessionStore.isMuted ? 'warning' : 'default'"
                  :variant="sessionStore.isMuted ? 'flat' : 'tonal'"
                  size="large" class="flex-grow-1"
                  :prepend-icon="sessionStore.isMuted ? 'mdi-microphone-off' : 'mdi-microphone'"
                  :aria-pressed="sessionStore.isMuted"
                  @click="toggleMute"
                >{{ sessionStore.isMuted ? 'Aktivizo zërin' : 'Hesht' }}</v-btn>
                <v-btn color="error" variant="tonal" size="large" icon="mdi-microphone-off" aria-label="Mbyll mikrofonin" @click="stopMic" />
              </template>
            </div>
            <div class="d-flex flex-wrap ga-1 mt-2">
              <v-chip size="x-small" variant="tonal" :color="sttMode === 'server' ? 'primary' : 'teal'" prepend-icon="mdi-text-recognition">
                STT: {{ sttMode === 'server' ? 'server' : 'shfletues (falas)' }}
              </v-chip>
              <v-chip v-if="stt.listening.value" size="x-small" variant="tonal" :color="stt.hearing.value ? 'success' : 'grey'" prepend-icon="mdi-ear-hearing">
                {{ stt.hearing.value ? 'Po dëgjon zë' : 'Në pritje të zërit' }}
              </v-chip>
              <v-chip v-if="audio.pipeline.value.recording" size="x-small" variant="tonal" color="error" prepend-icon="mdi-record-rec">Regjistrim</v-chip>
            </div>
            <v-alert v-if="audio.silent.value && isLive && !browserOnlyMode" type="warning" density="compact" variant="tonal" rounded="lg" class="mt-2 text-caption" icon="mdi-volume-off">
              Nuk po dëgjohet zë nga mikrofoni. Kontrolloni mikrofonin ose afrohuni më shumë.
            </v-alert>
            <v-alert v-if="audio.error.value" type="error" density="compact" variant="tonal" rounded="lg" class="mt-2 text-caption">{{ audio.error.value }}</v-alert>
            <v-alert v-if="stt.error.value" type="warning" density="compact" variant="tonal" rounded="lg" class="mt-2 text-caption">{{ stt.error.value }}</v-alert>
            <v-alert v-if="sessionStore.micActive && audioConnection === 'RECONNECTING'" type="info" density="compact" variant="tonal" rounded="lg" class="mt-2 text-caption">
              Lidhja e audios u ndërpre — po rilidhet automatikisht…
            </v-alert>
          </v-card-text>
        </v-card>

        <!-- SESSION CONTROLS -->
        <v-card rounded="xl" border flat>
          <v-card-title class="text-body-2 font-weight-bold px-3 pt-3 pb-1">
            <v-icon start size="16" color="primary">mdi-remote</v-icon>Sesioni
          </v-card-title>
          <v-card-text class="px-3 pb-3">
            <SessionControls
              :status="session.status"
              :mic-active="sessionStore.micActive"
              :muted="sessionStore.isMuted"
              :participant-count="session.participantCount"
              :loading="actionLoading"
              @start="handleStart" @pause="handlePause"
              @resume="handleResume" @end="handleEnd"

            />
          </v-card-text>
        </v-card>

        <!-- INFO -->
        <v-card rounded="xl" border flat>
          <v-card-title class="text-body-2 font-weight-bold px-3 pt-3 pb-1">
            <v-icon start size="16" color="primary">mdi-information-outline</v-icon>Info
          </v-card-title>
          <v-card-text class="px-3 pb-3">
            <v-list density="compact" nav class="pa-0">
              <v-list-item class="px-0">
                <template #prepend><span class="text-caption text-medium-emphasis mr-2" style="min-width:56px">Kursi</span></template>
                <span class="text-caption font-weight-bold">{{ session.courseName || '—' }}</span>
              </v-list-item>
              <v-list-item class="px-0">
                <template #prepend><span class="text-caption text-medium-emphasis mr-2" style="min-width:56px">Studentë</span></template>
                <span class="text-caption font-weight-bold">{{ session.participantCount ?? 0 }} / {{ session.maxParticipants }}</span>
              </v-list-item>
              <v-list-item class="px-0">
                <template #prepend><span class="text-caption text-medium-emphasis mr-2" style="min-width:56px">Burimi</span></template>
                <LanguageBadge :lang="session.sourceLanguage" />
              </v-list-item>
              <v-list-item class="px-0">
                <template #prepend><span class="text-caption text-medium-emphasis mr-2" style="min-width:56px">Përkthime</span></template>
                <div class="d-flex ga-1 flex-wrap">
                  <LanguageBadge v-for="l in session.targetLanguages" :key="l" :lang="l" />
                </div>
              </v-list-item>
              <v-list-item class="px-0">
                <template #prepend><span class="text-caption text-medium-emphasis mr-2" style="min-width:56px">Kohëzgjatja</span></template>
                <span class="text-caption font-weight-bold">{{ duration }}</span>
              </v-list-item>
              <v-list-item class="px-0">
                <template #prepend><span class="text-caption text-medium-emphasis mr-2" style="min-width:56px">Kodi</span></template>
                <v-chip size="small" color="primary" variant="tonal" style="letter-spacing:2px" class="font-weight-bold">{{ session.joinCode }}</v-chip>
              </v-list-item>
            </v-list>
          </v-card-text>
        </v-card>

      </v-container>
    </v-navigation-drawer>

    <!-- MAIN AREA -->
    <v-main class="d-flex flex-column overflow-hidden" style="height:100vh">

      <!-- Live speech bar -->
      <v-sheet
        rounded="0" border="b"
        :color="isLive ? 'success-lighten-5' : undefined"
        class="pa-3 pa-sm-4 flex-shrink-0"
        style="min-height:80px"
      >
        <div class="d-flex align-center ga-2 mb-1">
          <v-badge
            :color="isLive ? 'success' : 'grey'"
            dot inline
          />
          <span class="text-caption font-weight-bold text-uppercase" style="letter-spacing:0.6px">
            {{ isLive ? 'Po flisni…' : 'Fjalimi juaj do të shfaqet këtu' }}
          </span>
          <v-spacer />
          <LanguageBadge :lang="session.sourceLanguage" />
        </div>
        <p class="text-body-1 font-weight-semibold" :class="isLive ? 'text-primary' : 'text-medium-emphasis'">
          {{ liveText || (session.status === 'ACTIVE' ? (sessionStore.micActive ? 'Duke dëgjuar…' : 'Hapni mikrofonin për të filluar transkriptimin…') : 'Shtypni “Fillo” për të nisur sesionin.') }}
        </p>
      </v-sheet>

      <!-- Transcript toolbar -->
      <v-toolbar flat border="b" density="compact" height="44">
        <v-icon size="15" color="primary" class="ml-3">mdi-text-recognition</v-icon>
        <v-toolbar-title class="text-body-2 font-weight-bold ml-2">Transkripti Live</v-toolbar-title>
        <v-chip v-if="session.status === 'ACTIVE'" size="x-small" color="success" variant="tonal" class="ml-1">
          <v-badge dot color="success" inline class="mr-1" />LIVE
        </v-chip>
        <v-spacer />
        <v-select
          v-if="session.targetLanguages?.length"
          v-model="previewLang"
          :items="targetItems"
          density="compact" variant="solo-filled" flat hide-details
          class="mr-2" style="max-width:150px"
          aria-label="Gjuha e përkthimit"
        />
        <span class="d-none d-sm-inline text-caption text-disabled mr-2">{{ segments.length }} segmente</span>
        <v-menu>
          <template #activator="{ props: menuProps }">
            <v-btn icon="mdi-download" size="x-small" variant="text" :disabled="!segments.length" v-bind="menuProps" class="mr-1" />
          </template>
          <v-list density="compact" rounded="lg">
            <v-list-item prepend-icon="mdi-file-document-outline" title="Eksporto .txt" @click="downloadTranscript('txt')" />
            <v-list-item prepend-icon="mdi-subtitles-outline" title="Eksporto .srt" @click="downloadTranscript('srt')" />
          </v-list>
        </v-menu>
      </v-toolbar>

      <!-- Transcript list -->
      <v-sheet class="flex-grow-1 overflow-y-auto pa-4 d-flex flex-column ga-4">
        <div v-if="!segments.length" class="d-flex flex-column align-center justify-center flex-grow-1 opacity-60 py-16">
          <v-icon size="48" color="grey-lighten-2">mdi-text-recognition</v-icon>
          <p class="text-body-2 text-disabled mt-2">Transkripti do të shfaqet këtu sapo të nisë sesioni…</p>
        </div>
        <div class="d-flex align-center ga-2 px-1 text-caption text-disabled">
          <div class="flex-1 d-flex align-center ga-1"><LanguageBadge :lang="session.sourceLanguage" /> origjinali</div>
          <div v-if="session.targetLanguages?.length" class="flex-1 d-flex align-center ga-1"><LanguageBadge :lang="previewLang" /> përkthimi</div>
        </div>
        <v-sheet
          v-for="seg in segments" :key="seg.id"
          rounded="lg"
          :color="seg.isFinal ? undefined : 'orange-lighten-5'"
          class="pa-3"
          :style="`border-left: 3px solid ${seg.isFinal ? '#1565C0' : '#ff9800'}`"
          border
        >
          <div class="d-flex align-center ga-2 mb-2">
            <v-icon size="12" :color="seg.isFinal ? 'success' : 'warning'">{{ seg.isFinal ? 'mdi-check-circle' : 'mdi-loading mdi-spin' }}</v-icon>
            <span class="text-caption text-disabled">#{{ seg.sequenceNo }}</span>
            <span class="text-caption text-disabled">{{ formatTime(seg.startOffsetMs) }}</span>
          </div>
          <div class="d-flex ga-3">
            <p class="flex-1 text-body-2 ma-0">{{ seg.originalText }}</p>
            <template v-if="session.targetLanguages?.length">
              <v-divider vertical />
              <p class="flex-1 text-body-2 font-weight-medium ma-0" :class="translationFor(seg, previewLang) ? '' : 'text-disabled font-italic'">
                {{ translationFor(seg, previewLang) || '…' }}
              </p>
            </template>
          </div>
        </v-sheet>
      </v-sheet>

      <!-- Provider warnings (translation/TTS fallback exhausted) -->
      <div v-if="warnings.length" class="pa-2 d-flex flex-column ga-1" style="border-top:1px solid rgba(0,0,0,.08)">
        <v-alert v-for="w in warnings" :key="w.key" type="warning" variant="tonal" density="compact" rounded="lg" closable class="text-caption"
          @click:close="dismissWarning(w.key)">{{ w.text }}</v-alert>
      </div>
    </v-main>

    <!-- FLOATING QR WINDOW -->
    <v-card
      v-if="qrFloat"
      rounded="xl"
      elevation="8"
      width="256"
      :style="`position:fixed; top:${qrPos.y}px; left:${qrPos.x}px; z-index:500; cursor:move; user-select:none`"
      @mousedown="startDrag"
      @touchstart.prevent="startTouchDrag"
    >
      <v-toolbar flat density="compact" color="primary-lighten-5" border="b" rounded="t-xl">
        <v-icon size="14" color="primary" class="ml-2">mdi-qrcode</v-icon>
        <v-toolbar-title class="text-caption font-weight-bold ml-1">Join — {{ session.joinCode }}</v-toolbar-title>
        <v-btn icon="mdi-minus" size="x-small" variant="text" @click.stop="qrMinimized = !qrMinimized" />
        <v-btn icon="mdi-close" size="x-small" variant="text" @click.stop="qrFloat = false" class="mr-1" />
      </v-toolbar>

      <v-card-text v-if="!qrMinimized" class="d-flex flex-column align-center pa-4 ga-3">
        <v-sheet ref="qrSheetRef" rounded="lg" border class="pa-2 bg-white">
          <qrcode-vue :value="joinUrl" :size="180" level="H" :margin="2" />
        </v-sheet>
        <a :href="joinUrl" target="_blank" rel="noopener" class="text-caption text-truncate" style="max-width:220px">{{ joinUrl }}</a>
        <v-chip color="primary" variant="flat" size="large" class="font-weight-bold" style="letter-spacing:4px;font-size:16px">
          {{ session.joinCode }}
        </v-chip>
        <div class="d-flex ga-2">
          <v-btn size="small" variant="tonal" color="primary" prepend-icon="mdi-content-copy" @click.stop="copyLink">Kopjo</v-btn>
          <v-btn size="small" variant="tonal" color="secondary" prepend-icon="mdi-download" @click.stop="downloadQr">Ruaj</v-btn>
        </div>
      </v-card-text>
    </v-card>

    <!-- Snackbar -->
    <v-snackbar v-model="snack.show" :color="snack.color" timeout="2500" location="bottom">
      <v-icon start>{{ snack.color === 'error' ? 'mdi-alert-circle' : 'mdi-check-circle' }}</v-icon>{{ snack.text }}
    </v-snackbar>

  </v-layout>

  <v-sheet v-else class="d-flex align-center justify-center" style="height:100vh">
    <div class="text-center pa-6">
      <v-progress-circular v-if="loading" indeterminate color="primary" size="48" />
      <template v-else>
        <v-icon size="64" color="grey-lighten-2">mdi-video-off</v-icon>
        <h2 class="text-h6 mt-4">{{ loadError || 'Sesioni nuk u gjet' }}</h2>
        <v-btn to="/teacher" class="mt-4" variant="tonal" rounded="lg">Kthehu te Dashboard</v-btn>
      </template>
    </div>
  </v-sheet>
</template>

<script setup>
import { computed, ref, onMounted, onUnmounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useDisplay } from 'vuetify'
import QrcodeVue from 'qrcode.vue'
import { useSessionStore } from '../../stores/session.js'
import { useUiStore } from '../../stores/ui.js'
import { useConfigStore, LANGUAGE_META } from '../../stores/config.js'
import { useAudio } from '../../composables/useAudio.js'
import { useBrowserStt } from '../../composables/useBrowserStt.js'
import { useLiveEvents } from '../../composables/useLiveEvents.js'
import { sessionApi } from '../../services/sessionApi.js'
import { staffApi, apiErrorMessage, downloadWith } from '../../services/api.js'
import SessionControls from '../../components/teacher/SessionControls.vue'
import StatusChip from '../../components/shared/StatusChip.vue'
import ConnectionStatus from '../../components/shared/ConnectionStatus.vue'
import LanguageBadge from '../../components/shared/LanguageBadge.vue'

const route = useRoute()
const { smAndDown } = useDisplay()
const sessionStore = useSessionStore()
const uiStore = useUiStore()
const configStore = useConfigStore()

const sessionId = route.params.id
const session = computed(() => sessionStore.getSession(sessionId))
const segments = computed(() => sessionStore.getTranscript(sessionId))
const previewLang = ref(null)
const targetItems = computed(() => (session.value?.targetLanguages ?? []).map(l => ({
  value: l, title: `${LANGUAGE_META[l]?.flag ?? ''} ${LANGUAGE_META[l]?.label ?? l}`,
})))
watch(() => session.value?.targetLanguages, (t) => {
  if (t?.length && (!previewLang.value || !t.includes(previewLang.value))) previewLang.value = t[0]
}, { immediate: true })
function translationFor(seg, lang) {
  return seg.translations?.find(t => t.targetLanguage === lang)?.translatedText ?? ''
}
const isTerminal = computed(() => ['ENDED', 'FAILED', 'EXPIRED'].includes(session.value?.status))
const loading = ref(true)
const loadError = ref(null)
const actionLoading = ref(false)
const micLoading = ref(false)
const sidebarOpen = ref(true)
const warnings = ref([])

// Short-lived token for the teacher WebSocket channels (fetched on every (re)connect).
async function teacherToken() {
  return (await sessionApi.wsToken(sessionId)).teacherToken
}

// Live feed (captions, translations, participant count, status) — spec 6.2
const live = useLiveEvents(sessionId, teacherToken, {
  onError: (p) => addWarning(p),
  onEnded: () => stopAll(),
})
const wsStatus = live.status

// Microphone -> teacher-audio WS (server STT and/or recording) — spec 4.2
const audio = useAudio(sessionId, teacherToken)
const audioConnection = audio.connection
// Free STT path: browser speech recognition -> teacher-text WS — used when no server STT is enabled
const stt = useBrowserStt(sessionId, () => session.value?.sourceLanguage, teacherToken)

const browserOnlyMode = computed(() => !needsServerAudio.value)
const sttMode = computed(() => (audio.pipeline.value.serverStt || configStore.serverStt ? 'server' : 'browser'))

const qrFloat = ref(true)
const qrMinimized = ref(false)
const qrPos = ref({ x: Math.max(0, window.innerWidth - 290), y: 80 })
const qrSheetRef = ref(null)
const snack = ref({ show: false, text: '', color: 'success' })

const isLive = computed(() => session.value?.status === 'ACTIVE' && sessionStore.micActive && !sessionStore.isMuted)
const joinUrl = computed(() => `${window.location.origin}${window.location.pathname}#/student/join/${session.value?.joinCode}`)

// ---------- QR window drag ----------
let dragOffset = { x: 0, y: 0 }
function startDrag(e) {
  if (e.target.closest('button') || e.target.closest('.v-btn') || e.target.closest('a')) return
  dragOffset = { x: e.clientX - qrPos.value.x, y: e.clientY - qrPos.value.y }
  window.addEventListener('mousemove', onDrag)
  window.addEventListener('mouseup', endDrag)
}
function onDrag(e) { qrPos.value = { x: e.clientX - dragOffset.x, y: e.clientY - dragOffset.y } }
function endDrag() { window.removeEventListener('mousemove', onDrag); window.removeEventListener('mouseup', endDrag) }
function startTouchDrag(e) {
  const t = e.touches[0]
  dragOffset = { x: t.clientX - qrPos.value.x, y: t.clientY - qrPos.value.y }
  window.addEventListener('touchmove', onTouchDrag, { passive: false })
  window.addEventListener('touchend', endTouchDrag)
}
function onTouchDrag(e) { e.preventDefault(); const t = e.touches[0]; qrPos.value = { x: t.clientX - dragOffset.x, y: t.clientY - dragOffset.y } }
function endTouchDrag() { window.removeEventListener('touchmove', onTouchDrag); window.removeEventListener('touchend', endTouchDrag) }

async function copyLink() {
  try {
    await navigator.clipboard.writeText(joinUrl.value)
    notify('Linku u kopjua!')
  } catch {
    notify('Kopjimi nuk u lejua nga shfletuesi', 'error')
  }
}
function downloadQr() {
  const canvas = qrSheetRef.value?.$el?.querySelector('canvas')
  if (!canvas) return
  const a = document.createElement('a'); a.download = `join-${session.value?.joinCode}.png`; a.href = canvas.toDataURL(); a.click()
}

async function downloadTranscript(format = 'txt') {
  try {
    await downloadWith(staffApi, `/api/sessions/${sessionId}/transcript?format=${format}`, `transcript-${session.value?.joinCode}.${format}`)
    notify(`Transkripti u shkarkua (.${format})`)
  } catch (e) {
    notify(apiErrorMessage(e, 'Eksporti dështoi'), 'error')
  }
}

function formatTime(ms) {
  const s = Math.floor((ms ?? 0) / 1000)
  return `${String(Math.floor(s / 60)).padStart(2, '0')}:${String(s % 60).padStart(2, '0')}`
}

function notify(text, color = 'success') { snack.value = { show: true, text, color } }

function addWarning(p) {
  const key = `${p?.scope}-${p?.targetLanguage ?? p?.language ?? ''}`
  const text = p?.scope === 'TTS'
    ? `Audio i përkthyer nuk është i disponueshëm për ${p.language}; caption-et vazhdojnë.`
    : p?.scope === 'TRANSLATION'
      ? `Përkthimi në ${p.targetLanguage} është përkohësisht i padisponueshëm (provohet provider-i rezervë).`
      : (p?.message ?? 'Gabim në provider')
  if (!warnings.value.find(w => w.key === key)) warnings.value.push({ key, text })
  setTimeout(() => dismissWarning(key), 15000)
}
function dismissWarning(key) { warnings.value = warnings.value.filter(w => w.key !== key) }

const now = ref(Date.now())
let tickInterval = null

const liveText = computed(() => {
  if (!sessionStore.micActive || sessionStore.isMuted) return ''
  const all = segments.value
  return all.length ? all[all.length - 1].originalText ?? '' : ''
})

const duration = computed(() => {
  if (!session.value?.startedAt) return '—'
  const end = session.value.endedAt ? new Date(session.value.endedAt).getTime() : now.value
  const ms = end - new Date(session.value.startedAt).getTime()
  return `${Math.floor(ms / 60000)}m ${Math.floor((ms % 60000) / 1000)}s`
})

const micStatusTextClass = computed(() => !sessionStore.micActive ? 'text-disabled' : sessionStore.isMuted ? 'text-warning' : 'text-success font-weight-bold')
const micStatusLabel = computed(() => !sessionStore.micActive
  ? 'Mikrofoni i mbyllur'
  : sessionStore.isMuted ? 'I heshtur' : session.value?.status === 'PAUSED' ? 'Pauzë — audio nuk përpunohet' : `Live — ${Math.round(sessionStore.audioLevel)}%`)

onMounted(async () => {
  tickInterval = setInterval(() => { now.value = Date.now() }, 1000)
  sessionStore.setActiveSession(sessionId)
  sessionStore.setMuted(false)
  configStore.load()
  try {
    await sessionStore.fetchSession(sessionId)
    await sessionStore.fetchTranscript(sessionId).catch(() => {})
    if (session.value?.status === 'CREATED') await changeState('WAITING')
    live.connect()
  } catch (e) {
    loadError.value = e?.response?.status === 403 ? 'Ky sesion i përket një mësuesi tjetër.' : apiErrorMessage(e, 'Sesioni nuk u gjet')
  } finally {
    loading.value = false
  }
})

onUnmounted(() => {
  clearInterval(tickInterval)
  stopMicHardware()
  live.disconnect()
  sessionStore.setActiveSession(null)
  endDrag()
})

watch(() => session.value?.status, (s) => { if (['ENDED', 'EXPIRED', 'FAILED'].includes(s)) stopAll() })

// Use the browser recognizer only when the backend has no STT provider for this stream.
watch(() => audio.pipeline.value.serverStt, (server) => {
  if (server) stt.stop()
  else if (sessionStore.micActive && session.value?.status === 'ACTIVE' && !sessionStore.isMuted && !stt.listening.value) stt.start()
})

/**
 * The server needs the raw microphone audio only for server-side STT or recording. Otherwise the
 * browser's speech recognizer is the only microphone user: on Android, Chrome gives the mic to a
 * single consumer, so opening it twice made recognition fail ("network"/"audio-capture") and the
 * level meter read 0%.
 */
const needsServerAudio = computed(() => configStore.serverStt || !!session.value?.recordingEnabled)
let browserOnly = false
let levelTimer = null

async function startLive() {
  micLoading.value = true
  try {
    await configStore.load()
    browserOnly = !needsServerAudio.value
    if (browserOnly) {
      if (!stt.supported) {
        stt.start() // sets the explanatory error
        return
      }
    } else {
      const ok = await audio.start()
      if (!ok) return
    }
    if (['CREATED', 'WAITING', 'PAUSED'].includes(session.value?.status)) await changeState('ACTIVE')
    if (session.value?.status === 'ACTIVE' && !configStore.serverStt) stt.start()
    if (browserOnly) {
      sessionStore.setMicActive(true)
      // approximate level meter from the recognizer's sound events
      levelTimer = setInterval(() => {
        sessionStore.setAudioLevel(sessionStore.isMuted ? 0 : stt.hearing.value ? 35 + Math.random() * 40 : 0)
      }, 150)
    }
  } finally {
    micLoading.value = false
  }
}

function stopMicHardware() {
  clearInterval(levelTimer)
  levelTimer = null
  audio.stop()
  stt.stop()
  sessionStore.setMicActive(false)
  sessionStore.setAudioLevel(0)
}

/** Closing the mic does not end the session; use "Përfundo" for that. */
function stopMic() {
  stopMicHardware()
  notify('Mikrofoni u mbyll. Sesioni mbetet i hapur.', 'info')
}

function stopAll() {
  stopMicHardware()
}

function toggleMute() {
  sessionStore.toggleMute()
  if (sessionStore.isMuted) stt.pause()
  else if (session.value?.status === 'ACTIVE' && sttMode.value === 'browser') stt.resume()
}

async function changeState(newState) {
  actionLoading.value = true
  try {
    await sessionStore.changeSessionState(sessionId, newState)
    return true
  } catch (e) {
    notify(apiErrorMessage(e, 'Gjendja e sesionit nuk u ndryshua.'), 'error')
    return false
  } finally {
    actionLoading.value = false
  }
}

async function handleStart() { await startLive() }
async function handlePause() {
  if (await changeState('PAUSED')) stt.pause()
}
async function handleResume() {
  if (!sessionStore.micActive) return startLive()
  if (await changeState('ACTIVE') && sttMode.value === 'browser' && !sessionStore.isMuted) stt.resume()
}
async function handleEnd() {
  stopMicHardware()
  if (await changeState('ENDED')) notify('Sesioni përfundoi. Transkripti u finalizua.')
}
</script>

<style scoped>
.flex-1 { flex: 1 1 0; min-width: 0; }
</style>
