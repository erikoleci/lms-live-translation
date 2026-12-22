<template>
  <v-app :theme="uiStore.darkMode ? 'dark' : 'light'">
    <template v-if="showMenu">
      <!-- Desktop menu; on phones it opens from "Më shumë" -->
      <v-navigation-drawer v-model="drawer" :permanent="lgAndUp" :temporary="!lgAndUp" width="264" border="e" color="surface">
        <router-link :to="auth.homePath" class="brand">
          <img src="/zana.png" alt="" width="36" height="36" />
          <span>ZANA</span>
        </router-link>

        <v-list nav class="px-3" aria-label="Menyja">
          <v-list-item v-for="item in nav" :key="item.to" :to="item.to" :exact="item.exact"
            :prepend-icon="item.icon" :title="item.label" rounded="lg" color="primary" />
        </v-list>

        <template #append>
          <div class="account">
            <div class="account__name text-truncate">{{ auth.user.fullName }}</div>
            <div class="account__meta text-truncate">{{ ROLE_LABEL[auth.role] }}<template v-if="auth.user.institution">, {{ auth.user.institution }}</template></div>
            <v-list nav density="compact" class="pa-0 mt-2" bg-color="transparent">
              <v-list-item :prepend-icon="uiStore.darkMode ? 'mdi-weather-sunny' : 'mdi-weather-night'"
                :title="uiStore.darkMode ? 'Pamje e çelët' : 'Pamje e errët'" rounded="lg" @click="uiStore.toggleDarkMode()" />
              <v-list-item prepend-icon="mdi-lock-outline" title="Ndrysho fjalëkalimin" rounded="lg" to="/password" />
              <v-list-item prepend-icon="mdi-logout" title="Dil" rounded="lg" @click="signOut" />
            </v-list>
          </div>
        </template>
      </v-navigation-drawer>

      <v-app-bar v-if="!lgAndUp" flat border="b" height="56" color="surface">
        <router-link :to="auth.homePath" class="brand brand--bar">
          <img src="/zana.png" alt="" width="30" height="30" /><span>ZANA</span>
        </router-link>
        <v-spacer />
        <span class="z-soft text-caption text-truncate mr-4">{{ auth.user.institution || ROLE_LABEL[auth.role] }}</span>
      </v-app-bar>

      <nav v-if="!lgAndUp" class="tabbar" aria-label="Menyja kryesore">
        <router-link v-for="item in tabs" :key="item.to" :to="item.to" class="tabbar__item"
          :class="{ 'tabbar__item--on': item.exact ? route.path === item.to : route.path.startsWith(item.to) }">
          <v-icon size="24">{{ item.icon }}</v-icon><span>{{ item.short ?? item.label }}</span>
        </router-link>
        <button type="button" class="tabbar__item" :aria-expanded="drawer" @click="drawer = !drawer">
          <v-icon size="24">mdi-menu</v-icon><span>Më shumë</span>
        </button>
      </nav>
    </template>

    <v-main>
      <router-view />
    </v-main>

    <v-snackbar v-model="signedOutNotice" timeout="6000" location="top">Hyrja juaj nuk vlen më. Hyni përsëri.</v-snackbar>
  </v-app>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useDisplay } from 'vuetify'
import { useUiStore } from './stores/ui.js'
import { useAuthStore, ROLE_LABEL } from './stores/auth.js'
import { whenSignedOut } from './services/api.js'

const uiStore = useUiStore()
const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const { lgAndUp } = useDisplay()

const drawer = ref(lgAndUp.value)
const signedOutNotice = ref(false)
watch([lgAndUp, () => route.fullPath], () => { drawer.value = lgAndUp.value })

const showMenu = computed(() => !!auth.user && !!route.meta.roles && !route.meta.bare)

const OVERVIEW = { to: '/admin', icon: 'mdi-view-dashboard-outline', label: 'Përmbledhje', short: 'Kreu', exact: true }
const TEACHERS = { to: '/admin/teachers', icon: 'mdi-human-male-board', label: 'Mësuesit' }
const SESSIONS = { to: '/admin/sessions', icon: 'mdi-broadcast', label: 'Sesionet' }
const STATS = { to: '/admin/stats', icon: 'mdi-chart-bar', label: 'Statistikat' }
const NAV = {
  SUPERADMIN: [
    OVERVIEW,
    { to: '/admin/admins', icon: 'mdi-shield-account-outline', label: 'Adminët' },
    TEACHERS, SESSIONS, STATS,
    { to: '/admin/providers', icon: 'mdi-server-network', label: 'Shërbimet AI' },
    { to: '/admin/settings', icon: 'mdi-tune', label: 'Cilësimet' },
  ],
  ADMIN: [OVERVIEW, TEACHERS, SESSIONS, STATS],
  TEACHER: [{ to: '/teacher', icon: 'mdi-microphone-outline', label: 'Sesionet e mia' }],
}
const nav = computed(() => NAV[auth.role] ?? [])
const tabs = computed(() => nav.value.slice(0, 4))

function signOut() {
  auth.logout()
  router.push('/login')
}

whenSignedOut(() => {
  auth.logout()
  signedOutNotice.value = true
  if (route.meta.roles) router.push({ path: '/login', query: { next: route.fullPath } })
})
router.isReady().then(() => auth.refresh()).catch(() => {})
</script>

<style scoped>
.brand { display: flex; align-items: center; gap: 10px; padding: 20px 20px 16px; color: var(--z-ink); text-decoration: none; font: 750 1.25rem/1 var(--z-display); }
.brand img { border-radius: 9px; }
.brand--bar { padding: 8px 16px; font-size: 1.125rem; }
.account { padding: 14px 12px 12px; border-top: 1px solid var(--z-line); }
.account__name { font-weight: 650; padding: 0 8px; }
.account__meta { color: var(--z-soft); font-size: .8125rem; padding: 0 8px; }

.tabbar { position: fixed; inset: auto 0 0; z-index: 1000; display: flex; background: var(--z-raised); border-top: 1px solid var(--z-line); padding: 6px 6px calc(6px + env(safe-area-inset-bottom)); }
.tabbar__item { flex: 1 1 0; min-width: 0; min-height: 52px; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 2px; border-radius: 12px; color: var(--z-soft); text-decoration: none; font: 600 .75rem/1.3 var(--z-body); border: 0; background: none; }
.tabbar__item span { max-width: 100%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.tabbar__item--on { color: var(--z-blue); }
</style>
