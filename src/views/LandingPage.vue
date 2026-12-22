<template>
  <div class="page">
    <header class="nav">
      <div class="wrap nav__in">
        <router-link to="/" class="nav__brand" @click="toTop"><img src="/zana.png" alt="" width="36" height="36" />ZANA</router-link>
        <nav class="nav__links" aria-label="Seksionet">
          <a v-for="l in LINKS" :key="l.id" :href="`#${l.id}`" @click.prevent="go(l.id)">{{ l.label }}</a>
        </nav>
        <div class="nav__actions">
          <v-btn to="/student/join" variant="text" class="nav__join">Hyr me kod</v-btn>
          <v-btn :to="auth.homePath" variant="flat" class="ink">{{ auth.user ? 'Paneli im' : 'Hyr' }}</v-btn>
        </div>
      </div>
    </header>

    <main>
      <section class="wrap hero">
        <h1>Mësuesi flet. Secili e lexon në gjuhën e vet.</h1>
        <p class="hero__lead">ZANA i kthen fjalët e leksionit në titra të përkthyera, live në telefonin e çdo studenti.</p>
        <form class="join" @submit.prevent="join">
          <label for="code">Kodi i leksionit</label>
          <input id="code" v-model="code" maxlength="8" placeholder="K7QX9P" autocomplete="off" autocapitalize="characters" spellcheck="false" />
          <v-btn type="submit" color="primary" variant="flat" size="large">Hyr në leksion</v-btn>
        </form>
        <p v-if="codeError" class="join__error" role="alert">{{ codeError }}</p>
        <LiveStage class="hero__stage" />
      </section>

      <section id="si-funksionon" class="wrap block">
        <h2>Tre hapa deri te titrat</h2>
        <ol class="steps">
          <li v-for="s in STEPS" :key="s.title"><h3>{{ s.title }}</h3><p>{{ s.text }}</p></li>
        </ol>
      </section>

      <section id="rolet" class="block block--raised">
        <div class="wrap">
          <h2>Secili sheh vetëm çfarë i duhet</h2>
          <p class="lead">Llogaritë krijohen nga lart poshtë. Askush nuk regjistrohet vetë dhe asnjë institucion nuk sheh të dhënat e tjetrit.</p>
          <dl class="roles">
            <div v-for="r in ROLES" :key="r.name"><dt>{{ r.name }}</dt><dd class="roles__how">{{ r.how }}</dd><dd>{{ r.sees }}</dd></div>
          </dl>
        </div>
      </section>

      <section class="wrap block after">
        <div>
          <h2>Leksioni mbaron, teksti mbetet</h2>
          <p class="lead">Mësuesi e hap transkriptin sapo mbyll sesionin, në origjinal dhe në çdo gjuhë të përkthyer, dhe e shkarkon si tekst, titra ose PDF.</p>
          <p class="lead">Zëri nuk regjistrohet, përveçse kur mësuesi e zgjedh vetë. Transkriptet fshihen pas afatit që vendos platforma.</p>
        </div>
        <div class="paper" aria-label="Pjesë nga një transkript" role="img">
          <p class="paper__title">Hyrje në biologji</p>
          <div v-for="t in TRANSCRIPT" :key="t.at" class="paper__row"><time>{{ t.at }}</time><div><p>{{ t.it }}</p><p class="paper__tr">{{ t.sq }}</p></div></div>
          <div class="paper__files"><span>.txt</span><span>.srt</span><span>.vtt</span><span>PDF</span></div>
        </div>
      </section>

      <section id="gjuhet" class="block block--blue">
        <div class="wrap">
          <h2>{{ LANGUAGES.length }} gjuhë për përkthimin</h2>
          <p class="names"><template v-for="(l, i) in LANGUAGES" :key="l.code"><span :lang="l.bcp47">{{ l.name }}</span>{{ i < LANGUAGES.length - 1 ? ', ' : '.' }}</template></p>
        </div>
      </section>

      <section id="pyetje" class="wrap block faq">
        <h2>Pyetje të shpeshta</h2>
        <div>
          <details v-for="q in FAQ" :key="q.q"><summary>{{ q.q }}<v-icon size="22">mdi-chevron-down</v-icon></summary><p>{{ q.a }}</p></details>
        </div>
      </section>
    </main>

    <footer class="foot">
      <div class="wrap foot__in">
        <span class="nav__brand"><img src="/zana.png" alt="" width="30" height="30" />ZANA</span>
        <nav aria-label="Fundi i faqes">
          <router-link to="/student/join">Hyr me kod</router-link>
          <router-link to="/login">Hyr si staf</router-link>
          <a v-if="contactEmail" :href="`mailto:${contactEmail}`">Kontakt</a>
        </nav>
        <v-btn variant="text" size="small" :prepend-icon="uiStore.darkMode ? 'mdi-weather-sunny' : 'mdi-weather-night'" @click="uiStore.toggleDarkMode()">
          {{ uiStore.darkMode ? 'Pamje e çelët' : 'Pamje e errët' }}
        </v-btn>
      </div>
    </footer>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import LiveStage from '../components/landing/LiveStage.vue'
