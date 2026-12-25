import { useRouter } from 'vue-router'

export function useBack(fallback) {
  const router = useRouter()
  return () => {
    if (window.history.state?.back) router.back()
    else router.replace(fallback)
  }
}
