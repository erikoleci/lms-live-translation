<template>
  <v-layout style="height:100vh; overflow:hidden" :class="{ 'zana-high-contrast': uiStore.highContrastMode }">

    <!-- APP BAR -->
    <v-app-bar flat border="b" height="60" density="compact" color="surface">
      <div class="d-flex align-center ga-2 ml-3 overflow-hidden">
        <v-avatar size="32" rounded="lg">
          <v-img src="/zana.png" alt="ZANA" cover />
        </v-avatar>
        <div class="overflow-hidden">
          <div class="text-body-2 font-weight-bold text-truncate">{{ session?.title ?? 'Sesion Live' }}</div>
          <div class="d-flex align-center ga-1">
            <StatusChip v-if="session" :status="session.status" />
            <ConnectionStatus :status="live.status.value" />
          </div>
        </div>
      </div>

      <template #append>
        <div class="d-flex align-center ga-1 pr-2">
          <v-menu>
            <template #activator="{ props: act }">
              <v-btn v-bind="act" size="small" variant="tonal" rounded="lg" class="px-2" aria-label="Zgjidh gjuhën e caption-eve">
                <span style="font-size:16px">{{ LANGUAGE_META[selectedLanguage]?.flag ?? '🌐' }}</span>
                <span class="ml-1 text-caption font-weight-bold">{{ LANGUAGE_META[selectedLanguage]?.short ?? selectedLanguage }}</span>
                <v-icon size="16" class="ml-1">mdi-menu-down</v-icon>
              </v-btn>
            </template>
            <v-list density="compact" max-height="360" class="pa-0">
              <v-text-field v-model="langFilter" density="compact" hide-details variant="solo-filled" flat
                placeholder="Kërko gjuhë…" prepend-inner-icon="mdi-magnify" class="ma-1" style="min-width:220px" autofocus />
              <v-list-item v-for="lang in filteredLanguages" :key="lang" :active="selectedLanguage === lang"
                @click="selectedLanguage = lang; langFilter = ''">
                <template #prepend><span style="font-size:18px" class="mr-2">{{ LANGUAGE_META[lang]?.flag ?? '🌐' }}</span></template>
                <v-list-item-title class="text-body-2">{{ LANGUAGE_META[lang]?.label ?? lang }}</v-list-item-title>
              </v-list-item>
            </v-list>
          </v-menu>

          <v-divider vertical class="mx-1 d-none d-sm-flex" style="height:24px" />

          <v-btn :icon="audioEnabled ? 'mdi-volume-high' : 'mdi-volume-off'" size="small" variant="text"
            :color="audioEnabled ? 'success' : undefined" :aria-pressed="audioEnabled"
            :aria-label="audioEnabled ? 'Çaktivizo audion e përkthyer' : 'Aktivizo audion e përkthyer'"
            @click="toggleAudio" />
          <v-btn icon="mdi-format-font-size-decrease" size="small" variant="text" class="d-none d-sm-flex" aria-label="Zvogëlo tekstin"
            @click="uiStore.setCaptionFontSize(uiStore.captionFontSize - 2)" />
          <v-btn icon="mdi-format-font-size-increase" size="small" variant="text" class="d-none d-sm-flex" aria-label="Zmadho tekstin"
            @click="uiStore.setCaptionFontSize(uiStore.captionFontSize + 2)" />
          <v-btn :icon="uiStore.darkMode ? 'mdi-weather-sunny' : 'mdi-weather-night'" variant="text" size="small"
            :aria-label="uiStore.darkMode ? 'Temë e çelët' : 'Temë e errët'" @click="uiStore.toggleDarkMode()" />
          <v-btn icon="mdi-contrast-circle" variant="text" size="small" class="d-none d-sm-flex"
            :aria-pressed="uiStore.highContrastMode" aria-label="Kontrast i lartë" @click="uiStore.toggleHighContrast()" />
          <v-btn icon="mdi-cog-outline" variant="tonal" size="small" aria-label="Cilësimet" @click="showSettings = !showSettings" />
          <v-btn icon="mdi-exit-to-app" variant="tonal" size="small" color="error" aria-label="Dil nga sesioni" @click="leave" />
        </div>
      </template>
    </v-app-bar>

    <!-- Settings drawer (desktop) -->
    <v-navigation-drawer v-if="!smAndDown" v-model="showSettings" temporary location="right" width="320">
      <v-list-item class="py-4">
        <v-list-item-title class="text-body-1 font-weight-bold">Cilësimet</v-list-item-title>
        <template #append>
          <v-btn icon="mdi-close" size="small" variant="text" aria-label="Mbyll" @click="showSettings = false" />
        </template>
      </v-list-item>
      <v-divider />
      <SettingsPanelContent v-bind="settingsProps" v-on="settingsListeners" />
      <div class="px-4 pb-4">
        <v-btn-toggle v-model="captionMode" mandatory density="comfortable" rounded="lg" color="primary" class="mb-3" aria-label="Lloji i caption-eve">
          <v-btn value="translated" size="small">Të përkthyera</v-btn>
          <v-btn value="original" size="small">Origjinale</v-btn>
        </v-btn-toggle>
        <v-btn v-if="canDownload" block variant="tonal" prepend-icon="mdi-download" rounded="lg" @click="downloadTranscript">Shkarko transkriptin</v-btn>
      </div>
    </v-navigation-drawer>

    <v-main>
      <v-sheet :color="uiStore.darkMode ? '#121212' : '#F5F5F5'" class="d-flex flex-column" style="height:100%; position:relative">

        <!-- AI voice disclosure (spec 4.5 / 11) -->
        <v-sheet v-if="audioEnabled" color="blue-lighten-5" class="d-flex align-center ga-2 px-4 py-1 flex-shrink-0" role="note">
          <v-icon size="18" color="primary">mdi-robot</v-icon>
          <span class="text-caption text-primary flex-grow-1">
            Po dëgjoni audio të gjeneruar nga AI ({{ voiceLabel(selectedVoice) }}) — nuk është zëri i mësuesit.
          </span>
          <v-btn size="x-small" variant="text" color="primary" :icon="tts.paused.value ? 'mdi-play' : 'mdi-pause'"
            :aria-label="tts.paused.value ? 'Luaj audion' : 'Ndalo audion'"
            @click="tts.paused.value ? tts.play() : tts.pause()" />
        </v-sheet>
        <v-alert v-if="notice" type="warning" variant="tonal" density="compact" rounded="0" closable class="flex-shrink-0 text-caption"
          @click:close="notice = ''">{{ notice }}</v-alert>

        <!-- Ended -->
        <div v-if="ended" class="d-flex flex-column align-center justify-center flex-grow-1 ga-3 pa-6 text-center">
          <v-icon size="56" color="grey">mdi-check-circle-outline</v-icon>
          <p class="text-h6 font-weight-bold">Sesioni përfundoi</p>
          <p class="text-body-2 text-medium-emphasis">Faleminderit që ndoqët mësimin.</p>
          <v-btn v-if="canDownload" color="primary" prepend-icon="mdi-download" rounded="xl" @click="downloadTranscript">Shkarko transkriptin</v-btn>
          <v-btn variant="text" @click="leave">Dil</v-btn>
        </div>

        <!-- Unauthorized (token expired / removed) -->
        <div v-else-if="live.status.value === 'UNAUTHORIZED'" class="d-flex flex-column align-center justify-center flex-grow-1 ga-3 pa-6 text-center">
          <v-icon size="56" color="error">mdi-lock-alert</v-icon>
          <p class="text-body-1 font-weight-bold">Leja juaj për këtë sesion ka skaduar.</p>
          <v-btn color="primary" rounded="xl" @click="rejoin">Hyr përsëri</v-btn>
        </div>

        <!-- Waiting -->
        <div v-else-if="!segments.length" class="d-flex flex-column align-center justify-center flex-grow-1 ga-4">
          <v-progress-circular indeterminate color="primary" size="56" width="4" />
          <div class="text-center">
            <p class="text-body-1 font-weight-bold mb-1">
              {{ session?.status === 'PAUSED' ? 'Mësuesi e ka pauzuar sesionin…' : 'Duke pritur mësuesin…' }}
            </p>
            <p class="text-body-2 text-medium-emphasis">Caption-et do të shfaqen këtu automatikisht</p>
          </div>
          <v-chip :color="LANGUAGE_META[selectedLanguage]?.color" variant="flat" prepend-icon="mdi-translate" size="large">
            Duke parë: {{ LANGUAGE_META[selectedLanguage]?.label }}
          </v-chip>
        </div>

        <!-- Captions -->
        <div v-else class="flex-grow-1 overflow-hidden d-flex flex-column justify-end pa-4 pa-sm-6 pa-md-8"
          aria-live="polite" aria-relevant="additions text" role="log" aria-label="Caption-et live">
          <div v-for="seg in visibleSegments" :key="seg.id" class="mb-3">
            <div v-if="!seg.isFinal" class="d-flex align-center ga-1 mb-1" aria-hidden="true">
              <v-progress-circular indeterminate size="10" width="2" color="orange" />
              <span class="text-caption text-orange">Duke transkriptuar…</span>
            </div>
            <v-sheet
              rounded="xl"
              :color="uiStore.darkMode ? '#1E1E1E' : 'white'"
              :style="`border-left: 4px solid ${seg.isFinal ? '#1565C0' : '#FF9800'}; opacity: ${seg.isFinal ? 1 : 0.85}`"
              class="pa-4 pa-sm-5" elevation="2"
            >
              <p class="ma-0 font-weight-medium" :class="uiStore.darkMode ? 'text-white' : ''"
                :style="`font-size: ${uiStore.captionFontSize}px; line-height: 1.6`"
                :lang="captionLang(seg).toLowerCase()">
                {{ displayText(seg) }}
                <span v-if="isPendingTranslation(seg)" class="text-medium-emphasis" title="Përkthimi po vjen">…</span>
              </p>
              <div v-if="showOriginal && captionMode === 'translated' && selectedLanguage !== seg.sourceLanguage"
                class="d-flex align-center ga-1 mt-2 pt-2" style="border-top: 1px solid rgba(0,0,0,0.08)">
                <v-icon size="12" color="grey">mdi-translate</v-icon>
                <span class="text-caption text-medium-emphasis font-italic" :lang="seg.sourceLanguage?.toLowerCase()">{{ seg.originalText }}</span>
              </div>
            </v-sheet>
          </div>
        </div>

        <!-- Footer -->
        <div class="d-flex align-center ga-2 px-4 py-2 flex-shrink-0 flex-wrap" style="border-top: 1px solid rgba(0,0,0,0.08)">
          <v-chip :color="LANGUAGE_META[selectedLanguage]?.color" size="small" variant="tonal">
            <span style="font-size:14px" class="mr-1">{{ LANGUAGE_META[selectedLanguage]?.flag }}</span>
            {{ LANGUAGE_META[selectedLanguage]?.label }}
          </v-chip>
          <v-chip size="small" variant="tonal" @click="captionMode = captionMode === 'translated' ? 'original' : 'translated'">
            {{ captionMode === 'translated' ? 'Të përkthyera' : 'Origjinale' }}
          </v-chip>
          <v-chip v-if="audioEnabled" color="success" size="small" variant="tonal" prepend-icon="mdi-volume-high">Audio ON</v-chip>
          <v-spacer />
          <span class="text-caption text-medium-emphasis">{{ session?.participantCount ?? 0 }} studentë · {{ segments.length }} segmente</span>
        </div>
      </v-sheet>
    </v-main>

    <!-- Mobile settings -->
    <v-bottom-sheet v-if="smAndDown" v-model="showSettings">
      <v-sheet rounded="t-xl" max-height="85vh" class="overflow-y-auto">
        <v-list-item class="py-4">
          <v-list-item-title class="text-body-1 font-weight-bold">Cilësimet</v-list-item-title>
          <template #append>
            <v-btn icon="mdi-close" size="small" variant="text" aria-label="Mbyll" @click="showSettings = false" />
          </template>
        </v-list-item>
        <v-divider />
        <SettingsPanelContent v-bind="settingsProps" v-on="settingsListeners" />
        <div class="px-4 pb-6">
          <v-btn-toggle v-model="captionMode" mandatory density="comfortable" rounded="lg" color="primary" class="mb-3">
            <v-btn value="translated" size="small">Të përkthyera</v-btn>
            <v-btn value="original" size="small">Origjinale</v-btn>
          </v-btn-toggle>
          <div class="d-flex ga-2 mb-3">
            <v-btn variant="tonal" size="small" prepend-icon="mdi-contrast-circle" @click="uiStore.toggleHighContrast()">Kontrast</v-btn>
          </div>
          <v-btn v-if="canDownload" block variant="tonal" prepend-icon="mdi-download" rounded="lg" @click="downloadTranscript">Shkarko transkriptin</v-btn>
        </div>
      </v-sheet>
    </v-bottom-sheet>

    <v-snackbar v-model="snack.show" :color="snack.color" timeout="3000">{{ snack.text }}</v-snackbar>
  </v-layout>
