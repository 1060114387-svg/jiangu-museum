<script setup>
import { ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ZoomIn, ChevronRight } from 'lucide-vue-next'
import { api, category } from './store'
import Cards from './Cards.vue'
const route = useRoute(),
  item = ref(null),
  similar = ref([]),
  failed = ref(false),
  zoom = ref(false)
watch(
  () => route.params.id,
  async (id) => {
    if (!id) return
    failed.value = false
    item.value = null
    similar.value = []
    try {
      const a = await api.get('/relics/' + id)
      item.value = a
      similar.value = (
        await api.get('/relics', { params: { categoryId: a.categoryId, size: 5 } })
      ).records
        .filter((b) => b.id !== a.id)
        .slice(0, 4)
    } catch {
      failed.value = true
    }
  },
  { immediate: true },
)
</script>
<template>
  <section class="wrap page">
    <template v-if="item">
      <div class="crumb">
        <router-link to="/">首页</router-link>
        <ChevronRight />
        <router-link :to="item.status === '流失' ? '/lost' : '/collection'">
          {{ item.status === '流失' ? '流失文物' : '馆藏文物' }}
        </router-link>
        <ChevronRight />
        {{ item.name }}
      </div>
      <div class="detail">
        <button class="photo" @click="zoom = true" aria-label="放大文物照片">
          <img :src="item.image" :alt="item.name" />
          <span><ZoomIn /></span>
        </button>
        <article>
          <small>{{ item.code }}</small>
          <h2>{{ item.name }}</h2>
          <dl>
            <template
              v-for="(v, k) in {
                年代: item.dynasty,
                类别: category(item.categoryId),
                材质: item.material,
                尺寸: item.dimensions,
                收藏地点: item.location,
                档案状态: item.status,
              }"
              :key="k"
            >
              <dt>{{ k }}</dt>
              <dd>{{ v || '未记录' }}</dd>
            </template>
          </dl>
          <p>{{ item.description }}</p>
        </article>
      </div>
      <el-image-viewer v-if="zoom" :url-list="[item.image]" hide-on-click-modal @close="zoom = false" />
      <div v-if="similar.length" class="showcase">
        <div class="section-head">
          <h2>
            <i class="ornament" />
            同类文物
          </h2>
        </div>
        <Cards :items="similar" />
      </div>
    </template>
    <el-empty v-else-if="failed" description="档案不存在或服务异常">
      <router-link to="/collection">返回馆藏</router-link>
    </el-empty>
  </section>
</template>
