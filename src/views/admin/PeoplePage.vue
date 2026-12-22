<template>
  <div class="z-page">
    <PageHeader :title="isAdminRole ? 'Administratorët' : 'Mësuesit'" :subtitle="subtitle">
      <v-btn v-if="canCreate" color="primary" variant="flat" size="large" prepend-icon="mdi-plus" @click="openForm(null)">
        {{ isAdminRole ? 'Shto admin' : 'Shto mësues' }}
      </v-btn>
    </PageHeader>

    <v-alert v-if="error" type="error" variant="tonal" class="mb-4">{{ error }}
      <template #append><v-btn size="small" variant="text" @click="load">Provo përsëri</v-btn></template>
    </v-alert>

    <section class="z-panel">
      <div v-if="people.length > 5" class="z-panel__head">
        <v-text-field v-model="search" placeholder="Kërko emër, email ose institucion" aria-label="Kërko" prepend-inner-icon="mdi-magnify"
          density="compact" hide-details clearable style="max-width:380px" />
      </div>
      <v-progress-linear v-if="loading" indeterminate color="primary" />

      <ul v-if="shown.length" class="people" :class="{ 'people--short': !auth.isSuperadmin }">
        <li v-for="p in shown" :key="p.id" :class="{ 'people--off': !p.active }">
          <div class="people__who">
            <strong>{{ p.fullName }}</strong>
            <span class="z-soft">{{ p.email }}</span>
          </div>
          <div v-if="auth.isSuperadmin" class="people__org">
            <span>{{ p.institution || '–' }}</span>
            <span v-if="!isAdminRole && auth.isSuperadmin" class="z-soft">Admin: {{ p.adminName }}</span>
          </div>
          <div class="people__use">
            <span v-if="isAdminRole">{{ p.teacherCount }} mësues</span>
            <span>{{ p.sessionCount }} sesione, {{ formatMinutes(p.totalMinutes) }}</span>
          </div>
          <div class="people__state">
            <span :class="['state', `state--${state(p).kind}`]">{{ state(p).label }}</span>
          </div>
          <v-menu location="bottom end">
            <template #activator="{ props: menu }">
              <v-btn v-bind="menu" icon="mdi-dots-vertical" variant="text" class="people__menu" :aria-label="`Veprime për ${p.fullName}`" />
            </template>
            <v-list rounded="lg" min-width="230">
              <v-list-item prepend-icon="mdi-pencil-outline" title="Ndrysho të dhënat" @click="openForm(p)" />
              <v-list-item prepend-icon="mdi-lock-reset" title="Fjalëkalim i ri" @click="ask('reset', p)" />
              <v-list-item v-if="p.active" prepend-icon="mdi-account-off-outline" title="Çaktivizo" @click="ask('disable', p)" />
              <v-list-item v-else prepend-icon="mdi-account-check-outline" title="Aktivizo" @click="run('enable', p)" />
              <v-list-item prepend-icon="mdi-delete-outline" title="Fshi" base-color="error" @click="ask('remove', p)" />
            </v-list>
          </v-menu>
        </li>
      </ul>
      <EmptyState v-else-if="!loading && !error" :title="search ? 'Asnjë përputhje' : emptyTitle" :text="search ? 'Provoni një emër ose email tjetër.' : emptyText">
        <v-btn v-if="!search && canCreate" color="primary" variant="flat" prepend-icon="mdi-plus" @click="openForm(null)">{{ isAdminRole ? 'Shto admin' : 'Shto mësues' }}</v-btn>
      </EmptyState>
    </section>

    <UserFormDialog v-model="formOpen" :role="role" :user="editing" @created="onCreated" @updated="replace" />
    <CredentialsDialog v-model="credentialsOpen" :credentials="credentials" />

    <v-dialog :model-value="!!question" max-width="430" @update:model-value="question = null">
      <v-card v-if="question" class="pa-2">
        <v-card-title class="text-h6 font-weight-bold" style="white-space:normal">{{ QUESTIONS[question.action].title(question.person) }}</v-card-title>
        <v-card-text>
          {{ QUESTIONS[question.action].text(question.person) }}
          <v-alert v-if="actionError" type="error" variant="tonal" density="compact" class="mt-4">{{ actionError }}</v-alert>
        </v-card-text>
        <v-card-actions class="px-6 pb-4"><v-spacer />
          <v-btn variant="text" @click="question = null">Anulo</v-btn>
          <v-btn :color="question.action === 'reset' ? 'primary' : 'error'" variant="flat" class="px-5" :loading="working"
            @click="run(question.action, question.person)">{{ QUESTIONS[question.action].button }}</v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>
    <v-snackbar v-model="notice.show" timeout="4000">{{ notice.text }}</v-snackbar>
  </div>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import PageHeader from '../../components/shared/PageHeader.vue'
import EmptyState from '../../components/shared/EmptyState.vue'
import UserFormDialog from '../../components/admin/UserFormDialog.vue'
import CredentialsDialog from '../../components/admin/CredentialsDialog.vue'
import { useAuthStore } from '../../stores/auth.js'
import { usersApi } from '../../services/accountApi.js'
import { apiErrorMessage } from '../../services/api.js'
import { formatDateTime, formatMinutes } from '../../data/format.js'

/** One screen for both lists: role = ADMIN (superadmin only) or TEACHER. */
const props = defineProps({ role: { type: String, required: true } })
const auth = useAuthStore()

const users = ref([])
const loading = ref(false)
const error = ref('')
const search = ref('')
const formOpen = ref(false)
const editing = ref(null)
const credentials = ref(null)
const credentialsOpen = ref(false)
const question = ref(null)
const working = ref(false)
const actionError = ref('')
const notice = ref({ show: false, text: '' })