</template>

<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useDisplay } from 'vuetify'
import { useSessionStore } from '../../stores/session.js'
import { useParticipantStore } from '../../stores/participant.js'
import { useUiStore } from '../../stores/ui.js'
import { useConfigStore, LANGUAGE_META, voiceLabel } from '../../stores/config.js'
import { useLiveEvents } from '../../composables/useLiveEvents.js'
import { useBrowserTts } from '../../composables/useBrowserTts.js'
import { useTtsQueue } from '../../composables/useTtsQueue.js'
import { sessionApi } from '../../services/sessionApi.js'
import { publicApi, downloadWith, apiErrorMessage } from '../../services/api.js'
import SettingsPanelContent from '../../components/student/SettingsPanelContent.vue'
import StatusChip from '../../components/shared/StatusChip.vue'
import ConnectionStatus from '../../components/shared/ConnectionStatus.vue'

const route = useRoute()
const router = useRouter()
const { smAndDown } = useDisplay()
const sessionStore = useSessionStore()
const participantStore = useParticipantStore()
const uiStore = useUiStore()
const configStore = useConfigStore()

const sessionId = route.params.id
const participant = computed(() => participantStore.forSession(sessionId))
const session = computed(() => sessionStore.getSession(sessionId))
const segments = computed(() => sessionStore.getTranscript(sessionId))
const visibleSegments = computed(() => segments.value.slice(-4))
const languages = computed(() => {
  // Any supported language; the session's own languages are surfaced first.
  const s = session.value
  const declared = s ? [s.sourceLanguage, ...(s.targetLanguages ?? [])] : []
  const all = configStore.targetLanguages?.length ? configStore.targetLanguages : ['SQ', 'EN', 'IT']
  return [...new Set([...declared, ...all])]
})

