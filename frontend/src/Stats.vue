<script setup>
import { computed, ref, onMounted, onUnmounted } from 'vue'
import { session, refresh } from './store'
import { Maximize, Minimize, RefreshCw } from 'lucide-vue-next'
const board = ref(),
  full = ref(false),
  stats = computed(() => session.overview)
const total = computed(() => stats.value.statuses.reduce((sum, b) => sum + b.amount, 0))
const colors = ['#973e2b', '#567769', '#ac864b', '#7a6b5e', '#445e6b', '#9a7477']
const ring = computed(() => {
  let sum = 0
  return (
    'conic-gradient(' +
    stats.value.categories
      .map((b, i) => {
        let start = sum
        sum += (b.amount / total.value) * 100
        return `${colors[i % 6]} ${start}% ${sum}%`
      })
      .join(',') +
    ')'
  )
})
function toggle() {
  if (document.fullscreenElement) document.exitFullscreen()
  else board.value.requestFullscreen()
}
function track() {
  full.value = !!document.fullscreenElement
}
onMounted(() => {
  refresh()
  document.addEventListener('fullscreenchange', track)
})
onUnmounted(() => document.removeEventListener('fullscreenchange', track))
</script>
<template>
  <section ref="board" class="board">
    <div class="wrap page">
      <div class="row between">
        <h2>
          <i class="ornament" />
          馆藏数据大屏
        </h2>
        <div class="row">
          <button aria-label="刷新" @click="refresh"><RefreshCw /></button>
          <button aria-label="全屏" @click="toggle">
            <Minimize v-if="full" />
            <Maximize v-else />
          </button>
        </div>
      </div>
      <div class="numbers">
        <div>
          <span>档案总数</span>
          <b>{{ total }}</b>
        </div>
        <div v-for="a in stats.statuses" :key="a.label">
          <span>{{ a.label }}</span>
          <b>{{ a.amount }}</b>
        </div>
      </div>
      <div v-if="total" class="charts">
        <section>
          <h3>文物类别分布</h3>
          <div class="ring" :style="{ background: ring }">
            <div>{{ stats.categories.length }} 类</div>
          </div>
          <div class="legend">
            <span v-for="(a, i) in stats.categories" :key="a.label">
              <i :style="{ background: colors[i % 6] }" />
              {{ a.label }}　{{ a.amount }}
            </span>
          </div>
        </section>
        <section>
          <h3>年代分布</h3>
          <div class="bar" v-for="a in stats.dynasties" :key="a.label">
            <span>{{ a.label }}</span>
            <div><i :style="{ width: (100 * a.amount) / stats.dynasties[0].amount + '%' }" /></div>
            {{ a.amount }}
          </div>
        </section>
      </div>
      <el-empty v-else description="暂无档案" />
    </div>
  </section>
</template>
