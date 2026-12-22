import { createRouter, createWebHashHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth.js'

const TEACHER = ['TEACHER']
const ADMINS = ['ADMIN', 'SUPERADMIN']
const SUPERADMIN = ['SUPERADMIN']
const ANY_STAFF = [...TEACHER, ...ADMINS]

/** meta.roles: who may open the screen (missing = public). meta.bare: no menu around it. */
const router = createRouter({
  history: createWebHashHistory(),
  scrollBehavior: (to, from, saved) => saved ?? { top: 0 },
  routes: [
    { path: '/', component: () => import('../views/LandingPage.vue'), meta: { title: 'Përkthim live për leksione', bare: true } },
    { path: '/login', component: () => import('../views/account/LoginPage.vue'), meta: { title: 'Hyr', bare: true } },
    { path: '/password', component: () => import('../views/account/PasswordPage.vue'), meta: { title: 'Fjalëkalimi', roles: ANY_STAFF, bare: true } },

    { path: '/teacher', component: () => import('../views/teacher/TeacherDashboard.vue'), meta: { title: 'Sesionet e mia', roles: TEACHER } },
    { path: '/teacher/session/:id', component: () => import('../views/teacher/ActiveSession.vue'), meta: { title: 'Sesioni live', roles: TEACHER, bare: true } },
    { path: '/teacher/session/:id/transcript', component: () => import('../views/teacher/TranscriptExport.vue'), meta: { title: 'Transkripti', roles: ANY_STAFF } },

    { path: '/admin', component: () => import('../views/admin/AdminDashboard.vue'), meta: { title: 'Përmbledhje', roles: ADMINS } },
    { path: '/admin/admins', component: () => import('../views/admin/PeoplePage.vue'), props: { role: 'ADMIN' }, meta: { title: 'Administratorët', roles: SUPERADMIN } },
    { path: '/admin/teachers', component: () => import('../views/admin/PeoplePage.vue'), props: { role: 'TEACHER' }, meta: { title: 'Mësuesit', roles: ADMINS } },
    { path: '/admin/sessions', component: () => import('../views/admin/SessionsPage.vue'), meta: { title: 'Sesionet', roles: ADMINS } },
    { path: '/admin/stats', component: () => import('../views/admin/UsageStats.vue'), meta: { title: 'Statistikat', roles: ADMINS } },
    { path: '/admin/monitor/:id', component: () => import('../views/admin/AdminLiveMonitor.vue'), meta: { title: 'Monitorimi live', roles: ADMINS } },
    { path: '/admin/providers', component: () => import('../views/admin/ProviderConfig.vue'), meta: { title: 'Shërbimet AI', roles: SUPERADMIN } },
    { path: '/admin/settings', component: () => import('../views/admin/AdminSettings.vue'), meta: { title: 'Cilësimet', roles: SUPERADMIN } },

    { path: '/student/join/:code?', component: () => import('../views/student/JoinSession.vue'), meta: { title: 'Hyr në leksion', bare: true } },
    { path: '/student/session/:id', component: () => import('../views/student/LiveCaptions.vue'), meta: { title: 'Titrat live', bare: true } },
    { path: '/join/:code', redirect: to => `/student/join/${to.params.code}` },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})

router.beforeEach((to) => {
  const auth = useAuthStore()
  if (to.path === '/login') return auth.user ? auth.homePath : true
  if (!to.meta.roles) return true
  if (!auth.user) return { path: '/login', query: { next: to.fullPath } }
  if (auth.user.mustChangePassword && to.path !== '/password') return '/password'
  return to.meta.roles.includes(auth.role) || auth.homePath
})

router.afterEach((to) => {
  document.title = `${to.meta.title ?? 'Përkthim live'} | ZANA`
})

export default router