const selectedLanguage = ref(participant.value?.targetLanguage ?? 'SQ')
const langFilter = ref('')
const audioEnabled = ref(!!participant.value?.audioEnabled)
const selectedVoice = ref(participant.value?.voiceCode ?? '')
const captionMode = ref('translated')
const showOriginal = ref(false)
const showSettings = ref(false)
const ended = ref(false)
const notice = ref('')
const snack = ref({ show: false, text: '', color: 'success' })
const voices = ref({})

/** Server TTS when the admin enabled a TTS provider, otherwise the device's own speech synthesis. */
const filteredLanguages = computed(() => {
  const q = langFilter.value.trim().toLowerCase()
  if (!q) return languages.value
  return languages.value.filter(l => (LANGUAGE_META[l]?.label ?? l).toLowerCase().includes(q)
    || (LANGUAGE_META[l]?.english ?? '').toLowerCase().includes(q) || l.toLowerCase().includes(q))
})

const useDeviceVoice = computed(() => configStore.config && !configStore.serverTts)
const availableVoices = computed(() => {
  if (useDeviceVoice.value) return [{ code: 'device', name: voiceLabel('device'), icon: 'mdi-cellphone-sound' }]
  return (voices.value[selectedLanguage.value] ?? []).map(code => ({
    code, name: voiceLabel(code), icon: code.includes('-male') ? 'mdi-gender-male' : 'mdi-gender-female',
  }))
})
const canDownload = computed(() => !!session.value?.studentTranscriptDownloadEnabled)

