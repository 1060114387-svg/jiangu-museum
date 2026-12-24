<script setup>
import { category } from './store'
import { ArrowUpRight } from 'lucide-vue-next'
defineProps({ items: Array })
</script>
<template>
  <div class="cards">
    <router-link class="card" v-for="a in items" :key="a.id" :to="`/item/${a.id}`">
      <div class="photo">
        <img :src="a.image" :alt="a.name" loading="lazy" />
        <span><ArrowUpRight :size="18" /></span>
      </div>
      <h3>{{ a.name }}</h3>
      <div class="subtitle">
        {{ a.dynasty }}
        <i />
        {{ category(a.categoryId) }}
      </div>
    </router-link>
  </div>
</template>
