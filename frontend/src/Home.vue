<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { ArrowRight, ChevronLeft, ChevronRight } from 'lucide-vue-next'
import { api, session, category } from './store'
import Cards from './Cards.vue'
const slides = ref([]),
  current = ref(0),
  featured = computed(() => slides.value[current.value]),
  filter = ref(''),
  lost = ref([]),
  error = ref(false),
  loading = ref(true)
const items = ref([])
let sequence = 0
watch(filter, async (id) => {
  const requestId = ++sequence
  if (!id) {
    items.value = slides.value
    return
  }
  try {
    const result = await api.get('/relics', { params: { size: 4, categoryId: id } })
    if (sequence === requestId) items.value = result.records
  } catch {
    if (sequence === requestId) filter.value = ''
  }
})
const tabs = computed(() =>
  session.categories
    .filter((c) => session.overview.categories.some((b) => b.label === c.name))
    .slice(0, 4),
)
const count = computed(() => Math.min(slides.value.length, 3))
function change(i) {
  current.value = (i + count.value) % count.value
}
async function load() {
  error.value = false
  try {
    const [a, b] = await Promise.all([
      api.get('/relics', { params: { size: 4 } }),
      api.get('/relics', { params: { lost: true, status: '流失', size: 4 } }),
    ])
    slides.value = a.records
    items.value = a.records
    lost.value = b.records
  } catch {
    error.value = true
  } finally {
    loading.value = false
  }
}
onMounted(load)
</script>
<template>
  <section class="hero" v-if="featured">
    <div class="wrap stage">
      <div class="hero-copy" :key="featured.id">
        <div class="eyebrow">
          <span class="flourish" />
          馆藏珍品
          <span class="flourish reverse" />
        </div>
        <h1 :class="{ long: featured.name.length > 7 }">{{ featured.name }}</h1>
        <div class="meta">
          <span>{{ featured.dynasty }}</span>
          <i />
          {{ category(featured.categoryId) }}
          <i />
          {{ featured.dimensions || featured.material }}
        </div>
        <router-link class="cta" :to="`/item/${featured.id}`">
          查看详情
          <ArrowRight :size="20" />
        </router-link>
      </div>
      <router-link class="display" :to="`/item/${featured.id}`" :aria-label="featured.name">
        <img :key="featured.id" :src="featured.image" :alt="featured.name" fetchpriority="high" />
      </router-link>
      <div class="pager" v-if="count > 1">
        <button aria-label="上一件" @click="change(current - 1)"><ChevronLeft /></button>
        <b>0{{ current + 1 }}</b>
        <div class="progress">
          <button
            v-for="i in count"
            :key="i"
            :aria-label="'第' + i + '件'"
            :class="{ on: current === i - 1 }"
            @click="change(i - 1)"
          />
        </div>
        <span>0{{ count }}</span>
        <button aria-label="下一件" @click="change(current + 1)"><ChevronRight /></button>
      </div>
    </div>
  </section>
  <section v-else-if="loading" class="hero"><div class="stage" /></section>
  <section v-else-if="error" class="wrap page">
    <el-result title="未能连接馆藏服务">
      <template #extra><el-button @click="load">重新加载</el-button></template>
    </el-result>
  </section>
  <section v-else-if="!slides.length" class="wrap page">
    <el-empty description="暂无馆藏，请登录管理中心录入档案" />
  </section>
  <section v-if="slides.length" class="wrap showcase">
    <div class="section-head">
      <h2>
        <i class="ornament" />
        馆藏精选
      </h2>
      <div class="tabs">
        <button
          v-for="c in [{ id: '', name: '全部' }, ...tabs]"
          :key="c.id"
          :class="{ chosen: filter === c.id }"
          @click="filter = c.id"
        >
          {{ c.name }}
        </button>
      </div>
      <router-link
        :to="{ path: '/collection', query: filter ? { categoryId: filter } : {} }"
        class="more"
      >
        查看全部
        <ArrowRight />
      </router-link>
    </div>
    <Cards :items="items" />
  </section>
  <section v-if="lost.length" class="wrap showcase">
    <div class="section-head">
      <h2>
        <i class="ornament" />
        流失文物
      </h2>
      <router-link to="/lost" class="more">
        查看全部
        <ArrowRight />
      </router-link>
    </div>
    <Cards :items="lost" />
  </section>
</template>
