import { getProfile } from '../api/user'
import { useUserStore } from '../store/user'

// Only a fresh server response grants access, never a role from localStorage.
export async function checkAdmin() {
  const user = useUserStore()
  const token = user.token
  if (!token) return false
  const profile = await getProfile()
  if (token !== user.token) return false
  user.setUser(profile)
  return user.isAdmin
}
