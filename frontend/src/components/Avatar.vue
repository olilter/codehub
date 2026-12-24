<template>
  <span class="avatar" :style="{ width: size + 'px', height: size + 'px', background: color, fontSize: size * 0.42 + 'px' }">
    {{ letter }}
  </span>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  name: { type: String, default: '?' },
  size: { type: Number, default: 32 }
})

const palette = ['#2563eb', '#7c3aed', '#db2777', '#ea580c', '#059669', '#0891b2', '#4f46e5', '#b91c1c', '#ca8a04', '#0d9488']

const letter = computed(() => (props.name || '?').trim().charAt(0).toUpperCase())
const color = computed(() => {
  let h = 0
  for (const ch of props.name || '') h = (h * 31 + ch.charCodeAt(0)) >>> 0
  return palette[h % palette.length]
})
</script>