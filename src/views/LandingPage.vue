<template>
  <div class="zl" :class="{ 'zl--dark': uiStore.darkMode }">

    <!-- NAV -->
    <header class="zl-nav" :class="{ 'zl-nav--solid': scrolled }">
      <div class="zl-container d-flex align-center">
        <a href="#top" class="d-flex align-center ga-2 text-decoration-none" @click.prevent="scrollTo('top')">
          <img src="/zana.png" alt="" width="34" height="34" class="zl-logo" />
          <span class="zl-brand">ZANA</span>
        </a>
        <nav class="d-none d-md-flex align-center ga-1 ml-8" aria-label="Navigimi kryesor">
          <a v-for="l in navLinks" :key="l.id" :href="`#${l.id}`" class="zl-navlink" @click.prevent="scrollTo(l.id)">{{ l.label }}</a>
        </nav>
        <v-spacer />
        <div class="d-none d-sm-flex align-center ga-2">
          <v-btn variant="text" :color="scrolled ? undefined : 'white'" to="/student/join" prepend-icon="mdi-qrcode-scan">Hyr në sesion</v-btn>
          <v-btn variant="outlined" :color="scrolled ? 'primary' : 'white'" rounded="lg" to="/teacher">Hyr</v-btn>
          <v-btn color="amber-accent-3" variant="flat" rounded="lg" class="text-black font-weight-bold" to="/teacher">Fillo falas</v-btn>
        </div>
        <v-btn class="d-sm-none" icon="mdi-menu" variant="text" :color="scrolled ? undefined : 'white'" aria-label="Menyja" @click="menu = true" />
      </div>
    </header>

    <v-navigation-drawer v-model="menu" temporary location="right" width="280">
      <v-list nav>
        <v-list-item v-for="l in navLinks" :key="l.id" :title="l.label" @click="menu = false; scrollTo(l.id)" />
        <v-divider class="my-2" />
        <v-list-item prepend-icon="mdi-qrcode-scan" title="Hyr në sesion" to="/student/join" />
        <v-list-item prepend-icon="mdi-login" title="Hyr si mësues" to="/teacher" />
      </v-list>
    </v-navigation-drawer>

    <!-- HERO -->
    <section id="top" class="zl-hero">
      <div class="zl-hero__glow" aria-hidden="true" />
      <div class="zl-container zl-hero__grid">
        <div>
          <v-chip color="white" variant="outlined" size="small" class="mb-5" prepend-icon="mdi-broadcast">
            Përkthim live për leksione
          </v-chip>
          <h1 class="zl-hero__title">
            Çdo leksion,<br />në gjuhën e <span class="zl-hl">çdo studenti</span>.
          </h1>
          <p class="zl-hero__lead">
            Mësuesi flet. Studentët skanojnë një kod QR dhe ndjekin në telefonin e tyre
            titrat live, përkthimin dhe zërin e përkthyer — në italisht, anglisht dhe shqip.
          </p>
          <div class="d-flex flex-wrap ga-3 mt-8">
            <v-btn size="x-large" color="amber-accent-3" class="text-black font-weight-bold" rounded="lg" to="/teacher" append-icon="mdi-arrow-right">
              Fillo falas
            </v-btn>
            <v-btn size="x-large" variant="outlined" color="white" rounded="lg" to="/student/join" prepend-icon="mdi-qrcode-scan">
              Hyr me kod
            </v-btn>
          </div>
          <form class="zl-join mt-6" @submit.prevent="joinWithCode">
            <label for="zl-code" class="text-caption" style="opacity:.8">Keni një kod nga mësuesi?</label>
            <div class="d-flex ga-2 mt-1">
              <input id="zl-code" v-model="code" maxlength="8" placeholder="p.sh. K7QX9P" autocomplete="off" class="zl-join__input" />
              <v-btn type="submit" color="white" variant="flat" class="text-primary font-weight-bold" :disabled="code.trim().length < 4">Hyr</v-btn>
            </div>
          </form>
        </div>

        <!-- Product preview: a live caption feed cycling through the three languages -->
        <div class="zl-preview" aria-label="Shembull i titrave live në tre gjuhë" role="img">
          <div class="zl-teacher">
            <div class="d-flex align-center ga-2 mb-3">
              <span class="zl-dot" /> <span class="text-caption font-weight-bold">LIVE · Mësuesi</span>
              <v-spacer />
              <span class="text-caption" style="opacity:.7">🇮🇹 Italisht</span>
            </div>
            <div class="zl-wave" aria-hidden="true">
              <span v-for="i in 28" :key="i" :style="`animation-delay:${(i % 7) * 0.11}s`" />
            </div>
            <p class="zl-teacher__text">“{{ demo[demoIdx].it }}”</p>
          </div>
          <div class="zl-phone">
            <div class="zl-phone__notch" />
            <div class="d-flex ga-1 mb-3">
              <span v-for="l in phoneLangs" :key="l.code" class="zl-pill" :class="{ 'zl-pill--on': phoneLang === l.code }">{{ l.flag }} {{ l.short }}</span>
            </div>
            <transition name="zl-fade" mode="out-in">
              <div :key="demoIdx + phoneLang" class="zl-caption">
                <p class="ma-0">{{ demo[demoIdx][phoneLang] }}</p>
              </div>
            </transition>
            <div class="zl-ai mt-3"><v-icon size="14">mdi-volume-high</v-icon> Audio AI · {{ phoneLangs.find(l => l.code === phoneLang).label }}</div>
          </div>
        </div>
      </div>

      <div class="zl-container zl-facts">
        <div v-for="f in facts" :key="f.label" class="zl-fact">
          <v-icon size="22" class="mb-1">{{ f.icon }}</v-icon>
          <div class="zl-fact__value">{{ f.value }}</div>
          <div class="zl-fact__label">{{ f.label }}</div>
        </div>
      </div>
    </section>

    <!-- HOW IT WORKS -->
    <section id="si-funksionon" class="zl-section">
      <div class="zl-container">
        <p class="zl-eyebrow">Si funksionon</p>
        <h2 class="zl-h2">Gati në më pak se një minutë</h2>
        <div class="zl-steps">
          <div v-for="(s, i) in steps" :key="s.title" class="zl-step">
            <div class="zl-step__n">{{ i + 1 }}</div>
            <v-icon size="32" color="primary" class="mb-3">{{ s.icon }}</v-icon>
            <h3 class="zl-h3">{{ s.title }}</h3>
            <p class="zl-muted">{{ s.text }}</p>
          </div>
        </div>
      </div>
    </section>

    <!-- FEATURES -->
    <section id="vecorite" class="zl-section zl-section--tint">
      <div class="zl-container">
        <p class="zl-eyebrow">Veçoritë</p>
        <h2 class="zl-h2">Gjithçka që i duhet një salle mësimi shumëgjuhëshe</h2>
        <div class="zl-grid">
          <article v-for="f in features" :key="f.title" class="zl-card">
            <div class="zl-card__icon" :style="`background:${f.bg}`"><v-icon :color="f.color">{{ f.icon }}</v-icon></div>
            <h3 class="zl-h3">{{ f.title }}</h3>
            <p class="zl-muted">{{ f.text }}</p>
          </article>
        </div>
      </div>
    </section>

    <!-- ROLES -->
    <section class="zl-section">
      <div class="zl-container zl-split">
        <div>
          <p class="zl-eyebrow">Për institucionet</p>
          <h2 class="zl-h2">Një platformë, role të qarta</h2>
          <p class="zl-muted mb-6">
            Administratori i institucionit menaxhon mësuesit dhe rregullat. Mësuesit hapin sesione.
            Studentët hyjnë pa llogari — vetëm me kod.
          </p>
          <v-btn color="primary" variant="flat" rounded="lg" size="large" @click="scrollTo('cmimet')">Shiko planet</v-btn>
        </div>
        <div class="d-flex flex-column ga-3">
          <div v-for="r in roles" :key="r.title" class="zl-role">
            <v-avatar :color="r.color" size="44" rounded="lg"><v-icon color="white">{{ r.icon }}</v-icon></v-avatar>
            <div>
              <div class="font-weight-bold">{{ r.title }}</div>
              <div class="zl-muted text-body-2">{{ r.text }}</div>
            </div>
          </div>
        </div>
      </div>
    </section>

    <!-- USE CASES -->
    <section id="perdorimet" class="zl-section zl-section--tint">
      <div class="zl-container">
        <p class="zl-eyebrow">Përdorimet</p>
        <h2 class="zl-h2">Kudo ku fjala duhet kuptuar nga të gjithë</h2>
        <div class="zl-grid zl-grid--3">
          <article v-for="u in useCases" :key="u.title" class="zl-usecase">
            <v-icon size="28" color="primary">{{ u.icon }}</v-icon>
            <div>
              <h3 class="zl-h3 mb-1">{{ u.title }}</h3>
              <p class="zl-muted ma-0">{{ u.text }}</p>
            </div>
          </article>
        </div>
      </div>
    </section>

    <!-- LANGUAGES -->
    <section id="gjuhet" class="zl-section">
      <div class="zl-container text-center">
        <p class="zl-eyebrow">Gjuhët</p>
        <h2 class="zl-h2">Italisht, anglisht dhe shqip — në çdo drejtim</h2>
        <p class="zl-muted mx-auto" style="max-width:640px">
          Mësuesi flet në njërën prej tyre; secili student zgjedh gjuhën e vet dhe mund ta ndërrojë kur të dojë gjatë leksionit.
        </p>
        <div class="d-flex flex-wrap justify-center ga-4 mt-8">
          <div v-for="l in phoneLangs" :key="l.code" class="zl-lang">
            <span style="font-size:40px">{{ l.flag }}</span>
            <div class="font-weight-bold mt-2">{{ l.label }}</div>
            <div class="text-caption zl-muted">Titra · Përkthim · Zë</div>
          </div>
        </div>
      </div>
    </section>

    <!-- PRICING -->
    <section id="cmimet" class="zl-section zl-section--tint">
      <div class="zl-container">
        <p class="zl-eyebrow text-center">Çmimet</p>
        <h2 class="zl-h2 text-center">Filloni falas, rrituni kur të jeni gati</h2>
        <div class="zl-pricing">
          <article class="zl-plan">
            <h3 class="zl-h3">Falas</h3>
            <div class="zl-price">0 €</div>
            <p class="zl-muted">Për prova dhe pilotim në një kurs.</p>
            <ul class="zl-list">
              <li v-for="i in freePlan" :key="i"><v-icon size="18" color="success">mdi-check</v-icon>{{ i }}</li>
            </ul>
            <v-btn block color="primary" variant="flat" rounded="lg" size="large" to="/teacher">Fillo falas</v-btn>
          </article>
          <article class="zl-plan zl-plan--featured">
            <v-chip size="small" color="amber-accent-3" class="text-black mb-3">Për universitete</v-chip>
            <h3 class="zl-h3">Institucion</h3>
            <div class="zl-price">Me ofertë</div>
            <p class="zl-muted">Për fakultete dhe universitete me shumë mësues.</p>
            <ul class="zl-list">
              <li v-for="i in orgPlan" :key="i"><v-icon size="18" color="success">mdi-check</v-icon>{{ i }}</li>
            </ul>
            <v-btn block color="amber-accent-3" variant="flat" rounded="lg" size="large" class="text-black font-weight-bold"
              :href="contactHref" @click="!contactEmail && scrollTo('pyetje')">Na kontaktoni</v-btn>
          </article>
        </div>
      </div>
    </section>

    <!-- FAQ -->
    <section id="pyetje" class="zl-section">
      <div class="zl-container" style="max-width:860px">
        <p class="zl-eyebrow text-center">Pyetje & përgjigje</p>
        <h2 class="zl-h2 text-center mb-8">Pyetjet më të shpeshta</h2>
        <v-expansion-panels variant="accordion" rounded="xl">
          <v-expansion-panel v-for="q in faq" :key="q.q" :title="q.q" :text="q.a" />
        </v-expansion-panels>
      </div>
    </section>

    <!-- FINAL CTA -->
    <section class="zl-cta">
      <div class="zl-container text-center">
        <h2 class="zl-cta__title">Leksioni i radhës mund të jetë për të gjithë.</h2>
        <p class="mb-8" style="opacity:.85">Hapni sesionin e parë sot — pa instalim, pa kartë.</p>
        <div class="d-flex flex-wrap justify-center ga-3">
          <v-btn size="x-large" color="amber-accent-3" class="text-black font-weight-bold" rounded="lg" to="/teacher">Fillo falas</v-btn>
          <v-btn size="x-large" variant="outlined" color="white" rounded="lg" to="/student/join">Hyr në një sesion</v-btn>
        </div>
      </div>
    </section>

    <!-- FOOTER -->
    <footer class="zl-footer">
      <div class="zl-container d-flex flex-wrap align-center ga-4">
        <div class="d-flex align-center ga-2">
          <img src="/zana.png" alt="" width="26" height="26" class="zl-logo" />
          <span class="font-weight-bold">ZANA</span>
          <span class="zl-muted text-caption">© {{ year }}</span>
        </div>
        <v-spacer />
        <nav class="d-flex flex-wrap ga-4 text-body-2" aria-label="Lidhjet e footer-it">
          <a v-for="l in navLinks" :key="l.id" :href="`#${l.id}`" class="zl-footlink" @click.prevent="scrollTo(l.id)">{{ l.label }}</a>
          <router-link to="/student/join" class="zl-footlink">Hyr në sesion</router-link>
          <a v-if="contactEmail" :href="contactHref" class="zl-footlink">Kontakt</a>
        </nav>
        <v-btn :icon="uiStore.darkMode ? 'mdi-weather-sunny' : 'mdi-weather-night'" variant="text" size="small"
          :aria-label="uiStore.darkMode ? 'Temë e çelët' : 'Temë e errët'" @click="uiStore.toggleDarkMode()" />
      </div>
    </footer>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { useUiStore } from '../stores/ui.js'