import { useUiStore } from '../stores/ui.js'
import { useAuthStore } from '../stores/auth.js'
import { LANGUAGES } from '../data/languages.js'

const router = useRouter()
const uiStore = useUiStore()
const auth = useAuthStore()
const contactEmail = import.meta.env.VITE_CONTACT_EMAIL || ''
const code = ref('')
const codeError = ref('')

const LINKS = [
  { id: 'si-funksionon', label: 'Si funksionon' },
  { id: 'rolet', label: 'Rolet' },
  { id: 'gjuhet', label: 'Gjuhët' },
  { id: 'pyetje', label: 'Pyetje' },
]
const STEPS = [
  { title: 'Mësuesi hap sesionin', text: 'Zgjedh gjuhën që flet dhe gjuhët e përkthimit. Në ekran del një kod QR.' },
  { title: 'Studentët skanojnë kodin', text: 'Hapet në shfletuesin e telefonit, pa aplikacion dhe pa llogari.' },
  { title: 'Fjalët kthehen në titra', text: 'Teksti del ndërsa mësuesi flet. Kush do, e dëgjon përkthimin edhe me kufje.' },
]
const ROLES = [
  { name: 'Superadmini', how: 'Pronari i platformës', sees: 'Krijon adminët e institucioneve. Sheh përdorimin, koston dhe shërbimet AI të gjithë platformës.' },
  { name: 'Admini', how: 'Krijohet nga superadmini', sees: 'Krijon mësuesit e institucionit të vet. Sheh sesionet dhe statistikat e tyre, live dhe pas leksionit.' },
  { name: 'Mësuesi', how: 'Krijohet nga admini', sees: 'Hap leksione live dhe ruan transkriptet. Sheh vetëm sesionet e veta.' },
  { name: 'Studenti', how: 'Hyn me kod, pa llogari', sees: 'Zgjedh gjuhën, madhësinë e shkrimit dhe zërin.' },
]
const TRANSCRIPT = [
  { at: '02:14', it: 'Ogni cellula contiene le istruzioni per costruire tutto il corpo.', sq: 'Çdo qelizë përmban udhëzimet për të ndërtuar gjithë trupin.' },
  { at: '02:21', it: 'Queste istruzioni sono scritte nel DNA con quattro lettere.', sq: 'Këto udhëzime janë shkruar në ADN me katër shkronja.' },
]
const FAQ = [
  { q: 'Si marr një llogari mësuesi?', a: 'Nga administratori i institucionit tuaj. Ai ju dërgon email-in e hyrjes dhe një fjalëkalim të përkohshëm, të cilin e ndryshoni herën e parë.' },
  { q: 'A duhet të instalojnë diçka studentët?', a: 'Jo. Skanojnë kodin QR ose shkruajnë kodin te kjo faqe, nga telefoni, tableti ose laptopi.' },
  { q: 'Sa vonesë ka përkthimi?', a: 'Zakonisht disa sekonda, sepse teksti përkthehet fjali pas fjalie.' },
  { q: 'Sa i saktë është?', a: 'Përkthimi bëhet nga inteligjenca artificiale dhe mund të gabojë, sidomos te emrat e përveçëm. Studenti mund ta shohë në çdo çast tekstin origjinal.' },
  { q: 'A regjistrohet zëri?', a: 'Jo, përveçse kur mësuesi e aktivizon vetë për një sesion. Zëri i studentëve nuk regjistrohet kurrë.' },
]

