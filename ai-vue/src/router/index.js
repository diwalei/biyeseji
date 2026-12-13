import { createRouter, createWebHistory } from 'vue-router'
import BackendLayout from '@/components/BackendLayout.vue'
import AuthLayout from '@/components/AuthLayout.vue'
import FrontendLayout from '@/components/FrontendLayout.vue'


// 路由配置
const backendRoutes = [
    {
        path: '/back',
        redirect: '/back/dashboard',
        component: BackendLayout,
        children: [
            {
                path: 'dashboard',
                component: () => import('@/views/dashboard.vue'),
                meta: {
                    title: '数据分析',
                    icon: 'PieChart'
                }
            },
            {
                path: 'knowledge',
                component: () => import('@/views/knowledge.vue'),
                meta: {
                    title: '知识文章',
                    icon: 'ChatLineSquare'
                }
            },
            {
                path: 'consultations',
                component: () => import('@/views/consultations.vue'),
                meta: {
                    title: '咨询记录',
                    icon: 'Message'
                }
            },
            {
                path: 'emotional',
                component: () => import('@/views/emotional.vue'),
                meta: {
                    title: '情绪日志',
                    icon: 'User'
                }
            },
            {
                path: 'users',
                component: () => import('@/views/users.vue'),
                meta: {
                    title: '用户管理',
                    icon: 'UserFilled'
                }
            }
        ]
    },
    {
        path: '/auth',
        component: AuthLayout,
        children: [
            {
                path: 'login',
                component: () => import('@/views/login.vue'),
                meta: {
                    title: '登录'
                }
            },
            {
                path: 'register',
                component: () => import('@/views/register.vue'),
                meta: {
                    title: '注册'
                }
            }
        ]
    }
]
//前台路由
const frontendRoutes = [
    {
        path: '/',
        // 前台首页
        component: FrontendLayout,
        children: [
            {
                path: '',
                component: () => import('@/views/home.vue')
            },
            {
                path: 'consultation',
                component: () => import('@/views/consultation.vue')
            },
            {
                path: 'emotion-diary',
                component: () => import('@/views/emotionDiary.vue')
            },
            {
                path: 'knowledge',
                component: () => import('@/views/frontendKnowledge.vue')
            },
            {
                path: 'knowledge/article/:id',
                component: () => import('@/views/articleDetail.vue'),
                // 允许获得props
                props: true
            },
            {
                path: 'favorites',
                component: () => import('@/views/favorites.vue')
            },
            {
                path: 'psych-tests',
                component: () => import('@/views/psychTest.vue')
            },
            {
                path: 'psych-tests/:code',
                component: () => import('@/views/psychTestDetail.vue'),
                props: true
            }
        ]
    }
]

const router = createRouter({
    history: createWebHistory(),
    //合并路由
    routes: [ ...backendRoutes, ...frontendRoutes]
})

// 路由前置守卫
router.beforeEach((to, from, next) => {
    const token = localStorage.getItem('token')
    // 当前用户是否登录
    if (token) {
        const userInfo = JSON.parse(localStorage.getItem('userInfo') || 'null')
        // 登录信息缺失时清掉脏 token，按未登录处理
        if (!userInfo) {
            localStorage.removeItem('token')
            localStorage.removeItem('userInfo')
            return next({ path: '/auth/login', query: { redirect: to.fullPath } })
        }
        // 如果是后台用户
        if (userInfo.userType == 2) {
            if (to.path.startsWith('/back')) {
                next()
            } else {
                // 跳转到后台数据分析
                next('/back/dashboard')
            }
        } else if (userInfo.userType == 1){
            // 用户端账号只能访问前台路由
            if (to.path.startsWith('/back') || to.path.startsWith('/auth')) {
                next('/')
            } else {
                next()
            }
        } else {
            next()
        }
    } else {
        if (to.path.startsWith('/back')) {
            // 如果是访问后台页面，那么跳转到登录页
            next('/auth/login')
        } else if (to.path.startsWith('/consultation') || to.path.startsWith('/emotion-diary') || to.path.startsWith('/favorites') || to.path.startsWith('/psych-tests/')) {
            // AI 咨询、情绪日记、我的收藏必须登录，登录后回到原页面
            next({ path: '/auth/login', query: { redirect: to.fullPath } })
        } else {
            next()
        }
    }
})

export default router
