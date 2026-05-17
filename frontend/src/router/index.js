import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth.js'

const routes = [
  { path: '/login', component: () => import('../views/LoginView.vue'), meta: { public: true } },
  { path: '/', component: () => import('../views/DashboardView.vue') },
  { path: '/tickets', component: () => import('../views/TicketsView.vue') },
  { path: '/groups', component: () => import('../views/GroupsView.vue') },
  { path: '/agents', component: () => import('../views/AgentsView.vue') },
  { path: '/phonebook', component: () => import('../views/PhonebookView.vue') },
  { path: '/reports', component: () => import('../views/ReportsView.vue') },
]

const router = createRouter({ history: createWebHistory(), routes })
router.beforeEach((to) => {
  const auth = useAuthStore()
  if (!to.meta.public && !auth.isLoggedIn) return '/login'
  if (to.path === '/login' && auth.isLoggedIn) return '/'
})
export default router