const router = useRouter()
const uiStore = useUiStore()

const menu = ref(false)
const scrolled = ref(false)
const code = ref('')
const year = new Date().getFullYear()
const contactEmail = import.meta.env.VITE_CONTACT_EMAIL || ''
const contactHref = contactEmail ? `mailto:${contactEmail}?subject=ZANA%20p%C3%ABr%20institucionin%20tonë` : undefined

const navLinks = [
  { id: 'si-funksionon', label: 'Si funksionon' },
  { id: 'vecorite', label: 'Veçoritë' },
  { id: 'perdorimet', label: 'Përdorimet' },
  { id: 'gjuhet', label: 'Gjuhët' },
  { id: 'cmimet', label: 'Çmimet' },
  { id: 'pyetje', label: 'Pyetje' },
]

const phoneLangs = [
  { code: 'sq', flag: '🇦🇱', short: 'SHQ', label: 'Shqip' },
  { code: 'en', flag: '🇬🇧', short: 'ENG', label: 'English' },
  { code: 'it', flag: '🇮🇹', short: 'ITA', label: 'Italiano' },
]

const demo = [
  {
    it: 'Oggi parliamo di reti neurali e di come imparano dai dati.',
    sq: 'Sot flasim për rrjetet nervore dhe si mësojnë nga të dhënat.',
    en: 'Today we talk about neural networks and how they learn from data.',
  },
  {
    it: 'Ogni neurone riceve un input, lo pesa e passa il risultato.',
    sq: 'Çdo neuron merr një hyrje, e peshon dhe e kalon rezultatin.',
    en: 'Each neuron receives an input, weighs it and passes on the result.',
  },
  {
    it: 'Per la prossima settimana, leggete il capitolo tre.',
    sq: 'Për javën e ardhshme, lexoni kapitullin e tretë.',
    en: 'For next week, read chapter three.',
  },
]
const demoIdx = ref(0)
const phoneLang = ref('sq')