const tts = useTtsQueue(() => participant.value?.joinToken)
const browserTts = useBrowserTts()

const live = useLiveEvents(sessionId, () => participant.value?.joinToken, {
  onTts: (p) => {
    if (!audioEnabled.value || useDeviceVoice.value) return
    if (p.language === selectedLanguage.value && p.voiceCode === selectedVoice.value) tts.enqueue(p)
  },
  onError: (p) => {
    if (p?.scope === 'TTS' && p.language === selectedLanguage.value && p.audioDisabled) {
      // spec 6.3: TTS failure -> disable audio, keep captions
      audioEnabled.value = false
      tts.clear()
      notice.value = 'Audio e përkthyer nuk është e disponueshme tani. Caption-et vazhdojnë.'
    } else if (p?.scope === 'TRANSLATION' && p.targetLanguage === selectedLanguage.value) {
      notice.value = 'Përkthimi po vonon; po shfaqet teksti origjinal.'
      setTimeout(() => { notice.value = '' }, 8000)
    }
  },
  onEnded: () => {
    ended.value = true
    tts.clear()
    browserTts.stop()
    live.disconnect()
  },
})

function displayText(seg) {
  if (captionMode.value === 'original' || selectedLanguage.value === seg.sourceLanguage) return seg.originalText
  const tr = seg.translations?.find(t => t.targetLanguage === selectedLanguage.value)
  return tr?.translatedText ?? seg.originalText
}
function captionLang(seg) {
  if (captionMode.value === 'original') return seg.sourceLanguage ?? 'IT'
  const tr = seg.translations?.find(t => t.targetLanguage === selectedLanguage.value)
  return tr ? selectedLanguage.value : (seg.sourceLanguage ?? 'IT')
}
function isPendingTranslation(seg) {
  return captionMode.value === 'translated' && selectedLanguage.value !== seg.sourceLanguage
    && !seg.translations?.some(t => t.targetLanguage === selectedLanguage.value)
}

