import { reactive, ref } from 'vue'

/**
 * 列表页通用逻辑：分页、加载、查询、重置。
 * 所有列表都走后端分页（需求：列表必须有分页且保留页码与每页条数）。
 */
export function useTable(fetcher, initial = {}) {
  const rows = ref([])
  const total = ref(0)
  const loading = ref(false)
  const query = reactive({ page: 1, size: 10, ...initial })

  async function load() {
    loading.value = true
    try {
      const res = await fetcher({ ...query })
      const data = res.data || {}
      rows.value = data.records || []
      total.value = data.total || 0
    } finally {
      loading.value = false
    }
  }

  function search() {
    query.page = 1
    return load()
  }

  function reset() {
    Object.keys(query).forEach((k) => {
      if (k !== 'page' && k !== 'size') query[k] = initial[k] ?? ''
    })
    query.page = 1
    return load()
  }

  function onSizeChange(size) {
    query.size = size
    query.page = 1
    load()
  }

  function onPageChange(page) {
    query.page = page
    load()
  }

  return { rows, total, loading, query, load, search, reset, onSizeChange, onPageChange }
}
