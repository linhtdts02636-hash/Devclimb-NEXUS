import { createRouter, createWebHistory } from 'vue-router'
import { checkRouteAccess } from './guards/authGuard'
import { checkMaintenanceAccess } from './guards/maintenanceGuard'

export const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', component: () => import('../pages/guest/LandingPage.vue') },
    // Trang changelog công khai: khách chưa đăng nhập vẫn xem được thông báo và ribbon.
    { path: '/announcements', name: 'announcements', component: () => import('../pages/common/AnnouncementPage.vue') },
    { path: '/home', name: 'home', component: () => import('../pages/user/HomePage.vue'), meta: { requiresAuth: true } },
    { path: '/login', component: () => import('../pages/guest/LoginPage.vue'), meta: { guestOnly: true } },
    { path: '/appeal', name: 'appeal', component: () => import('../pages/user/AppealPage.vue'), meta: { requiresAuth: true, allowBanned: true } },
    { path: '/puzzles', name: 'puzzles', component: () => import('../pages/user/PuzzlePage.vue'), meta: { requiresAuth: true } },
    { path: '/puzzles/new', redirect: '/explore/communities' },
    { path: '/community/:name/puzzles/new', name: 'puzzle-create', component: () => import('../pages/user/PuzzleCreatePage.vue'), meta: { requiresAuth: true } },
    { path: '/puzzles/:puzzleId/discussions/:postId', name: 'puzzle-discussion', component: () => import('../pages/user/PuzzleDiscussionDetailPage.vue'), meta: { requiresAuth: true } },
    { path: '/puzzle/:id', name: 'puzzle-solve', component: () => import('../pages/user/PuzzleSolvePage.vue'), meta: { requiresAuth: true } },
    // Trang /communities cũ đã bỏ; giữ chuyển hướng để liên kết đã lưu không bị 404.
    { path: '/communities', redirect: '/explore/communities' },
    { path: '/contests', component: () => import('../pages/user/ContestsPage.vue'), meta: { requiresAuth: true } },
    { path: '/people', component: () => import('../pages/user/PeoplePage.vue'), meta: { requiresAuth: true } },
    { path: '/explore/communities', component: () => import('../pages/user/ExploreCommunitiesPage.vue'), meta: { requiresAuth: true } },
    { path: '/communities/new', component: () => import('../pages/user/CreateCommunityPage.vue'), meta: { requiresAuth: true } },
    { path: '/community/:name', component: () => import('../pages/user/CommunityPage.vue'), meta: { requiresAuth: true } },
    { path: '/community/:name/posts/:postId', name: 'community-post', component: () => import('../pages/user/PostDetailPage.vue'), meta: { requiresAuth: true } },
    { path: '/community/:name/settings', component: () => import('../pages/user/CommunitySettingsPage.vue'), meta: { requiresAuth: true } },
    { path: '/user/:id', name: 'user-profile', component: () => import('../pages/user/UserProfilePage.vue'), meta: { requiresAuth: true } },
    { path: '/settings', name: 'user-settings', component: () => import('../pages/user/UserSettingsPage.vue'), meta: { requiresAuth: true } },
    { path: '/notifications', name: 'notifications', component: () => import('../pages/user/NotificationsPage.vue'), meta: { requiresAuth: true } },
    { path: '/resources/:slug', component: () => import('../pages/user/ResourcePage.vue'), meta: { requiresAuth: true } },
    // Trang admin: authGuard kiểm tra quyền (user_isadmin = true). Posts/Puzzles/Submissions chưa có backend nên dùng trang báo chưa có.
    { path: '/admin/posts', name: 'admin-posts', component: () => import('../pages/admin/AdminPlaceholderPage.vue'), meta: { requiresAdmin: true, adminTitle: 'Posts' } },
    { path: '/admin/puzzles', name: 'admin-puzzles', component: () => import('../pages/admin/AdminPlaceholderPage.vue'), meta: { requiresAdmin: true, adminTitle: 'Puzzles' } },
    { path: '/admin/submissions', name: 'admin-submissions', component: () => import('../pages/admin/AdminPlaceholderPage.vue'), meta: { requiresAdmin: true, adminTitle: 'Submissions' } },
    { path: '/admin', name: 'admin', component: () => import('../pages/admin/AdminPage.vue'), meta: { requiresAdmin: true } },
    { path: '/admin/users', name: 'admin-users', component: () => import('../pages/admin/AdminUsersPage.vue'), meta: { requiresAdmin: true } },
    { path: '/admin/communities', name: 'admin-communities', component: () => import('../pages/admin/AdminCommunitiesPage.vue'), meta: { requiresAdmin: true } },
    { path: '/admin/appeals', name: 'admin-appeals', component: () => import('../pages/admin/AdminAppealsPage.vue'), meta: { requiresAdmin: true } },
    { path: '/admin/reports', name: 'admin-reports', component: () => import('../pages/admin/AdminReportsPage.vue'), meta: { requiresAdmin: true } },
    { path: '/contest', redirect: '/contest/1' },
    { path: '/contests/new', redirect: '/explore/communities' },
    { path: '/community/:name/contests/new', name: 'contest-create', component: () => import('../pages/user/ContestCreatePage.vue'), meta: { requiresAuth: true } },
    { path: '/community/:name/contests/:contestId/edit', name: 'contest-edit', component: () => import('../pages/user/ContestCreatePage.vue'), meta: { requiresAuth: true } },
    { path: '/contest/:id', name: 'contest-detail', component: () => import('../pages/user/ContestDetailPage.vue'), meta: { requiresAuth: true } },
    { path: '/c/:name', redirect: (destination) => `/community/${destination.params.name}` },
    { path: '/c/:name/settings', redirect: (destination) => `/community/${destination.params.name}/settings` },
    // Công khai (không meta) để người dùng bị chặn vì bảo trì vẫn vào được mà không qua authGuard.
    { path: '/maintenance', name: 'maintenance', component: () => import('../pages/common/MaintenancePage.vue') },
    { path: '/:pathMatch(.*)*', name: 'not-found', component: () => import('../pages/common/NotFoundPage.vue') },
  ],
  scrollBehavior(destination) {
    return destination.hash ? { el: destination.hash } : { top: 0 }
  },
})

router.beforeEach(checkMaintenanceAccess)
router.beforeEach(checkRouteAccess)
