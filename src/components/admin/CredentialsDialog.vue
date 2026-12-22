<template>
  <v-dialog v-model="open" max-width="480" persistent>
    <v-card v-if="credentials" class="pa-2">
      <v-card-title class="text-h6 font-weight-bold">Dërgojani {{ credentials.user.fullName }}</v-card-title>
      <v-card-text>
        <dl class="creds">
          <dt>Faqja</dt><dd>{{ loginUrl }}</dd>
          <dt>Email</dt><dd>{{ credentials.user.email }}</dd>
          <dt>Fjalëkalimi i përkohshëm</dt><dd class="creds__pass">{{ credentials.temporaryPassword }}</dd>
        </dl>
        <p class="z-soft text-body-2 mt-4">
          Fjalëkalimi shfaqet vetëm tani. Në hyrjen e parë do t'i kërkohet ta ndryshojë. Nëse humbet, krijoni një të ri nga lista.
        </p>
      </v-card-text>
      <v-card-actions class="px-6 pb-4">
        <v-btn variant="text" @click="open = false">Mbyll</v-btn>
        <v-spacer />
        <v-btn color="primary" variant="flat" class="px-5" :prepend-icon="copied ? 'mdi-check' : 'mdi-content-copy'" @click="copy">
          {{ copied ? 'U kopjua' : 'Kopjo mesazhin' }}
        </v-btn>
      </v-card-actions>
      <p v-if="copyFailed" class="text-error text-body-2 px-6 pb-4">Kopjimi nuk u lejua. Zgjidheni tekstin me dorë.</p>
    </v-card>
  </v-dialog>
</template>

<script setup>
import { ref, watch } from 'vue'

const open = defineModel({ type: Boolean })
const props = defineProps({ credentials: Object })
const copied = ref(false)
const copyFailed = ref(false)
const loginUrl = `${window.location.origin}${window.location.pathname}#/login`

watch(open, () => { copied.value = false; copyFailed.value = false })

async function copy() {
  const { user, temporaryPassword } = props.credentials
  try {
    await navigator.clipboard.writeText(
      `Llogaria juaj në ZANA\n\nHyni te: ${loginUrl}\nEmail: ${user.email}\nFjalëkalimi i përkohshëm: ${temporaryPassword}\n\nNë hyrjen e parë do t'ju kërkohet ta ndryshoni.`)
    copied.value = true
  } catch {
    copyFailed.value = true
  }
}
</script>

<style scoped>
.creds { margin: 0; padding: 16px 18px; border: 1px solid var(--z-line); border-radius: 12px; background: var(--z-paper); }
.creds dt { color: var(--z-soft); font-size: .8125rem; }
.creds dd { margin: 0 0 12px; overflow-wrap: anywhere; user-select: all; }
.creds dd:last-child { margin: 0; }
.creds__pass { font-size: 1.375rem; font-weight: 700; letter-spacing: .06em; }
</style>
