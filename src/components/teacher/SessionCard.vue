<template>
  <article class="card z-panel" :class="{ 'card--live': running }">
    <header>
      <div class="card__title">
        <h3>{{ session.title }}</h3>
        <p v-if="session.courseName" class="z-soft">{{ session.courseName }}</p>
      </div>
      <v-menu location="bottom end">
        <template #activator="{ props: menu }">
          <v-btn v-bind="menu" icon="mdi-dots-vertical" variant="text" size="small" :aria-label="`Veprime për ${session.title}`" class="mt-n1 mr-n2" />
        </template>
        <v-list rounded="lg">
          <v-list-item v-if="!ended" prepend-icon="mdi-content-copy" title="Kopjo linkun për studentët" @click="copyLink" />
          <v-list-item v-if="!running" prepend-icon="mdi-delete-outline" title="Fshi sesionin" base-color="error" @click="confirmDelete = true" />
        </v-list>
      </v-menu>
    </header>

    <div class="card__langs">
      <LanguageBadge :lang="session.sourceLanguage" />
      <template v-if="targets.length">
        <v-icon size="16" class="z-soft" aria-label="përkthehet në">mdi-arrow-right</v-icon>
        <LanguageBadge v-for="lang in targets.slice(0, 3)" :key="lang" :lang="lang" />
        <span v-if="targets.length > 3" class="z-soft text-caption">+{{ targets.length - 3 }}</span>
      </template>
    </div>

    <p class="card__meta z-soft">
      <template v-if="ended">{{ formatDateTime(session.startedAt ?? session.createdAt) }}<template v-if="session.startedAt">, {{ formatMinutes(sessionMinutes(session)) }}</template></template>
      <template v-else>Kodi <span class="z-code">{{ session.joinCode }}</span><template v-if="running">, {{ session.participantCount }} studentë</template></template>
    </p>

    <footer>
      <StatusChip :status="session.status" />
      <v-spacer />
      <v-btn v-if="ended" variant="tonal" color="primary" :to="`/teacher/session/${session.id}/transcript`">Transkripti</v-btn>
      <v-btn v-else variant="flat" color="primary" :to="`/teacher/session/${session.id}`">{{ running ? 'Kthehu te leksioni' : 'Hap sesionin' }}</v-btn>
    </footer>

    <v-dialog v-model="confirmDelete" max-width="380">
      <v-card rounded="xl">
        <v-card-title class="pt-5 px-6">Të fshihet sesioni?</v-card-title>
        <v-card-text class="px-6">Transkripti, përkthimet dhe regjistrimi i “{{ session.title }}” do të fshihen përgjithmonë.</v-card-text>
        <v-card-actions class="px-6 pb-5">
          <v-spacer />
          <v-btn variant="text" @click="confirmDelete = false">Anulo</v-btn>
          <v-btn color="error" variant="flat" :loading="deleting" @click="remove">Fshi</v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>
    <v-snackbar v-model="notice.show" timeout="4000">{{ notice.text }}</v-snackbar>
  </article>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useSessionStore } from '../../stores/session.js'
import { apiErrorMessage } from '../../services/api.js'
import { formatDateTime, formatMinutes, isEnded, isRunning, joinUrl, sessionMinutes } from '../../data/format.js'
import StatusChip from '../shared/StatusChip.vue'
import LanguageBadge from '../shared/LanguageBadge.vue'

const props = defineProps({ session: { type: Object, required: true } })
const sessionStore = useSessionStore()
const confirmDelete = ref(false)
const deleting = ref(false)
const notice = ref({ show: false, text: '' })

const running = computed(() => isRunning(props.session))
const ended = computed(() => isEnded(props.session))
const targets = computed(() => props.session.targetLanguages ?? [])

async function remove() {
  deleting.value = true
  try {
    await sessionStore.deleteSession(props.session.id)
  } catch (e) {
    notice.value = { show: true, text: apiErrorMessage(e, 'Sesioni nuk u fshi. Provoni përsëri.') }
  } finally {
    deleting.value = false
    confirmDelete.value = false
  }
}

async function copyLink() {
  try {
    await navigator.clipboard.writeText(joinUrl(props.session.joinCode))
    notice.value = { show: true, text: 'Linku u kopjua.' }
  } catch {
    notice.value = { show: true, text: `Kopjimi nuk u lejua. Jepuni studentëve kodin ${props.session.joinCode}.` }
  }
}
</script>

<style scoped>
.card { display: flex; flex-direction: column; gap: 12px; padding: 18px 20px; }
.card--live { border-color: rgb(var(--v-theme-success)); box-shadow: 0 0 0 1px rgb(var(--v-theme-success)); }
.card header, .card footer { display: flex; align-items: flex-start; gap: 8px; }
.card footer { align-items: center; margin-top: auto; padding-top: 4px; }
.card__title { flex: 1; min-width: 0; }
.card h3 { font: 650 1.125rem/1.35 var(--z-body); margin: 0; overflow-wrap: anywhere; }
.card__title p, .card__meta { font-size: .9375rem; }
.card__langs { display: flex; flex-wrap: wrap; align-items: center; gap: 4px 10px; }
.card__meta .z-code { color: var(--z-ink); }
</style>
