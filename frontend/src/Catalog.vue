<script setup>
import { watch, ref, computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { Search, RotateCcw } from 'lucide-vue-next'
import { api, session, statuses } from './store'
import Cards from './Cards.vue'
const props = defineProps({ manage: Boolean }),
  router = useRouter(),
  route = useRoute(),
  lost = computed(() => route.path === '/lost')
const defaults = {
  q: '',
  categoryId: '',
  dynasty: '',
  status: '',
  sort: props.manage ? 'latest' : 'featured',
  page: 1,
}
const filters = ref({ ...defaults }),
  rows = ref([]),
  total = ref(0),
  busy = ref(false),
  failed = ref(false)
let serial = 0
async function load() {
  const serialId = ++serial
  busy.value = true
  failed.value = false
  try {
    const res = await api.get('/relics', {
      params: {
        ...filters.value,
        lost: props.manage || lost.value,
        status: lost.value ? '流失' : filters.value.status,
        size: props.manage ? 10 : 12,
      },
    })
    if (serial !== serialId) return
    rows.value = res.records
    total.value = res.total
    if (res.total > 0 && !rows.value.length) apply(1)
  } catch {
    failed.value = true
  } finally {
    if (serial === serialId) busy.value = false
  }
}
function apply(page = 1) {
  filters.value.page = page
  if (props.manage) {
    load()
    return
  }
  const query = Object.fromEntries(Object.entries(filters.value).filter(([k, v]) => v !== defaults[k]))
  if (router.resolve({ path: route.path, query }).fullPath === route.fullPath) load()
  else router.replace({ path: route.path, query })
}
function reset() {
  filters.value = { ...defaults }
  apply()
}
watch(
  () => route.fullPath,
  () => {
    if (!props.manage) {
      const q = route.query
      filters.value = {
        q: String(q.q || ''),
        dynasty: String(q.dynasty || ''),
        status: String(q.status || ''),
        sort: String(q.sort || defaults.sort),
        categoryId: Number(q.categoryId) || '',
        page: Math.max(1, Number(q.page) || 1),
      }
    }
    load()
  },
  { immediate: true },
)
defineExpose({ load })
</script>
<template>
  <section :class="manage ? 'manage-list' : 'wrap page'">
    <template v-if="!manage">
      <h2>
        <i class="ornament" />
        {{ lost ? '流失文物' : '馆藏文物' }}
      </h2>
    </template>
    <form class="filters" @submit.prevent="apply()">
      <el-input
        v-model="filters.q"
        placeholder="搜索名称或编号"
        clearable
        @clear="apply()"
        maxlength="80"
        :prefix-icon="Search"
      />
      <el-select v-model="filters.categoryId" placeholder="文物类别" clearable @change="apply()">
        <el-option v-for="c in session.categories" :key="c.id" :value="c.id" :label="c.name" />
      </el-select>
      <el-select v-model="filters.dynasty" placeholder="年代" clearable @change="apply()">
        <el-option v-for="d in session.overview.dynasties" :key="d.label" :value="d.label" />
      </el-select>
      <el-select v-if="!lost" v-model="filters.status" placeholder="状态" clearable @change="apply()">
        <el-option v-for="s in statuses.slice(0, manage ? 4 : 3)" :key="s" :value="s" />
      </el-select>
      <el-button type="primary" native-type="submit">查询</el-button>
      <el-button :icon="RotateCcw" @click="reset">重置</el-button>
    </form>
    <div class="row between results">
      <span>共 {{ total }} 件文物</span>
      <el-select v-model="filters.sort" @change="apply()">
        <el-option
          v-for="(label, value) in {
            featured: '精选优先',
            latest: '最新录入',
            name: '名称排序',
            code: '编号排序',
          }"
          :key="value"
          :label="label"
          :value="value"
        />
      </el-select>
    </div>
    <div v-loading="busy">
      <el-empty v-if="failed" description="加载失败"><el-button @click="load">重试</el-button></el-empty>
      <el-empty v-else-if="!rows.length && !busy" description="没有符合条件的文物">
        <el-button @click="reset">清空筛选</el-button>
      </el-empty>
      <slot v-else :rows="rows"><Cards :items="rows" /></slot>
    </div>
    <el-pagination
      hide-on-single-page
      layout="prev,pager,next"
      :pager-count="5"
      :current-page="filters.page"
      :total="total"
      :page-size="manage ? 10 : 12"
      @current-change="apply"
    />
  </section>
</template>
