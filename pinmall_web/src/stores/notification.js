import { defineStore } from 'pinia'
import { ref } from 'vue'
import { getUnreadCount } from '@/api/notification'

export const useNotificationStore = defineStore('notification', () => {
  const unreadCount = ref(0)

  async function fetchUnreadCount() {
    try {
      unreadCount.value = (await getUnreadCount()) || 0
    } catch (e) {
      unreadCount.value = 0
    }
  }

  return { unreadCount, fetchUnreadCount }
})