// Device voice fallback: speak each final translation once
let lastSpoken = null
watch(segments, (segs) => {
  if (!audioEnabled.value || !useDeviceVoice.value || !segs.length) return
  for (const seg of segs.slice(-3)) {
    const text = selectedLanguage.value === seg.sourceLanguage
      ? (seg.isFinal ? seg.originalText : null)
      : seg.translations?.find(t => t.targetLanguage === selectedLanguage.value && t.isFinal)?.translatedText
    if (!text || (lastSpoken && seg.sequenceNo <= lastSpoken)) continue
    lastSpoken = seg.sequenceNo
    browserTts.speak(text, selectedLanguage.value)
  }
}, { deep: true })

function toggleAudio() {
  audioEnabled.value = !audioEnabled.value
  if (audioEnabled.value) tts.unlock()
}

// Push language/audio/voice changes to the backend (TTS only for requested languages — spec 9)
watch(selectedLanguage, (lang) => {
  const list = voices.value[lang] ?? []
  if (!useDeviceVoice.value && !list.includes(selectedVoice.value)) selectedVoice.value = list[0] ?? ''
  tts.clear()
  browserTts.stop()
  lastSpoken = segments.value.at(-1)?.sequenceNo ?? null
})
watch([selectedLanguage, audioEnabled, selectedVoice], ([lang, audio, voice]) => {
  if (!audio) { tts.clear(); browserTts.stop() }
  if (!participant.value) return
  participantStore.persistPreferences({
    targetLanguage: lang,
    audioEnabled: audio,
    voiceCode: voice && voice !== 'device' ? voice : undefined,
  }).catch((e) => { snack.value = { show: true, text: apiErrorMessage(e), color: 'error' } })
})

const settingsProps = computed(() => ({
  selectedLanguage: selectedLanguage.value,
  showOriginal: showOriginal.value,
  audioEnabled: audioEnabled.value,
  selectedVoice: selectedVoice.value,
  availableVoices: availableVoices.value,
  participantCount: session.value?.participantCount ?? 0,
  captionFontSize: uiStore.captionFontSize,
  languages: languages.value,
}))
const settingsListeners = {
  'update:selectedLanguage': (v) => { selectedLanguage.value = v },
  'update:showOriginal': (v) => { showOriginal.value = v },
  'update:audioEnabled': (v) => { audioEnabled.value = v; if (v) tts.unlock() },
  'update:selectedVoice': (v) => { selectedVoice.value = v },
  'update:captionFontSize': (v) => uiStore.setCaptionFontSize(v),
}

async function downloadTranscript() {
  try {
    await downloadWith(publicApi, `/api/sessions/${sessionId}/transcript?format=txt&language=${selectedLanguage.value}`,
      `transcript-${selectedLanguage.value.toLowerCase()}.txt`, { 'X-Participant-Token': participant.value?.joinToken })
  } catch (e) {
    snack.value = { show: true, text: apiErrorMessage(e, 'Shkarkimi nuk lejohet'), color: 'error' }
  }
}

async function leave() {
  live.disconnect()
  tts.clear()
  browserTts.stop()
  await participantStore.leaveSession()
  sessionStore.clearTranscript(sessionId)
  router.push('/student/join')
}

function rejoin() {
  const code = session.value?.joinCode
  participantStore.forget()
  router.push(code ? `/student/join/${code}` : '/student/join')
}

onMounted(async () => {
  if (!participant.value) {
    router.replace('/student/join')
    return
  }
  configStore.load()
  try {
    const info = await sessionApi.joinInfo(sessionId)
    voices.value = info.voices ?? {}
    sessionStore.upsertLocal({
      id: info.sessionId, title: info.title, courseId: info.courseId, joinCode: info.joinCode,
      sourceLanguage: info.sourceLanguage, targetLanguages: info.targetLanguages, status: info.status,
      accessMode: info.accessMode, maxParticipants: info.maxParticipants, participantCount: info.currentParticipants,
      studentTranscriptDownloadEnabled: info.studentTranscriptDownloadEnabled,
    })
    if (!selectedVoice.value) selectedVoice.value = (voices.value[selectedLanguage.value] ?? [])[0] ?? ''
    if (['ENDED', 'EXPIRED', 'FAILED'].includes(info.status)) {
      ended.value = true
      return
    }
  } catch {
    router.replace('/student/join')
    return
  }
  live.connect()
})
</script>
