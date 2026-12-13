<template>
    <div class="register-page">
        <div class="register-card">
            <router-link to="/auth/login" class="back-login">
                <el-icon><Back /></el-icon>
                <span>返回登录</span>
            </router-link>

            <div class="welcome">
                <div class="hello-emoji">🌱</div>
                <h2>很高兴认识你</h2>
                <p>花一分钟，给自己留一个能说话的地方</p>
            </div>

            <el-form
                ref="submitFormRef"
                :model="formData"
                :rules="rules"
                label-position="top"
                class="register-form">
                <el-form-item label="用户名" prop="username">
                    <el-input v-model="formData.username" placeholder="字母、数字或下划线，3-50位" size="large" />
                </el-form-item>
                <el-form-item label="邮箱" prop="email">
                    <el-input v-model="formData.email" placeholder="用于找回账号" size="large" />
                </el-form-item>
                <div class="row">
                    <el-form-item label="昵称" prop="nickname" class="half">
                        <el-input v-model="formData.nickname" placeholder="怎么称呼你（可选）" size="large" />
                    </el-form-item>
                    <el-form-item label="手机号" prop="phone" class="half">
                        <el-input v-model="formData.phone" placeholder="可选" size="large" />
                    </el-form-item>
                </div>
                <el-form-item label="密码" prop="password">
                    <el-input v-model="formData.password" placeholder="至少6位" size="large" type="password" show-password />
                </el-form-item>
                <el-form-item label="确认密码" prop="confirmPassword">
                    <el-input v-model="formData.confirmPassword" placeholder="再输入一次密码" size="large" type="password" show-password />
                </el-form-item>

                <el-button class="submit-btn" size="large" :loading="loading" @click="submitForm(submitFormRef)">
                    创建账号
                </el-button>
            </el-form>

            <p class="footer-tips">注册即表示你愿意被温柔对待，也愿意温柔对待自己</p>
        </div>
    </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { register } from '@/api/frontend'
import { ElMessage } from 'element-plus'
import { useRouter } from 'vue-router'
import { Back } from '@element-plus/icons-vue'

const router = useRouter()
const submitFormRef = ref(null)
const loading = ref(false)

const formData = reactive({
    username: '',
    email: '',
    nickname: '',
    phone: '',
    password: '',
    confirmPassword: '',
    gender: 0,
    // 普通用户
    userType: 1
})

const validateConfirm = (rule, value, callback) => {
    if (!value) {
        callback(new Error('请再次输入密码'))
    } else if (value !== formData.password) {
        callback(new Error('两次输入的密码不一致'))
    } else {
        callback()
    }
}

const validatePhone = (rule, value, callback) => {
    // 手机号选填：空值直接放行，填了才校验格式
    if (!value) {
        callback()
        return
    }
    /^1[3-9]\d{9}$/.test(value) ? callback() : callback(new Error('手机号格式不正确'))
}

const rules = reactive({
    username: [
        { required: true, message: '请输入用户名', trigger: 'blur' },
        { min: 3, max: 50, message: '用户名长度必须在3到50个字符之间', trigger: 'blur' },
        { pattern: /^[a-zA-Z0-9_]+$/, message: '用户名只能包含字母、数字和下划线', trigger: 'blur' }
    ],
    email: [
        { required: true, message: '请输入邮箱', trigger: 'blur' },
        { type: 'email', message: '邮箱格式不正确', trigger: 'blur' }
    ],
    phone: [
        { validator: validatePhone, trigger: 'blur' }
    ],
    password: [
        { required: true, message: '请输入密码', trigger: 'blur' },
        { min: 6, max: 50, message: '密码长度必须在6到50个字符之间', trigger: 'blur' }
    ],
    confirmPassword: [
        { required: true, validator: validateConfirm, trigger: 'blur' }
    ]
})

const submitForm = async (formEl) => {
    if (!formEl || loading.value) return
    const valid = await formEl.validate().catch(() => false)
    if (!valid) {
        ElMessage.warning('请先检查一下还没填好的信息')
        return
    }

    loading.value = true
    // axios 响应拦截器统一处理，后端返回的错误信息。
    try {
        await register({ ...formData, phone: formData.phone || '' })
        ElMessage.success('注册成功，去登录吧~')
        router.push('/auth/login')
    } catch (e) {
        // 业务错误拦截器已经提示过了，这里只兜底网络异常
        if (!e?.handled && !e?.response) {
            ElMessage.error('无法连接服务器，请确认后端已启动')
        }
    } finally {
        loading.value = false
    }
}
</script>

<style lang="scss" scoped>
.register-page {
    width: 100%;
    min-width: 0;
    box-sizing: border-box;
    display: flex;
    justify-content: center;
    align-items: center;
}

.register-card {
    width: 100%;
    max-width: 460px;
    box-sizing: border-box;
    padding: 24px 32px 20px;
    border-radius: 26px;
    background: rgba(255, 255, 255, 0.86);
    backdrop-filter: blur(16px);
    box-shadow:
        0 24px 60px rgba(79, 163, 141, 0.16),
        0 4px 12px rgba(79, 163, 141, 0.06),
        inset 0 1px 0 rgba(255, 255, 255, 0.9);
    animation: rise 0.5s cubic-bezier(0.22, 1, 0.36, 1);

    .back-login {
        display: inline-flex;
        align-items: center;
        gap: 4px;
        font-size: 13px;
        color: #9aada6;
        text-decoration: none;
        &:hover {
            color: #4fa38d;
        }
    }

    .welcome {
        text-align: center;
        margin: 8px 0 16px;
        .hello-emoji {
            font-size: 24px;
            line-height: 1;
            margin-bottom: 6px;
        }
        h2 {
            font-size: 22px;
            font-weight: 700;
            color: #34443f;
        }
        p {
            margin-top: 4px;
            font-size: 13px;
            color: #93a8a0;
        }
    }

    .register-form {
        :deep(.el-form-item) {
            margin-bottom: 10px;
        }
        :deep(.el-form-item__label) {
            padding-bottom: 2px;
            font-size: 12px;
            line-height: 20px;
            color: #7d938c;
        }
        :deep(.el-input__wrapper) {
            height: 42px;
            padding: 0 14px;
            border-radius: 13px;
            background: #f7fbf9;
            box-shadow: inset 0 0 0 1px #e3efe9;
            transition: all 0.25s ease;
            &.is-focus {
                background: #ffffff;
                box-shadow: inset 0 0 0 1.5px #7fcbb4, 0 4px 14px rgba(127, 203, 180, 0.18);
            }
        }
        .row {
            display: flex;
            gap: 12px;
            .half {
                flex: 1;
            }
        }
    }

    .submit-btn {
        width: 100%;
        height: 46px;
        margin-top: 8px;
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
    }

    .footer-tips {
        margin-top: 12px;
        text-align: center;
        font-size: 12px;
        color: #b3c2bc;
    }
}

@media (max-width: 520px) {
    .register-card {
        padding: 20px 20px 16px;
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
</style>