const facts = [
  { icon: 'mdi-translate', value: '3 gjuhë', label: 'IT · EN · SQ' },
  { icon: 'mdi-qrcode', value: '1 skanim', label: 'Studentët hyjnë pa llogari' },
  { icon: 'mdi-cellphone', value: '0 instalime', label: 'Punon në shfletues' },
  { icon: 'mdi-shield-lock-outline', value: 'Privat', label: 'Audio nuk ruhet si parazgjedhje' },
]

const steps = [
  { icon: 'mdi-microphone', title: 'Mësuesi hap sesionin', text: 'Zgjedh gjuhën në të cilën flet dhe gjuhët e përkthimit, pastaj shtyp “Fillo”.' },
  { icon: 'mdi-qrcode-scan', title: 'Studentët skanojnë QR-në', text: 'Pa aplikacion dhe pa llogari: zgjedhin gjuhën e tyre dhe hyjnë në sekonda.' },
  { icon: 'mdi-subtitles-outline', title: 'Titra dhe zë, live', text: 'Fjalët e mësuesit shfaqen të përkthyera në çdo telefon, me audio opsionale.' },
]

const features = [
  { icon: 'mdi-closed-caption-outline', color: 'primary', bg: '#E3F2FD', title: 'Titra live', text: 'Fjalët e mësuesit shfaqen në ekran ndërsa flet, me tekst të madh dhe të lexueshëm.' },
  { icon: 'mdi-translate', color: 'purple', bg: '#F3E5F5', title: 'Përkthim automatik', text: 'Çdo fjali përkthehet në gjuhën që ka zgjedhur secili student, duke ruajtur termat akademikë.' },
  { icon: 'mdi-account-voice', color: 'teal', bg: '#E0F2F1', title: 'Zë i përkthyer', text: 'Studentët mund ta dëgjojnë përkthimin me kufje, me zë të gjeneruar nga AI.' },
  { icon: 'mdi-file-document-outline', color: 'orange-darken-2', bg: '#FFF3E0', title: 'Transkript & eksport', text: 'Pas leksionit, shkarkoni transkriptin në .txt, .srt ose .vtt — origjinal ose të përkthyer.' },
  { icon: 'mdi-shield-check-outline', color: 'green-darken-1', bg: '#E8F5E9', title: 'Privatësi', text: 'Audio nuk ruhet si parazgjedhje, transkriptet fshihen sipas rregullave të institucionit.' },
  { icon: 'mdi-human', color: 'indigo', bg: '#E8EAF6', title: 'I aksesueshëm', text: 'Madhësi teksti, kontrast i lartë dhe temë e errët — edhe për studentët me dëgjim të kufizuar.' },
]

