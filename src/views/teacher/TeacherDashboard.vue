<template>
  <div class="z-page">
    <PageHeader title="Sesionet e mia" :subtitle="`Mirë se erdhët, ${auth.user?.fullName}.`">
      <v-btn color="primary" variant="flat" size="large" prepend-icon="mdi-microphone" @click="showCreate = true">Sesion i ri</v-btn>
    </PageHeader>
    <v-alert v-if="loadError" type="error" variant="tonal" class="mb-6">{{ loadError }}
      <template #append><v-btn size="small" variant="text" @click="load">Provo përsëri</v-btn></template>
    </v-alert>

    <StatRow v-if="store.sessions.length" :items="stats" />

    <section v-if="open.length" class="mb-8">
      <h2 class="heading">{{ running.length ? 'Në zhvillim dhe gati' : 'Gati për të nisur' }}</h2>
      <div class="grid"><SessionCard v-for="s in open" :key="s.id" :session="s" /></div>
    </section>

    <section v-if="ended.length">
      <h2 class="heading">Të mbaruara</h2>
      <div class="grid"><SessionCard v-for="s in ended.slice(0, limit)" :key="s.id" :session="s" /></div>
      <div v-if="ended.length > limit" class="text-center mt-5"><v-btn variant="text" color="primary" @click="limit += 12">Shfaq më shumë</v-btn></div>
    </section>

    <div v-if="loaded && !store.sessions.length" class="z-panel">
      <EmptyState title="Nisni leksionin e parë"
        text="Krijoni një sesion, tregojuni studentëve kodin QR dhe filloni të flisni. Titrat e përkthyera dalin në telefonat e tyre.">
        <v-btn color="primary" variant="flat" size="large" prepend-icon="mdi-microphone" @click="showCreate = true">Sesion i ri</v-btn>
      </EmptyState>
    </div>
    <v-progress-linear v-else-if="!loaded && !loadError" indeterminate color="primary" />

    <CreateSessionModal v-model="showCreate" @created="(id) => router.push(`/teacher/session/${id}`)" />
  </div>
</template>

<script setup>
import { computed, ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import PageHeader from '../../components/shared/PageHeader.vue'
import StatRow from '../../components/shared/StatRow.vue'
import EmptyState from '../../components/shared/EmptyState.vue'
import SessionCard from '../../components/teacher/SessionCard.vue'
import CreateSessionModal from '../../components/teacher/CreateSessionModal.vue'
import { useAuthStore } from '../../stores/auth.js'
import { useSessionStore } from '../../stores/session.js'
import { apiErrorMessage } from '../../services/api.js'
import { formatMinutes, isEnded, isRunning, isWaiting, sessionMinutes } from '../../data/format.js'

const auth = useAuthStore()
const store = useSessionStore()
const router = useRouter()
const showCreate = ref(false)
const loaded = ref(false)
const loadError = ref('')
const limit = ref(12)

const running = computed(() => store.sessions.filter(isRunning))
const open = computed(() => [...running.value, ...store.sessions.filter(isWaiting)])
const ended = computed(() => store.sessions.filter(isEnded))
const stats = computed(() => [
  { label: 'Sesione gjithsej', value: store.sessions.length },
  { label: 'Live tani', value: running.value.length, live: running.value.length > 0 },
  { label: 'Kohë live', value: formatMinutes(store.sessions.reduce((sum, s) => sum + sessionMinutes(s), 0)) },
])

async function load() {
  loadError.value = ''
  try {
    await store.fetchSessions()
    loaded.value = true
  } catch (e) {
    loadError.value = apiErrorMessage(e, 'Sesionet nuk u ngarkuan.')
  }
}
onMounted(load)
</script>

<style scoped>
.heading { font: 650 1.1875rem/1.3 var(--z-display); margin: 0 0 12px; }
.grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(min(100%, 330px), 1fr)); gap: 16px; }
</style>