function go(id) { document.getElementById(id)?.scrollIntoView({ behavior: 'smooth' }) }
function toTop() { window.scrollTo({ top: 0, behavior: 'smooth' }) }
function join() {
  const value = code.value.replace(/\s/g, '').toUpperCase()
  codeError.value = value.length < 4 ? 'Shkruani kodin që shfaq mësuesi në ekran.' : ''
  if (!codeError.value) router.push(`/student/join/${encodeURIComponent(value)}`)
}
</script>

<style scoped>
.page { background: var(--z-paper); color: var(--z-ink); font-size: 1.0625rem; line-height: 1.55; }
.wrap { width: 100%; max-width: 1200px; margin: 0 auto; padding-inline: 32px; }
.ink { background: var(--z-ink) !important; color: var(--z-paper) !important; }

.nav { position: sticky; top: 0; z-index: 10; background: var(--z-paper); }
.nav__in { display: flex; align-items: center; gap: 32px; height: 72px; }
.nav__brand { display: inline-flex; align-items: center; gap: 10px; color: inherit; text-decoration: none; font: 750 1.25rem/1 var(--z-display); }
.nav__brand img { border-radius: 9px; }
.nav__links { display: flex; gap: 28px; margin-right: auto; }
.nav__links a, .foot a { color: var(--z-soft); text-decoration: none; font-weight: 550; font-size: 1rem; }
.nav__links a:hover, .foot a:hover { color: var(--z-ink); }
.nav__actions { display: flex; align-items: center; gap: 6px; }

h1 { font: 700 clamp(2.5rem, 6vw, 4.75rem)/1.02 var(--z-display); letter-spacing: -.035em; max-width: 14em; margin: 0; text-wrap: balance; }
h2 { font: 700 clamp(1.875rem, 3.6vw, 2.875rem)/1.1 var(--z-display); letter-spacing: -.025em; margin: 0 0 16px; text-wrap: balance; }
h3 { font: 650 1.25rem/1.3 var(--z-display); margin: 0 0 6px; }
.lead { color: var(--z-soft); font-size: 1.125rem; max-width: 60ch; margin-bottom: 12px !important; }

.hero { padding-block: 72px 0; }
.hero__lead { color: var(--z-soft); font-size: clamp(1.125rem, 1.7vw, 1.375rem); max-width: 34em; margin: 22px 0 32px !important; }
.hero__stage { margin-top: 56px; }
.join { display: inline-flex; align-items: center; gap: 12px; padding: 8px 8px 8px 22px; background: var(--z-raised); border: 1px solid var(--z-line); border-radius: 999px; }
.join:focus-within { border-color: var(--z-blue); box-shadow: 0 0 0 3px var(--z-wash); }
.join label { font-weight: 600; font-size: 1rem; white-space: nowrap; }
.join input { width: 8.5em; height: 44px; border: 0; outline: 0; background: none; color: inherit; font: 700 1.125rem/1 var(--z-body); letter-spacing: .14em; text-transform: uppercase; }
.join input::placeholder { color: var(--z-soft); opacity: .6; }
.join__error { color: rgb(var(--v-theme-error)); margin-top: 10px !important; }

