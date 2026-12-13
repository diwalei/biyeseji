<template>
    <div class="login-page">
        <div class="login-card">
            <!-- 返回首页 -->
            <router-link to="/" class="back-home">
                <el-icon><Back /></el-icon>
                <span>回到首页</span>
            </router-link>

            <!-- 欢迎语 -->
            <div class="welcome">
                <div class="hello-emoji">{{ role === 'admin' ? '🛡️' : '🌿' }}</div>
                <h2>{{ role === 'admin' ? '管理员，欢迎回来' : '很高兴见到你' }}</h2>
                <p>{{ role === 'admin' ? '这里是后台管理系统入口' : '今天也要被好好照顾呀' }}</p>
            </div>

            <!-- 角色切换 -->
             <!-- `:class="{ active: 条件 }"` 这段代码的作用就是： 条件成立就给自己挂上这个高亮样式的开关 。 -->
              <!-- 两个 class 拼在一起 （`role-tabs` + 当前角色名 -->
            <div class="role-tabs" :class="role">
                <span class="tab-indicator"></span>
                <div class="role-tab" :class="{ active: role === 'user' }" @click="switchRole('user')">
                    <el-icon><User /></el-icon>
                    用户登录
                </div>
                <div class="role-tab" :class="{ active: role === 'admin' }" @click="switchRole('admin')">
                    <el-icon><Setting /></el-icon>
                    管理员登录
                </div>
            </div>

            <!-- 表单 -->
            <el-form
                ref="ruleFormRef"
                :model="formData"
                :rules="rules"
                label-position="top"
                class="login-form"
                @keyup.enter="submitForm(ruleFormRef)"
            >
                <el-form-item prop="username">
                    <el-input
                        v-model="formData.username"
                        size="large"
                        :placeholder="role === 'admin' ? '请输入管理员账号' : '请输入用户名'"
                        clearable>
                        <!-- User一个具体的图标组件（人形轮廓）,具名插槽 -->
                        <template #prefix>
                            <el-icon><User /></el-icon>
                        </template>
                    </el-input>
                </el-form-item>
                <el-form-item prop="password">
                    <el-input
                        v-model="formData.password"
                        size="large"
                        placeholder="请输入密码"
                        type="password"
                        show-password>
                        <template #prefix>
                            <el-icon><Lock /></el-icon>
                        </template>
                    </el-input>
                </el-form-item>

                <el-button
                    class="submit-btn"
                    size="large"
                    :loading="loading"
                    @click="submitForm(ruleFormRef)">
                    {{ role === 'admin' ? '进入后台' : '开始今天的对话' }}
                </el-button>
            </el-form>

            <!-- 底部 -->
            <div class="footer">
                <template v-if="role === 'user'">
                    <p>还没有账户？<router-link to="/auth/register">去注册一个</router-link></p>
                    <p class="tips">放心，你写下的每一句话，都只属于你自己</p>
                </template>
                <template v-else>
                    <p class="tips admin-tip">管理员账号由系统分配，如需开通请联系项目负责人</p>
                </template>
            </div>
        </div>
    </div>
</template>

<script setup>
import { ref, reactive, computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Back, User, Lock, Setting } from '@element-plus/icons-vue'
import { login } from '@/api/admin'

const ruleFormRef = ref()
const router = useRouter()
const route = useRoute()
// 从首页"开始倾诉"等按钮跳过来时带的目标地址
const redirect = route.query.redirect

// 登录角色：user 普通用户 / admin 管理员
const role = ref(route.query.role === 'admin' ? 'admin' : 'user')
const loading = ref(false)

const isAdminTab = computed(() => role.value === 'admin')

const formData = reactive({
    username: '',
    password: ''
})

const rules = reactive({
    username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
    password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
})

const switchRole = (value) => {
    if (role.value === value) return
    role.value = value
    formData.password = ''
    ruleFormRef.value?.clearValidate()
}

const submitForm = async (formEl) => {
    if (!formEl || loading.value) return
    const valid = await formEl.validate().catch(() => false)
    if (!valid) return

    loading.value = true
    try {
        const data = await login({ username: formData.username.trim(), password: formData.password })
        if (!data?.token) {
            ElMessage.error('登录失败，请稍后重试')
            return
        }

        const userType = data.userInfo?.userType

        // 角色校验：选错入口时提示，而不是直接登进去
        if (isAdminTab.value && userType !== 2) {
            ElMessage.warning('这是普通用户账号，请切换到「用户登录」')
            return
        }
        if (!isAdminTab.value && userType === 2) {
            ElMessage.warning('这是管理员账号，请切换到「管理员登录」')
            return
        }

        // 校验通过才写入登录态
        localStorage.setItem('token', data.token)
        localStorage.setItem('userInfo', JSON.stringify(data.userInfo))

        ElMessage.success(`欢迎回来，${data.userInfo?.nickname || data.userInfo?.username || ''}`)

        if (userType === 2) {
            router.push('/back/dashboard')
        } else if (redirect) {
            router.push(String(redirect))
        } else {
            router.push('/')
        }
    } catch (e) {
        // 业务错误（密码错误等）拦截器已经弹过提示，这里只兜底网络异常
        // !e?.handled —— 如果拦截器已经弹过提示（handled 为 true），这里就跳过，避免屏幕上出现两条一模一样的红框。
// !e?.response —— axios 网络错误（后端没有启动、连接超时）的 e.response 是 undefined，只有这种情况才弹“无法连接服务器”。
        if (!e?.handled && !e?.response) {
            ElMessage.error('无法连接服务器，请确认后端已启动')
        }
    } finally {
        loading.value = false
    }
}
</script>

