<template>
  <v-app :theme="uiStore.darkMode ? 'dark' : 'light'">

    <!-- Faqet fullscreen (ActiveSession, LiveCaptions) nuk kanë sidebar -->
    <template v-if="!isFullscreen">

      <!-- MOBILE TOP BAR -->
      <v-app-bar color="primary" elevation="2" height="58" class="d-lg-none">
        <v-app-bar-nav-icon color="white" @click="mobileDrawer = !mobileDrawer" />
        <v-app-bar-title>
          <div class="d-flex align-center gap-2">
            <v-avatar size="28" rounded="lg" style="background:rgba(255,255,255,0.15)">
              <v-img src="/zana.png" alt="ZANA" cover />
            </v-avatar>
            <span class="font-weight-bold text-white" style="font-size:16px; letter-spacing:1px">ZANA</span>
          </div>
        </v-app-bar-title>
        <template #append>
          <v-btn :icon="uiStore.darkMode ? 'mdi-weather-sunny' : 'mdi-weather-night'"
            variant="text" color="white" size="small" @click="uiStore.toggleDarkMode()" />
        </template>
      </v-app-bar>

      <!-- SIDEBAR -->
      <v-navigation-drawer
        v-model="sidebarOpen"
        :permanent="lgAndUp"
        :temporary="!lgAndUp"
        width="248"
        border="e"
      >
        <!-- Logo -->
        <div class="pa-4 d-flex align-center gap-3" style="min-height:68px">
          <v-avatar size="40" rounded="lg">
            <v-img src="/zana.png" alt="ZANA" cover />
          </v-avatar>
          <div>
            <div class="text-body-1 font-weight-bold" style="letter-spacing:1px">ZANA</div>
            <div class="text-caption text-medium-emphasis">Live Translation</div>
          </div>
          <v-spacer />
          <v-btn :icon="uiStore.darkMode ? 'mdi-weather-sunny' : 'mdi-weather-night'"
            variant="text" size="x-small" @click="uiStore.toggleDarkMode()" />
        </div>

        <v-divider />

        <v-list nav density="comfortable" class="px-2 pt-3">

          <!-- TEACHER -->
          <div class="d-flex align-center gap-1 px-2 mb-2 mt-1">
            <v-icon size="13" color="primary">mdi-human-male-board</v-icon>
            <span class="text-caption font-weight-bold text-medium-emphasis" style="letter-spacing:0.8px">MËSUES</span>
          </div>
          <v-list-item v-for="item in teacherNav" :key="item.to"
            :to="item.to" :prepend-icon="item.icon" :title="item.label"
            rounded="xl" color="primary" class="mb-1" />

          <v-divider class="my-3" />

          <!-- STUDENT -->
          <div class="d-flex align-center gap-1 px-2 mb-2">
            <v-icon size="13" color="teal">mdi-school</v-icon>
            <span class="text-caption font-weight-bold text-medium-emphasis" style="letter-spacing:0.8px">STUDENT</span>
          </div>
          <v-list-item v-for="item in studentNav" :key="item.to"
            :to="item.to" :prepend-icon="item.icon" :title="item.label"
            rounded="xl" color="teal" class="mb-1" />

          <v-divider class="my-3" />

          <!-- ADMIN -->
          <div class="d-flex align-center gap-1 px-2 mb-2">
            <v-icon size="13" color="deep-orange">mdi-shield-account</v-icon>
            <span class="text-caption font-weight-bold text-medium-emphasis" style="letter-spacing:0.8px">ADMIN</span>
          </div>
          <v-list-item v-for="item in adminNav" :key="item.to"
            :to="item.to" :prepend-icon="item.icon" :title="item.label"
            rounded="xl" color="deep-orange" class="mb-1" />

        </v-list>

        <!-- Footer: LMS identity (dev mode until Keycloak SSO is connected) -->
        <template #append>
          <v-divider />
          <div class="pa-3">
            <v-sheet rounded="xl" color="primary" class="pa-3 d-flex align-center gap-2 cursor-pointer"
              role="button" tabindex="0" aria-label="Ndrysho përdoruesin"
              @click="identityDialog = true" @keydown.enter="identityDialog = true">
              <v-icon color="white" size="16">mdi-account-circle</v-icon>
              <div class="text-truncate">
                <div class="text-caption font-weight-bold text-white text-truncate">{{ identity.user }}</div>
                <div class="text-white" style="font-size:10px; opacity:.8">{{ identity.roles.join(', ') }}</div>
              </div>
              <v-spacer />
              <v-icon color="white" size="14">mdi-pencil</v-icon>
            </v-sheet>
          </div>
        </template>
      </v-navigation-drawer>
    </template>

    <v-dialog v-model="identityDialog" max-width="400">
      <v-card rounded="xl">
        <v-card-title class="pt-5 px-6">Përdoruesi i LMS</v-card-title>
        <v-card-text class="px-6">
          <p class="text-caption text-medium-emphasis mb-3">
            Pa SSO (Keycloak), backend-i e identifikon mësuesin/adminin me këtë ID. Sesionet i përkasin këtij përdoruesi.
          </p>
          <v-text-field v-model="identityForm.user" label="ID e përdoruesit" />
          <v-select v-model="identityForm.roles" :items="['teacher', 'admin']" multiple chips label="Rolet" />
        </v-card-text>
        <v-card-actions class="px-6 pb-5"><v-spacer />
          <v-btn variant="text" @click="identityDialog = false">Anulo</v-btn>
          <v-btn color="primary" variant="flat" @click="saveIdentity">Ruaj</v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>

    <!-- MAIN CONTENT -->
    <v-main>
      <router-view v-slot="{ Component }">
        <v-fade-transition mode="out-in">
          <component :is="Component" />
        </v-fade-transition>
      </router-view>
    </v-main>

  </v-app>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRoute } from 'vue-router'
import { useDisplay } from 'vuetify'
import { useUiStore } from './stores/ui.js'
import { staffIdentity, setStaffIdentity } from './services/identity.js'

const uiStore = useUiStore()
const identity = ref(staffIdentity())
const identityDialog = ref(false)
const identityForm = ref({ ...identity.value })
function saveIdentity() {
  const roles = identityForm.value.roles.length ? identityForm.value.roles : ['teacher']
  setStaffIdentity({ user: identityForm.value.user.trim() || 'teacher-demo', roles })
  identity.value = staffIdentity()
  identityDialog.value = false
  window.location.reload()
}
const route = useRoute()
const { lgAndUp } = useDisplay()

const mobileDrawer = ref(false)
const sidebarOpen = computed({
  get: () => lgAndUp.value ? true : mobileDrawer.value,
  set: (v) => { if (!lgAndUp.value) mobileDrawer.value = v },
})

const isFullscreen = computed(() => !!route.meta.fullscreen)

const teacherNav = [
  { to: '/teacher', icon: 'mdi-view-dashboard-outline', label: 'Dashboard' },
]
const studentNav = [
  { to: '/student/join', icon: 'mdi-login-variant', label: 'Hyr në Sesion' },
]
const adminNav = [
  { to: '/admin', icon: 'mdi-chart-line', label: 'Përmbledhje' },
  { to: '/admin/stats', icon: 'mdi-chart-bar', label: 'Statistika' },
  { to: '/admin/providers', icon: 'mdi-server-network', label: 'Providers' },
  { to: '/admin/settings', icon: 'mdi-tune', label: 'Cilësimet' },
  { to: '/admin/workspaces', icon: 'mdi-domain', label: 'Kurse' },
]
</script>