.block { padding-block: 112px; scroll-margin-top: 40px; }
.block--raised { background: var(--z-raised); }
.steps { list-style: none; counter-reset: step; display: grid; grid-template-columns: repeat(3, 1fr); gap: 40px; margin: 40px 0 0; padding: 0; }
.steps li { counter-increment: step; border-top: 2px solid var(--z-ink); padding-top: 18px; }
.steps h3::before { content: counter(step) '. '; }
.steps p { color: var(--z-soft); }

.roles { margin: 48px 0 0; }
.roles > div { display: grid; grid-template-columns: 1fr 1fr 2fr; gap: 24px; padding: 22px 0; border-top: 1px solid var(--z-line); }
.roles dt { font: 650 1.375rem/1.3 var(--z-display); }
.roles dd { margin: 0; }
.roles__how { color: var(--z-soft); }

.after { display: grid; grid-template-columns: 1fr 1.05fr; gap: 72px; align-items: center; }
.paper { background: var(--z-raised); border: 1px solid var(--z-line); border-radius: 4px; padding: 32px 32px 24px; }
.paper__title { font: 650 1.375rem/1.3 var(--z-display); margin-bottom: 18px !important; }
.paper__row { display: grid; grid-template-columns: 56px 1fr; padding: 12px 0; }
.paper__row time { color: var(--z-soft); font-size: .9375rem; font-variant-numeric: tabular-nums; }
.paper__tr { color: var(--z-blue); font-weight: 600; margin-top: 4px !important; }
.paper__files { display: flex; gap: 20px; border-top: 1px solid var(--z-line); margin-top: 16px; padding-top: 16px; font-weight: 600; color: var(--z-soft); }

.block--blue { background: #1257ff; color: #fff; }
.names { font: 600 clamp(1.25rem, 2.5vw, 1.875rem)/1.5 var(--z-display); letter-spacing: -.01em; margin-top: 28px !important; }

.faq { display: grid; grid-template-columns: 1fr 1.6fr; gap: 48px; }
.faq details { border-bottom: 1px solid var(--z-line); }
.faq summary { display: flex; justify-content: space-between; align-items: center; gap: 16px; padding: 20px 0; cursor: pointer; font-weight: 650; font-size: 1.125rem; list-style: none; }
.faq summary::-webkit-details-marker { display: none; }
.faq details[open] summary .v-icon { transform: rotate(180deg); }
.faq details p { color: var(--z-soft); padding: 0 40px 22px 0; }

.foot { border-top: 1px solid var(--z-line); }
.foot__in { display: flex; flex-wrap: wrap; align-items: center; gap: 16px 32px; padding-block: 28px; }
.foot nav a { padding: 10px 0; }
.foot nav { display: flex; flex-wrap: wrap; gap: 0 24px; margin-right: auto; }

@media (max-width: 960px) {
  .nav__links { display: none; }
  .nav__in { justify-content: space-between; }
  .steps, .after, .faq { grid-template-columns: 1fr; gap: 32px; }
  .faq { gap: 12px; }
  .block { padding-block: 80px; }
}
@media (max-width: 600px) {
  .wrap { padding-inline: 20px; }
  .nav__in { height: 64px; }
  .hero { padding-top: 36px; }
  .hero__lead { margin: 16px 0 24px !important; }
  .hero__stage { margin-top: 32px; margin-inline: -8px; }
  .join { display: grid; grid-template-columns: auto 1fr; border-radius: 20px; padding: 10px 10px 10px 18px; }
  .join input { width: 100%; }
  .join .v-btn { grid-column: 1 / -1; margin-left: -8px; }
  .block { padding-block: 64px; }
  .roles > div { grid-template-columns: 1fr; gap: 4px; padding: 18px 0; }
  .paper { padding: 22px 20px; }
}
</style>