const isAdminRole = computed(() => props.role === 'ADMIN')
/** Teachers always belong to an admin, so only an admin adds them. */
const canCreate = computed(() => isAdminRole.value || auth.role === 'ADMIN')
const people = computed(() => users.value.filter(u => u.role === props.role))
const shown = computed(() => {
  const q = (search.value ?? '').trim().toLowerCase()
  return q ? people.value.filter(p => [p.fullName, p.email, p.institution, p.adminName].join(' ').toLowerCase().includes(q)) : people.value
})
const subtitle = computed(() => isAdminRole.value
  ? 'Çdo admin menaxhon mësuesit e institucionit të vet.'
  : auth.isSuperadmin ? 'Mësuesit e të gjitha institucioneve. Shtohen nga admini i tyre.' : 'Mësuesit që mund të hapin sesione live.')
const emptyTitle = computed(() => isAdminRole.value ? 'Ende asnjë admin' : 'Ende asnjë mësues')
const emptyText = computed(() => isAdminRole.value
  ? 'Shtoni adminin e parë. Ai do të krijojë vetë llogaritë e mësuesve.'
  : canCreate.value ? 'Shtoni mësuesin e parë që të nisë leksionet live.' : 'Mësuesit shfaqen këtu sapo t\'i shtojë një admin.')

function state(p) {
  if (!p.active) return { kind: 'off', label: 'Çaktivizuar' }
  if (!p.lastLoginAt) return { kind: 'new', label: 'Nuk ka hyrë ende' }
  return { kind: 'on', label: `Hyri ${formatDateTime(p.lastLoginAt)}` }
}

const QUESTIONS = {
  reset: {
    title: (p) => `Fjalëkalim i ri për ${p.fullName}?`,
    text: () => 'Fjalëkalimi i tanishëm nuk vlen më dhe llogaria del nga të gjitha pajisjet. Ju merrni një të përkohshëm për ta dërguar.',
    button: 'Krijo fjalëkalimin',
  },
  disable: {
    title: (p) => `Të çaktivizohet ${p.fullName}?`,
    text: (p) => p.role === 'ADMIN'
      ? `Admini dhe ${p.teacherCount} mësuesit e tij nuk do të mund të hyjnë. Të dhënat ruhen dhe mund ta aktivizoni përsëri.`
      : 'Mësuesi nuk do të mund të hyjë. Sesionet ruhen dhe mund ta aktivizoni përsëri.',
    button: 'Çaktivizo',
  },
  remove: {
    title: (p) => `Të fshihet ${p.fullName}?`,
    text: () => 'Llogaria fshihet përgjithmonë. Nëse ka sesione ose mësues, vetëm mund të çaktivizohet.',
    button: 'Fshi',
  },
}

function openForm(person) {
  editing.value = person
  formOpen.value = true
}
function ask(action, person) {
  actionError.value = ''
  question.value = { action, person }
}
function replace(user) {
  users.value = users.value.map(u => (u.id === user.id ? user : u))
}
function showCredentials(result) {
  credentials.value = result
  credentialsOpen.value = true
}
function onCreated(result) {
  users.value = [...users.value, result.user].sort((a, b) => a.fullName.localeCompare(b.fullName, 'sq'))
  showCredentials(result)
}
function say(text) { notice.value = { show: true, text } }

async function run(action, person) {
  working.value = true
  actionError.value = ''
  try {
    if (action === 'reset') {
      const result = await usersApi.resetPassword(person.id)
      replace(result.user)
      showCredentials(result)
    } else if (action === 'remove') {
      await usersApi.remove(person.id)
      users.value = users.value.filter(u => u.id !== person.id)
      say(`${person.fullName} u fshi.`)
    } else {
      replace(await usersApi.update(person.id, { active: action === 'enable' }))
      say(action === 'enable' ? `${person.fullName} u aktivizua.` : `${person.fullName} u çaktivizua.`)
    }
    question.value = null
  } catch (e) {
    const text = apiErrorMessage(e, 'Veprimi nuk u krye. Provoni përsëri.')
    if (question.value) actionError.value = text
    else say(text)
  } finally {
    working.value = false
  }
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    users.value = await usersApi.list()
  } catch (e) {
    error.value = apiErrorMessage(e, 'Lista nuk u ngarkua.')
  } finally {
    loading.value = false
  }
}
watch(() => props.role, () => { search.value = ''; load() }, { immediate: true })
</script>

<style scoped>
.people { list-style: none; margin: 0; padding: 0; }
.people li { display: grid; grid-template-columns: minmax(0, 2.2fr) minmax(0, 1.6fr) minmax(0, 1.4fr) minmax(0, 1.3fr) 48px; gap: 16px; align-items: center; padding: 14px 12px 14px 20px; }
.people li + li, .z-panel__head + .people { border-top: 1px solid var(--z-line); }
.people li > div { display: flex; flex-direction: column; min-width: 0; font-size: .9375rem; }
.people li > div > * { overflow: hidden; text-overflow: ellipsis; }
.people__who strong { font-size: 1rem; font-weight: 650; }
.people--off > div:not(.people__state) { opacity: .55; }
.state { font-size: .875rem; }
.state--new { color: rgb(var(--v-theme-warning)); }
.state--off { color: rgb(var(--v-theme-error)); font-weight: 600; }
@media (min-width: 861px) { .people--short li { grid-template-columns: minmax(0, 2fr) minmax(0, 1.4fr) minmax(0, 1.3fr) 48px; } }
@media (max-width: 860px) {
  .people li { grid-template-columns: minmax(0, 1fr) 48px; gap: 4px 8px; padding: 14px 6px 14px 16px; }
  .people li > div { grid-column: 1; }
  .people__menu { grid-column: 2; grid-row: 1 / span 2; }
  .people__org { color: var(--z-soft); }
}
</style>