const roles = [
  { icon: 'mdi-shield-crown-outline', color: 'deep-purple', title: 'Administratori', text: 'Krijon mësuesit, vendos gjuhët, ruajtjen e të dhënave dhe sheh statistikat.' },
  { icon: 'mdi-human-male-board', color: 'primary', title: 'Mësuesi', text: 'Hap sesione, ndan QR-në dhe shkarkon transkriptet e leksioneve.' },
  { icon: 'mdi-account-school-outline', color: 'teal', title: 'Studenti', text: 'Hyn me kod, pa llogari, dhe ndjek leksionin në gjuhën e vet.' },
]

const useCases = [
  { icon: 'mdi-school-outline', title: 'Leksione universitare', text: 'Kurse me studentë që flasin gjuhë të ndryshme.' },
  { icon: 'mdi-earth', title: 'Studentë ndërkombëtarë', text: 'Erasmus dhe programe të përbashkëta pa barrierë gjuhe.' },
  { icon: 'mdi-presentation', title: 'Konferenca & seminare', text: 'Përkthim për të gjithë sallën, pa kabina dhe pajisje.' },
  { icon: 'mdi-ear-hearing-off', title: 'Aksesueshmëri', text: 'Titra live për studentët me dëgjim të kufizuar.' },
  { icon: 'mdi-account-group-outline', title: 'Mbledhje institucionale', text: 'Takime me partnerë nga vende të ndryshme.' },
  { icon: 'mdi-human-male-board-poll', title: 'Trajnime', text: 'Kurse profesionale për grupe shumëgjuhëshe.' },
]

