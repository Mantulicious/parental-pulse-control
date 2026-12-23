<script setup lang="ts">
import { onMounted, onUnmounted, ref, watch } from 'vue'

// Our own drawing, so there are no image rights to clear. It beats at the live rate and is still without one.
const props = defineProps<{ bpm: number | null; state: 'unavailable' | 'normal' | 'warning' | 'maximum' }>()

const heart = ref<SVGGElement | null>(null)
let beat: Animation | undefined

// One animation whose speed follows the rate, so a new reading does not restart the beat.
function sync() {
  if (!beat) return
  if (props.bpm === null) return beat.cancel()
  beat.updatePlaybackRate(props.bpm / 60)
  beat.play()
}

onMounted(() => {
  if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return
  beat = heart.value!.animate(
    [
      { transform: 'scale(1)' }, { transform: 'scale(1.09)', offset: 0.12 }, { transform: 'scale(1)', offset: 0.26 },
      { transform: 'scale(1.04)', offset: 0.38 }, { transform: 'scale(1)', offset: 0.55 }, { transform: 'scale(1)' },
    ],
    { duration: 1000, iterations: Infinity },
  )
  beat.cancel()
  sync()
})
onUnmounted(() => beat?.cancel())
watch(() => props.bpm, sync)
</script>

<template>
  <svg :class="['heart', state]" viewBox="0 0 200 200" aria-hidden="true">
    <defs>
      <linearGradient id="heart-fill" x1="0" y1="0" x2="1" y2="1">
        <stop offset="0" class="stop-a" />
        <stop offset="1" class="stop-b" />
      </linearGradient>
    </defs>
    <g ref="heart" class="body">
      <!-- vessels -->
      <path class="vessel" d="M72 74 V30" />
      <path class="vessel wide" d="M98 74 C96 30 120 18 136 32 C146 41 144 54 144 62" />
      <path class="vessel" d="M112 30 L108 14 M126 27 L130 12" />
      <path class="vessel" d="M108 76 C112 56 136 52 162 56" />
      <!-- muscle -->
      <path
        fill="url(#heart-fill)"
        d="M62 72 C78 60 100 66 108 76 C124 60 160 66 164 98 C168 134 136 170 108 186 C74 172 42 146 38 112 C35 92 46 78 62 72 Z"
      />
      <!-- surface arteries -->
      <path class="artery" d="M108 78 C100 104 112 128 98 150 C94 158 96 166 104 176" />
      <path class="artery" d="M103 110 C88 114 74 126 70 142 M106 132 C122 134 138 126 146 112" />
    </g>
  </svg>
</template>

<style scoped>
.heart {
  --a: #6fa8ff;
  --b: #7b4dff;
  display: block;
  width: min(100%, 11rem);
  margin: 0 auto;
  overflow: visible;
  filter: drop-shadow(0 0 1.25rem var(--b));
}
.warning { --a: #ffd36e; --b: #ff7a1a; }
.maximum { --a: #ff8fa3; --b: #e0103c; }
.unavailable { --a: #8b8d98; --b: #4a4c57; filter: none; }
.stop-a { stop-color: var(--a); }
.stop-b { stop-color: var(--b); }
.body { transform-origin: 100px 115px; }
.vessel { fill: none; stroke: var(--b); stroke-width: 12; stroke-linecap: round; opacity: 0.85; }
.wide { stroke-width: 18; }
.artery { fill: none; stroke: #fff; stroke-width: 2.5; stroke-linecap: round; opacity: 0.45; }
</style>
