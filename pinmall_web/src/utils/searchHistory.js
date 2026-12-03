const KEY = 'pinmall_search_history'
const MAX = 10

export function getSearchHistory() {
  try {
    const list = JSON.parse(localStorage.getItem(KEY) || '[]')
    return Array.isArray(list) ? list : []
  } catch (e) {
    return []
  }
}

export function addSearchHistory(keyword) {
  const value = String(keyword || '').trim()
  if (!value) return
  const list = getSearchHistory().filter((item) => item !== value)
  list.unshift(value)
  localStorage.setItem(KEY, JSON.stringify(list.slice(0, MAX)))
}

export function clearSearchHistory() {
  localStorage.removeItem(KEY)
}