const freePlan = [
  'Sesione live me titra dhe përkthim',
  'Studentë pa llogari, me QR',
  'Audio e përkthyer me AI',
  'Eksport i transkriptit',
  'Kufi i përditshëm përdorimi',
]
const orgPlan = [
  'Llogari për administratorë dhe mësues',
  'Limite më të larta përdorimi',
  'Hyrje me llogarinë e universitetit (SSO)',
  'Rregulla për ruajtjen e të dhënave',
  'Mbështetje dhe trajnim',
]

const faq = [
  { q: 'A duhet të instalojnë diçka studentët?', a: 'Jo. Skanojnë kodin QR ose shkruajnë kodin e sesionit në shfletues — në telefon, tablet ose laptop.' },
  { q: 'A duhet llogari për studentët?', a: 'Jo për sesionet e hapura. Mësuesi mund ta bëjë sesionin “të mbyllur”, që të hyjnë vetëm përdoruesit e autentikuar.' },
  { q: 'Cilat gjuhë mbështeten?', a: 'Italisht, anglisht dhe shqip, në çdo drejtim. Mësuesi flet në njërën dhe secili student zgjedh gjuhën e vet.' },
  { q: 'Sa vonesë ka përkthimi?', a: 'Zakonisht disa sekonda. Teksti shfaqet në copa fjalish ndërsa mësuesi flet.' },
  { q: 'A regjistrohet zëri i mësuesit?', a: 'Jo si parazgjedhje. Regjistrimi është opsional, e aktivizon mësuesi dhe nuk është kurrë i dukshëm për studentët.' },
  { q: 'A ruhen transkriptet?', a: 'Po, që mësuesi t’i shkarkojë pas leksionit. Fshihen automatikisht pas periudhës që vendos administratori, ose nuk ruhen fare nëse kështu zgjidhet.' },
  { q: 'A është i saktë përkthimi?', a: 'Përkthimi bëhet automatikisht nga AI dhe mund të ketë gabime, sidomos me emra të përveçëm. Studentët mund të shohin edhe tekstin origjinal.' },
  { q: 'Si mund ta përdorë universiteti ynë?', a: 'Mund të filloni falas me një kurs. Për më shumë mësues dhe limite më të larta, na kontaktoni për planin “Institucion”.' },
]

