<template>
  <div class="z-page">
    <PageHeader :title="auth.isSuperadmin ? 'Përmbledhje' : auth.user?.institution || 'Përmbledhje'" :subtitle="`Mirë se erdhët, ${auth.user?.fullName}.`">
      <v-btn color="primary" variant="flat" size="large" prepend-icon="mdi-plus" :to="peoplePath">{{ auth.isSuperadmin ? 'Shto admin' : 'Shto mësues' }}</v-btn>
    </PageHeader>
    <v-alert v-if="error" type="error" variant="tonal" class="mb-4">{{ error }}</v-alert>

    <StatRow :items="stats" :loading="!usage" />

    <section class="z-panel mb-6">
      <div class="z-panel__head"><h2 class="z-panel__title">Live tani</h2></div>
      <SessionTable v-if="running.length" :sessions="running" :teachers="teachers" />
      <p v-else class="z-soft px-5 pb-5">Asnjë leksion në zhvillim.</p>
    </section>

    <div class="cols">
      <UsageChart :daily="usage?.daily ?? []" title="30 ditët e fundit" />
      <section class="z-panel">
        <div class="z-panel__head">
          <h2 class="z-panel__title">{{ auth.isSuperadmin ? 'Institucionet' : 'Mësuesit më aktivë' }}</h2>
          <v-spacer />
          <v-btn variant="text" size="small" color="primary" :to="peoplePath">Të gjithë</v-btn>
        </div>
        <ul v-if="top.length" class="top">
          <li v-for="p in top" :key="p.id">
            <span class="top__name"><strong>{{ auth.isSuperadmin ? p.institution : p.fullName }}</strong>
              <span v-if="auth.isSuperadmin" class="z-soft">{{ p.fullName }}, {{ p.teacherCount }} mësues</span></span>
            <span class="z-soft">{{ formatMinutes(p.totalMinutes) }}</span>
          </li>
        </ul>
        <p v-else class="z-soft px-5 pb-5">{{ auth.isSuperadmin ? 'Shtoni adminin e parë për të nisur.' : 'Shtoni mësuesin e parë për të nisur.' }}</p>
      </section>
    </div>

    <section v-if="auth.isSuperadmin && missing.length" class="z-panel">
      <div class="z-panel__head">
        <h2 class="z-panel__title">Shërbime AI që mungojnë</h2><v-spacer />
        <v-btn variant="text" size="small" color="primary" to="/admin/providers">Konfiguro</v-btn>
      </div>
      <p class="px-5 pb-5">{{ missing.join(' ') }}</p>
    </section>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import StatRow from '../../components/shared/StatRow.vue'
import UsageChart from '../../components/admin/UsageChart.vue'
import SessionTable from '../../components/admin/SessionTable.vue'
import { useAuthStore } from '../../stores/auth.js'
import { useConfigStore } from '../../stores/config.js'
import { adminApi } from '../../services/providerApi.js'
import { usersApi } from '../../services/accountApi.js'
import { apiErrorMessage } from '../../services/api.js'
import { formatMinutes, isRunning } from '../../data/format.js'

const auth = useAuthStore()
const configStore = useConfigStore()
const usage = ref(null)
const users = ref([])
const live = ref([])
const error = ref('')
let timer = null

const peoplePath = computed(() => (auth.isSuperadmin ? '/admin/admins' : '/admin/teachers'))
const admins = computed(() => users.value.filter(u => u.role === 'ADMIN'))
const teachers = computed(() => users.value.filter(u => u.role === 'TEACHER'))
const running = computed(() => live.value.filter(isRunning))
const top = computed(() => [...(auth.isSuperadmin ? admins.value : teachers.value)].sort((a, b) => b.totalMinutes - a.totalMinutes).slice(0, 6))

const stats = computed(() => [
  { label: 'Live tani', value: running.value.length, live: running.value.length > 0 },
  ...(auth.isSuperadmin ? [{ label: 'Institucione', value: admins.value.length }] : []),
  { label: 'Mësues', value: teachers.value.length },
  { label: 'Sesione, 30 ditë', value: usage.value?.sessions ?? 0 },
  { label: 'Studentë, 30 ditë', value: usage.value?.participants ?? 0 },
  ...(auth.isSuperadmin ? [{ label: 'Kosto, 30 ditë', value: `$${((usage.value?.estimatedCostCents ?? 0) / 100).toFixed(2)}` }] : []),
])

const missing = computed(() => {
  const c = configStore.config
  if (!c) return []
  return [
    !c.serverTranslation && 'Asnjë shërbim përkthimi nuk është aktiv, prandaj studentët shohin vetëm tekstin origjinal.',
    !c.serverStt && 'Pa njohje zëri në server, mësuesit duhet të përdorin Chrome ose Edge.',
    !c.serverTts && 'Pa zë nga serveri, studentët dëgjojnë zërin e pajisjes së tyre.',
  ].filter(Boolean)
})

async function load() {
  try {
    const [u, people, sessions] = await Promise.all([adminApi.usage(30), usersApi.list(), adminApi.liveSessions()])
    usage.value = u
    users.value = people
    live.value = sessions
    error.value = ''
  } catch (e) {
    error.value = apiErrorMessage(e, 'Të dhënat nuk u ngarkuan. Rifreskoni faqen.')
  }
}

onMounted(() => {
  load()
  if (auth.isSuperadmin) configStore.load()
  timer = setInterval(() => adminApi.liveSessions().then(l => { live.value = l }).catch(() => {}), 10000)
})
onUnmounted(() => clearInterval(timer))
</script>

<style scoped>
.cols { display: grid; grid-template-columns: minmax(0, 3fr) minmax(0, 2fr); gap: 24px; margin-bottom: 24px; }
.top { list-style: none; margin: 0; padding: 0 0 8px; }
.top li { display: flex; align-items: center; gap: 12px; padding: 10px 20px; }
.top__name { flex: 1; min-width: 0; display: flex; flex-direction: column; }
.top__name > * { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.top strong { font-weight: 650; }
.top .z-soft { font-size: .875rem; }
@media (max-width: 960px) { .cols { grid-template-columns: minmax(0, 1fr); } }
</style>