<style lang="scss" scoped>
.login-page {
    width: 100%;
    min-width: 0;
    box-sizing: border-box;
    display: flex;
    justify-content: center;
    align-items: center;
}

.login-card {
    width: 100%;
    max-width: 420px;
    box-sizing: border-box;
    padding: 34px 36px 28px;
    border-radius: 26px;
    background: rgba(255, 255, 255, 0.86);
    backdrop-filter: blur(16px);
    box-shadow:
        0 24px 60px rgba(79, 163, 141, 0.16),
        0 4px 12px rgba(79, 163, 141, 0.06),
        inset 0 1px 0 rgba(255, 255, 255, 0.9);
    animation: rise 0.5s cubic-bezier(0.22, 1, 0.36, 1);

    .back-home {
        display: inline-flex;
        align-items: center;
        gap: 4px;
        font-size: 13px;
        color: #9aada6;
        text-decoration: none;
        transition: color 0.2s;
        &:hover {
            color: #4fa38d;
        }
    }

    .welcome {
        text-align: center;
        margin: 18px 0 22px;
        .hello-emoji {
            font-size: 30px;
            line-height: 1;
            margin-bottom: 10px;
            animation: wave 2.6s ease-in-out infinite;
        }
        h2 {
            font-size: 26px;
            font-weight: 700;
            color: #34443f;
            letter-spacing: 0.5px;
        }
        p {
            margin-top: 8px;
            font-size: 14px;
            color: #93a8a0;
        }
    }

    // ===== 角色切换 =====
    .role-tabs {
        position: relative;
        display: flex;
        padding: 5px;
        margin-bottom: 22px;
        border-radius: 15px;
        background: #eef6f2;

        .tab-indicator {
            position: absolute;
            top: 5px;
            left: 5px;
            width: calc(50% - 5px);
            height: calc(100% - 10px);
            border-radius: 11px;
            background: #ffffff;
            box-shadow: 0 4px 12px rgba(79, 163, 141, 0.18);
            transition: transform 0.35s cubic-bezier(0.22, 1, 0.36, 1);
        }

        &.admin .tab-indicator {
            transform: translateX(100%);
        }

        .role-tab {
            position: relative;
            z-index: 1;
            flex: 1;
            display: flex;
            justify-content: center;
            align-items: center;
            gap: 6px;
            height: 38px;
            font-size: 14px;
            font-weight: 500;
            color: #8ea69d;
            cursor: pointer;
            user-select: none;
            transition: color 0.25s;

            &.active {
                color: #2f6f5e;
                font-weight: 600;
            }
        }
    }

    // ===== 表单 =====
    .login-form {
        :deep(.el-form-item) {
            margin-bottom: 18px;
        }
        :deep(.el-form-item__error) {
            padding-top: 2px;
        }
        :deep(.el-input__wrapper) {
            height: 46px;
            padding: 0 14px;
            border-radius: 14px;
            background: #f7fbf9;
            box-shadow: inset 0 0 0 1px #e3efe9;
            transition: all 0.25s ease;

            &:hover {
                box-shadow: inset 0 0 0 1px #c9e6da;
            }
            &.is-focus {
                background: #ffffff;
                box-shadow: inset 0 0 0 1.5px #7fcbb4, 0 4px 14px rgba(127, 203, 180, 0.18);
            }
        }
        :deep(.el-input__prefix) {
            color: #9fc3b7;
        }
        :deep(.el-input__inner) {
            font-size: 15px;
            color: #34443f;
        }
    }

    .submit-btn {
        width: 100%;
        height: 46px;
        margin-top: 6px;
        border: none;
        border-radius: 14px;
        font-size: 16px;
        font-weight: 600;
        letter-spacing: 1px;
        color: #ffffff;
        background: linear-gradient(135deg, #7fcbb4 0%, #4fa38d 100%);
        box-shadow: 0 10px 24px rgba(79, 163, 141, 0.28);
        transition: all 0.25s ease;

        &:hover {
            transform: translateY(-1px);
            box-shadow: 0 14px 28px rgba(79, 163, 141, 0.36);
        }
        &:active {
            transform: translateY(0);
        }
    }

    .footer {
        margin-top: 20px;
        text-align: center;
        font-size: 13px;
        color: #93a8a0;

        a {
            color: #4fa38d;
            font-weight: 600;
            text-decoration: none;
            &:hover {
                text-decoration: underline;
            }
        }
        .tips {
            margin-top: 10px;
            font-size: 12px;
            color: #b3c2bc;
        }
        .admin-tip {
            line-height: 1.7;
        }
    }
}

@keyframes rise {
    from {
        opacity: 0;
        transform: translateY(16px);
    }
    to {
        opacity: 1;
        transform: translateY(0);
    }
}

@keyframes wave {
    0%, 100% { transform: rotate(0deg) scale(1); }
    25% { transform: rotate(-8deg) scale(1.06); }
    75% { transform: rotate(8deg) scale(1.06); }
}
</style>