function scrollTo(id) {
  document.getElementById(id)?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

function joinWithCode() {
  const c = code.value.trim().toUpperCase()
  if (c.length >= 4) router.push(`/student/join/${c}`)
}

function onScroll() { scrolled.value = window.scrollY > 40 }

let timer = null
onMounted(() => {
  window.addEventListener('scroll', onScroll, { passive: true })
  onScroll()
  const order = ['sq', 'en', 'it']
  let tick = 0
  timer = setInterval(() => {
    tick++
    phoneLang.value = order[tick % 3]
    if (tick % 3 === 0) demoIdx.value = (demoIdx.value + 1) % demo.length
  }, 2600)
})
onUnmounted(() => {
  window.removeEventListener('scroll', onScroll)
  clearInterval(timer)
})
</script>

<style scoped>
.zl { --ink: #0F1B33; --muted: #5B6478; --tint: #F4F7FC; --line: rgba(15, 27, 51, .08); background: #fff; color: var(--ink); min-height: 100vh; }
.zl--dark { --ink: #EEF2FA; --muted: #A7B0C3; --tint: #141B2B; --line: rgba(255, 255, 255, .08); background: #0D1320; }
.zl-container { max-width: 1180px; margin: 0 auto; padding: 0 24px; }

/* nav */
.zl-nav { position: fixed; inset: 0 0 auto 0; z-index: 20; height: 68px; display: flex; align-items: center; transition: background .25s, box-shadow .25s; }
.zl-nav > .zl-container { width: 100%; }
.zl-nav--solid { background: rgba(255, 255, 255, .92); backdrop-filter: blur(12px); box-shadow: 0 1px 0 var(--line); }
.zl--dark .zl-nav--solid { background: rgba(13, 19, 32, .9); }
.zl-logo { border-radius: 9px; object-fit: cover; }
.zl-brand { font-weight: 800; letter-spacing: 2px; font-size: 18px; color: #fff; transition: color .25s; }
.zl-nav--solid .zl-brand { color: var(--ink); }
.zl-navlink { color: rgba(255, 255, 255, .85); text-decoration: none; padding: 8px 12px; border-radius: 8px; font-size: 14px; font-weight: 500; }
.zl-navlink:hover, .zl-navlink:focus-visible { background: rgba(255, 255, 255, .12); color: #fff; }
.zl-nav--solid .zl-navlink { color: var(--muted); }
.zl-nav--solid .zl-navlink:hover { background: var(--tint); color: var(--ink); }

/* hero */
.zl-hero { position: relative; overflow: hidden; color: #fff; padding: 132px 0 40px;
  background: radial-gradient(1200px 600px at 85% -10%, #3D5AFE55, transparent 60%), linear-gradient(160deg, #0B1F4D 0%, #0D47A1 55%, #1565C0 100%); }
.zl-hero__glow { position: absolute; width: 520px; height: 520px; left: -160px; bottom: -260px; border-radius: 50%; background: #00E5FF33; filter: blur(80px); }
.zl-hero__grid { position: relative; display: grid; grid-template-columns: 1.05fr .95fr; gap: 56px; align-items: center; }
.zl-hero__title { font-size: clamp(38px, 5.4vw, 64px); line-height: 1.05; font-weight: 800; letter-spacing: -1.5px; margin: 0; }
.zl-hl { background: linear-gradient(90deg, #FFD740, #FFAB40); -webkit-background-clip: text; background-clip: text; color: transparent; }
.zl-hero__lead { font-size: 19px; line-height: 1.6; opacity: .88; margin-top: 20px; max-width: 560px; }
.zl-join__input { flex: 1; max-width: 220px; background: rgba(255, 255, 255, .12); border: 1px solid rgba(255, 255, 255, .35); color: #fff; border-radius: 10px; padding: 0 14px; height: 40px; font-size: 16px; letter-spacing: 3px; text-transform: uppercase; outline: none; }
.zl-join__input::placeholder { color: rgba(255, 255, 255, .5); letter-spacing: 1px; }
.zl-join__input:focus { border-color: #FFD740; }

.zl-preview { position: relative; min-height: 420px; }
.zl-teacher { position: absolute; top: 10px; left: 0; width: 78%; padding: 22px; border-radius: 20px; background: rgba(255, 255, 255, .1); border: 1px solid rgba(255, 255, 255, .2); backdrop-filter: blur(14px); }
.zl-teacher__text { margin: 14px 0 0; font-size: 15px; opacity: .9; font-style: italic; min-height: 44px; }
.zl-dot { width: 9px; height: 9px; border-radius: 50%; background: #FF5252; box-shadow: 0 0 0 0 #FF525288; animation: zl-pulse 1.6s infinite; }
.zl-wave { display: flex; align-items: center; gap: 4px; height: 40px; }
.zl-wave span { flex: 1; background: linear-gradient(#80D8FF, #40C4FF); border-radius: 3px; height: 30%; animation: zl-wave 1.1s ease-in-out infinite; }
.zl-phone { position: absolute; right: 0; bottom: 0; width: 250px; padding: 30px 16px 18px; border-radius: 34px; background: #fff; color: #0F1B33; box-shadow: 0 30px 80px rgba(0, 0, 0, .35); border: 6px solid #0B1F4D; }
.zl-phone__notch { position: absolute; top: 9px; left: 50%; transform: translateX(-50%); width: 70px; height: 8px; border-radius: 6px; background: #0B1F4D; }
.zl-pill { font-size: 11px; font-weight: 700; padding: 4px 8px; border-radius: 999px; background: #EEF2FA; color: #5B6478; transition: all .3s; }
.zl-pill--on { background: #1565C0; color: #fff; }
.zl-caption { min-height: 120px; padding: 14px; border-radius: 16px; background: #F4F7FC; border-left: 4px solid #1565C0; font-size: 17px; font-weight: 600; line-height: 1.45; }
.zl-ai { font-size: 11px; color: #00897B; font-weight: 600; display: flex; align-items: center; gap: 4px; }

.zl-facts { position: relative; display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; margin-top: 56px; padding-top: 28px; border-top: 1px solid rgba(255, 255, 255, .15); }
.zl-fact__value { font-size: 20px; font-weight: 800; }
.zl-fact__label { font-size: 13px; opacity: .75; }

/* sections */
.zl-section { padding: 96px 0; }
.zl-section--tint { background: var(--tint); }
.zl-eyebrow { color: #1565C0; font-weight: 700; text-transform: uppercase; letter-spacing: 2px; font-size: 13px; margin-bottom: 10px; }
.zl--dark .zl-eyebrow { color: #64B5F6; }
.zl-h2 { font-size: clamp(28px, 3.6vw, 42px); line-height: 1.15; font-weight: 800; letter-spacing: -.8px; margin: 0 0 20px; max-width: 760px; }
.text-center.zl-h2, .text-center .zl-h2 { margin-left: auto; margin-right: auto; }
.zl-h3 { font-size: 19px; font-weight: 700; margin: 0 0 8px; }
.zl-muted { color: var(--muted); line-height: 1.6; }

.zl-steps { display: grid; grid-template-columns: repeat(3, 1fr); gap: 24px; margin-top: 40px; }
.zl-step { position: relative; padding: 32px 28px; border-radius: 20px; border: 1px solid var(--line); }
.zl-step__n { position: absolute; top: 20px; right: 24px; font-size: 56px; font-weight: 800; line-height: 1; color: var(--line); }
.zl--dark .zl-step__n { color: rgba(255, 255, 255, .06); }

.zl-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 20px; margin-top: 40px; }
.zl-card { padding: 28px; border-radius: 20px; background: #fff; border: 1px solid var(--line); transition: transform .2s, box-shadow .2s; }
.zl--dark .zl-card { background: #182033; }
.zl-card:hover { transform: translateY(-3px); box-shadow: 0 16px 40px rgba(15, 27, 51, .08); }
.zl-card__icon { width: 48px; height: 48px; border-radius: 14px; display: grid; place-items: center; margin-bottom: 18px; }

.zl-split { display: grid; grid-template-columns: 1fr 1fr; gap: 56px; align-items: center; }
.zl-role { display: flex; gap: 16px; align-items: center; padding: 18px 20px; border-radius: 18px; border: 1px solid var(--line); }

.zl-usecase { display: flex; gap: 16px; padding: 24px; border-radius: 18px; background: #fff; border: 1px solid var(--line); }
.zl--dark .zl-usecase { background: #182033; }

.zl-lang { width: 200px; padding: 28px 20px; border-radius: 20px; border: 1px solid var(--line); }

.zl-pricing { display: grid; grid-template-columns: repeat(2, minmax(0, 380px)); justify-content: center; gap: 24px; margin-top: 40px; }
.zl-plan { padding: 32px; border-radius: 24px; background: #fff; border: 1px solid var(--line); display: flex; flex-direction: column; align-items: flex-start; }
.zl-plan > .v-btn { flex: 0 0 auto; align-self: stretch; }
.zl-plan > .zl-list { align-self: stretch; }
.zl--dark .zl-plan { background: #182033; }
.zl-plan--featured { background: linear-gradient(160deg, #0B1F4D, #1565C0); color: #fff; border: none; }
.zl-plan--featured .zl-muted { color: rgba(255, 255, 255, .8); }
.zl-price { font-size: 38px; font-weight: 800; margin: 4px 0 8px; }
.zl-list { list-style: none; padding: 0; margin: 12px 0 28px; flex: 1; }
.zl-list li { display: flex; gap: 10px; align-items: center; padding: 6px 0; }

.zl-cta { padding: 96px 0; color: #fff; background: linear-gradient(120deg, #0B1F4D, #0D47A1 60%, #1E88E5); }
.zl-cta__title { font-size: clamp(28px, 4vw, 46px); font-weight: 800; letter-spacing: -1px; margin-bottom: 12px; }

.zl-footer { padding: 32px 0; border-top: 1px solid var(--line); }
.zl-footlink { color: var(--muted); text-decoration: none; }
.zl-footlink:hover { color: var(--ink); }

.zl-fade-enter-active, .zl-fade-leave-active { transition: opacity .35s, transform .35s; }
.zl-fade-enter-from { opacity: 0; transform: translateY(6px); }
.zl-fade-leave-to { opacity: 0; transform: translateY(-6px); }

@keyframes zl-wave { 0%, 100% { height: 25%; } 50% { height: 95%; } }
@keyframes zl-pulse { 0% { box-shadow: 0 0 0 0 #FF525288; } 70% { box-shadow: 0 0 0 10px transparent; } 100% { box-shadow: 0 0 0 0 transparent; } }

@media (prefers-reduced-motion: reduce) {
  .zl-wave span, .zl-dot { animation: none; }
  .zl-fade-enter-active, .zl-fade-leave-active { transition: none; }
}
@media (max-width: 960px) {
  .zl-hero__grid, .zl-split { grid-template-columns: 1fr; }
  .zl-preview { min-height: 400px; }
  .zl-grid, .zl-steps { grid-template-columns: 1fr 1fr; }
  .zl-facts { grid-template-columns: 1fr 1fr; }
}
@media (max-width: 600px) {
  .zl-hero { padding-top: 108px; }
  .zl-grid, .zl-steps, .zl-pricing { grid-template-columns: 1fr; }
  .zl-teacher { width: 100%; position: relative; }
  .zl-phone { position: relative; margin: -30px auto 0; }
  .zl-preview { min-height: 0; }
  .zl-section { padding: 64px 0; }
}
</style>
