import { onBeforeUnmount, onMounted, ref } from 'vue'

/** 响应式断点判断：表格列折叠等需要按视口条件渲染的场景使用 */
export function useIsMobile(breakpoint = 720) {
  const isMobile = ref(typeof window !== 'undefined' && window.innerWidth <= breakpoint)
  const update = () => { isMobile.value = window.innerWidth <= breakpoint }
  onMounted(() => {
    update()
    window.addEventListener('resize', update)
  })
  onBeforeUnmount(() => window.removeEventListener('resize', update))
  return isMobile
}
