<template>
  <div class="z-page">
    <PageHeader title="Sesionet" :subtitle="auth.isSuperadmin ? 'Leksionet e të gjitha institucioneve.' : 'Leksionet e mësuesve tuaj.'">
      <v-btn icon="mdi-refresh" variant="text" aria-label="Rifresko" :loading="loading" @click="load" />
    </PageHeader>
    <v-alert v-if="error" type="error" variant="tonal" class="mb-4">{{ error }}</v-alert>

    <section class="z-panel">
      <div class="z-panel__head">
        <v-btn-toggle v-model="filter" mandatory color="primary" variant="outlined" density="comfortable" rounded="pill" divided>
          <v-btn value="all">Të gjitha</v-btn>
          <v-btn value="running">Live</v-btn>
          <v-btn value="ended">Të mbaruara</v-btn>
        </v-btn-toggle>
        <v-spacer class="d-none d-sm-block" />
        <v-select v-if="teachers.length > 1" v-model="teacherId" :items="teacherItems" label="Mësuesi" density="compact" hide-details clearable class="pick" />
      </div>
      <v-progress-linear v-if="loading" indeterminate color="primary" />
      <SessionTable v-if="visible.length" :sessions="visible.slice(0, limit)" :teachers="teachers" />
      <EmptyState v-else-if="!loading && !error" title="Asnjë sesion këtu"
        :text="sessions.length ? 'Ndryshoni filtrin për të parë sesionet e tjera.' : 'Sesionet shfaqen këtu sapo një mësues të krijojë të parin.'" />
      <div v-if="visible.length > limit" class="pa-4 text-center"><v-btn variant="text" color="primary" @click="limit += 50">Shfaq më shumë</v-btn></div>
    </section>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import EmptyState from '../../components/shared/EmptyState.vue'
import SessionTable from '../../components/admin/SessionTable.vue'
import { useAuthStore } from '../../stores/auth.js'
import { sessionApi } from '../../services/sessionApi.js'
import { usersApi } from '../../services/accountApi.js'
import { apiErrorMessage } from '../../services/api.js'
import { isRunning, isEnded } from '../../data/format.js'

const auth = useAuthStore()
const sessions = ref([])
const teachers = ref([])
const filter = ref('all')
const teacherId = ref(null)
const limit = ref(50)
const loading = ref(false)
const error = ref('')

const teacherItems = computed(() => teachers.value.map(t => ({ title: t.fullName, value: t.id })))
const visible = computed(() => sessions.value.filter(s =>
  (filter.value === 'all' || (filter.value === 'running' ? isRunning(s) : isEnded(s)))
  && (!teacherId.value || s.teacherId === teacherId.value)))

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [list, users] = await Promise.all([sessionApi.list(), usersApi.list()])
    sessions.value = list
    teachers.value = users.filter(u => u.role === 'TEACHER')
  } catch (e) {
    error.value = apiErrorMessage(e, 'Sesionet nuk u ngarkuan.')
  } finally {
    loading.value = false
  }
}
onMounted(load)
</script>

<style scoped>
.pick { max-width: 260px; }
@media (max-width: 600px) { .pick { max-width: none; flex: 1 1 100%; } }
</style>
