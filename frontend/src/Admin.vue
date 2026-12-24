<script setup>
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from 'lucide-vue-next'
import { api, session, category, isAdmin, refresh, statuses, logout, loginOpen } from './store'
import Catalog from './Catalog.vue'
const tab = ref('relics'),
  list = ref(),
  users = ref([]),
  dialog = ref(false),
  form = ref({}),
  saving = ref(false),
  processing = ref(false),
  router = useRouter()
const labels = { relics: '文物档案', categories: '文物类别', users: '用户账号' }
const fields = {
  name: ['文物名称', 80],
  code: ['档案编号', 40],
  dynasty: ['年代', 32],
  material: ['材质', 80],
  location: ['收藏地点', 100],
  dimensions: ['尺寸', 80],
}
async function reload() {
  await refresh()
  if (tab.value === 'users') users.value = await api.get('/users')
  else if (tab.value === 'relics') list.value?.load()
}
watch(tab, reload)
function edit(row) {
  form.value = row
    ? { ...row }
    : {
        relics: { status: '在库', featured: 0, description: '', dimensions: '' },
        users: { enabled: true, authority: 'VISITOR' },
        categories: {},
      }[tab.value]
  if (tab.value === 'users' && form.value.authority !== 'ADMIN') form.value.authority = 'VISITOR'
  dialog.value = true
}
async function upload(e) {
  const file = e.target.files[0]
  if (!file) return
  e.target.value = ''
  if (!['image/png', 'image/jpeg', 'image/webp'].includes(file.type) || file.size > 12000000)
    return ElMessage.error('请选择不超过 12 MB 的 JPG、PNG 或 WebP 图片')
  processing.value = true
  try {
    const img = await createImageBitmap(file)
    const scale = Math.min(1, 1440 / Math.max(img.width, img.height))
    const canvas = document.createElement('canvas')
    canvas.width = img.width * scale
    canvas.height = img.height * scale
    canvas.getContext('2d').drawImage(img, 0, 0, canvas.width, canvas.height)
    img.close()
    const url = canvas.toDataURL('image/webp', 0.86)
    if (url.length > 1900000) return ElMessage.error('图片过大，请缩小后重试')
    form.value.image = url
  } catch {
    ElMessage.error('图片无法读取')
  } finally {
    processing.value = false
  }
}
async function save() {
  if (saving.value || processing.value) return
  const a = form.value,
    id = a.id
  if (tab.value === 'relics' && (!a.image || !a.categoryId))
    return ElMessage.warning('请选择类别并上传文物图片')
  saving.value = true
  try {
    if (id) await api.put(`/${tab.value}/${id}`, a)
    else await api.post('/' + tab.value, a)
    dialog.value = false
    ElMessage.success('保存成功')
    if (tab.value === 'users' && id === session.user.id) {
      logout()
      router.push('/')
      loginOpen.value = true
      return
    }
    await reload()
  } catch {
  } finally {
    saving.value = false
  }
}
async function remove(a) {
  try {
    await ElMessageBox.confirm(`确认删除「${a.name}」？`, '删除确认', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
    await api.delete(`/${tab.value}/${a.id}`)
    ElMessage.success('已删除')
    await reload()
  } catch {}
}
</script>
<template>
  <section v-if="isAdmin" class="wrap page admin">
    <div class="row between">
      <h2>
        <i class="ornament" />
        管理中心
      </h2>
      <el-button type="primary" :icon="Plus" @click="edit()">新增{{ labels[tab] }}</el-button>
    </div>
    <el-tabs v-model="tab">
      <el-tab-pane name="relics" label="文物档案" />
      <el-tab-pane v-if="isAdmin" name="categories" label="分类维护" />
      <el-tab-pane v-if="isAdmin" name="users" label="用户管理" />
    </el-tabs>
    <Catalog v-if="tab === 'relics'" ref="list" manage v-slot="{ rows }">
      <el-table :data="rows" row-key="id">
        <el-table-column label="图片" width="82">
          <template #default="{ row }"><img class="thumb" :src="row.image" alt="" /></template>
        </el-table-column>
        <el-table-column prop="code" label="档案编号" min-width="115" />
        <el-table-column label="文物名称" min-width="175">
          <template #default="{ row }">
            <router-link :to="`/item/${row.id}`">{{ row.name }}</router-link>
          </template>
        </el-table-column>
        <el-table-column label="类别" min-width="100">
          <template #default="{ row }">{{ category(row.categoryId) }}</template>
        </el-table-column>
        <el-table-column prop="dynasty" label="年代" />
        <el-table-column prop="material" label="材质" min-width="105" />
        <el-table-column prop="status" label="状态" />
        <el-table-column label="操作" fixed="right" :width="isAdmin ? 122 : 75">
          <template #default="{ row }">
            <el-button link type="primary" @click="edit(row)">编辑</el-button>
            <el-button v-if="isAdmin" link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </Catalog>
    <el-table v-if="isAdmin && tab === 'categories'" :data="session.categories">
      <el-table-column prop="id" label="编号" />
      <el-table-column prop="name" label="类别名称" />
      <el-table-column label="档案数">
        <template #default="{ row }">
          {{ session.overview.categories.find((b) => b.label === row.name)?.amount || 0 }}
        </template>
      </el-table-column>
      <el-table-column label="操作" width="125">
        <template #default="{ row }">
          <el-button link type="primary" @click="edit(row)">编辑</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-table v-if="isAdmin && tab === 'users'" :data="users">
      <el-table-column prop="username" label="用户名" />
      <el-table-column prop="nickname" label="昵称" />
      <el-table-column label="角色">
        <template #default="{ row }">{{ row.authority === 'ADMIN' ? '管理员' : '普通游客' }}</template>
      </el-table-column>
      <el-table-column label="状态">
        <template #default="{ row }">{{ row.enabled ? '正常' : '已停用' }}</template>
      </el-table-column>
      <el-table-column label="操作">
        <template #default="{ row }">
          <el-button type="primary" link @click="edit(row)">编辑</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-dialog
      v-model="dialog"
      :title="(form.id ? '编辑' : '新增') + labels[tab]"
      :width="tab === 'relics' ? '700px' : '440px'"
      top="5vh"
      destroy-on-close
    >
      <form class="stack" @submit.prevent="save">
        <template v-if="tab === 'relics'">
          <div class="pair">
            <label v-for="([name, length], k) in fields" :key="k">
              {{ name }}
              <el-input v-model.trim="form[k]" :required="k !== 'dimensions'" :maxlength="length" />
            </label>
            <label>
              文物类别
              <el-select v-model="form.categoryId">
                <el-option v-for="c in session.categories" :key="c.id" :value="c.id" :label="c.name" />
              </el-select>
            </label>
            <label>
              档案状态
              <el-select v-model="form.status">
                <el-option v-for="s in statuses" :key="s" :value="s" />
              </el-select>
            </label>
          </div>
          <label>
            文物简介
            <el-input v-model="form.description" type="textarea" :rows="3" maxlength="3000" />
          </label>
          <div class="row">
            <label>
              精选排序（高分优先）
              <el-input-number v-model="form.featured" :min="0" :max="99" :precision="0" />
            </label>
            <label>
              文物图片
              <input type="file" accept="image/jpeg,image/png,image/webp" @change="upload" />
            </label>
            <img v-if="form.image" class="thumb" :src="form.image" alt="预览" />
          </div>
        </template>
        <label v-if="tab === 'categories'">
          类别名称
          <el-input v-model.trim="form.name" maxlength="32" required />
        </label>
        <template v-if="tab === 'users'">
          <label>
            用户名
            <el-input
              v-model.trim="form.username"
              pattern="[A-Za-z0-9_.\-]{3,40}"
              placeholder="3 至 40 位字母、数字、点、下划线或短横线"
              required
            />
          </label>
          <label>
            昵称
            <el-input v-model.trim="form.nickname" maxlength="40" required />
          </label>
          <label>
            密码
            <el-input
              type="password"
              show-password
              autocomplete="new-password"
              v-model="form.password"
              minlength="10"
              maxlength="72"
              :required="!form.id"
              :placeholder="form.id ? '留空保留原密码' : '至少 10 个字符'"
            />
          </label>
          <label>
            角色
            <el-select v-model="form.authority">
              <el-option label="管理员" value="ADMIN" />
              <el-option label="普通游客" value="VISITOR" />
            </el-select>
          </label>
          <label>
            启用账号
            <el-switch v-model="form.enabled" />
          </label>
        </template>
        <div class="actions">
          <el-button @click="dialog = false">取消</el-button>
          <el-button native-type="submit" type="primary" :loading="saving || processing">保存</el-button>
        </div>
      </form>
    </el-dialog>
  </section>
</template>
