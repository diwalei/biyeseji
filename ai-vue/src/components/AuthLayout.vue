<template>
    <div class="auth-layout">
        <!-- 背景柔光 -->
        <div class="bg-decor">
            <span class="blob blob-1"></span>
            <span class="blob blob-2"></span>
            <span class="blob blob-3"></span>
        </div>

        <div class="auth-content">
            <!-- 品牌 -->
            <div class="brand">
                <div class="brand-logo">
                    <el-image style="width: 34px;height:34px" :src="iconUrl" alt="心理AI助手" />
                </div>
                <span class="brand-name"> 心理健康助手</span>
            </div>

            <!-- 登录 / 注册表单 -->
            <div class="panel">
                <router-view></router-view>
            </div>

            <!-- 底部温暖文案 -->
            <p class="quote">“{{ quote }}”</p>
        </div>
    </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'

const iconUrl = new URL('@/assets/images/robot-fill.png', import.meta.url).href

// 每 8 秒换一句，减少重复感
const quotes = [
    '你不必一直坚强，允许自己柔软一会儿。',
    '慢一点也没关系，情绪需要被看见。',
    '今天的你已经很努力了，先喝口水吧。',
    '难过不是错，它只是在提醒你需要被照顾。'
]
const quote = ref(quotes[Math.floor(Math.random() * quotes.length)])

let timer = null
onMounted(() => {
    timer = setInterval(() => {
        quote.value = quotes[Math.floor(Math.random() * quotes.length)]
    }, 8000)
})
onUnmounted(() => {
    if (timer) clearInterval(timer)
})
</script>

<style scoped lang="scss">
.auth-layout {
    position: relative;
    min-height: 100vh;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    padding: 48px 20px 36px;
    overflow-x: hidden;
    background:
        radial-gradient(circle at 18% 12%, rgba(255, 244, 214, 0.85) 0%, transparent 46%),
        radial-gradient(circle at 84% 82%, rgba(214, 236, 255, 0.75) 0%, transparent 48%),
        linear-gradient(150deg, #e6f7f0 0%, #b6e5d5 42%, #7fcbb4 100%);

    // 光斑层单独裁切，避免撑出滚动条
    .bg-decor {
        position: absolute;
        inset: 0;
        overflow: hidden;
        pointer-events: none;

        .blob {
            position: absolute;
            border-radius: 50%;
            filter: blur(60px);
            opacity: 0.6;
        }
        .blob-1 {
            width: 380px;
            height: 380px;
            background: #ffd9c7;
            top: -110px;
            left: -90px;
            animation: float 14s ease-in-out infinite;
        }
        .blob-2 {
            width: 300px;
            height: 300px;
            background: #cfe9ff;
            bottom: -90px;
            right: -60px;
            animation: float 18s ease-in-out infinite reverse;
        }
        .blob-3 {
            width: 220px;
            height: 220px;
            background: #fff6d6;
            top: 58%;
            left: 6%;
            animation: float 22s ease-in-out infinite;
        }
    }

    .auth-content {
        position: relative;
        z-index: 2;
        width: 100%;
        max-width: 520px;
        display: flex;
        flex-direction: column;
        align-items: center;
        margin: auto 0;
    }

    // ===== 品牌 =====
    .brand {
        display: flex;
        align-items: center;
        gap: 10px;
        margin-bottom: 22px;
        padding: 8px 18px 8px 8px;
        border-radius: 999px;
        background: rgba(255, 255, 255, 0.55);
        border: 1px solid rgba(255, 255, 255, 0.7);
        backdrop-filter: blur(10px);
        box-shadow: 0 8px 22px rgba(47, 111, 94, 0.12);

        .brand-logo {
            width: 40px;
            height: 40px;
            display: flex;
            align-items: center;
            justify-content: center;
            border-radius: 50%;
            background: linear-gradient(135deg, #7fcbb4 0%, #4fa38d 100%);
            box-shadow: 0 6px 14px rgba(79, 163, 141, 0.3);
        }
        .brand-name {
            font-size: 15px;
            font-weight: 600;
            letter-spacing: 1px;
            color: #2f6f5e;
        }
    }

    .panel {
        width: 100%;
        display: flex;
        justify-content: center;
    }

    // ===== 底部文案 =====
    .quote {
        margin-top: 22px;
        font-size: 13px;
        letter-spacing: 0.5px;
        color: #357a66;
        opacity: 0.85;
        text-align: center;
        transition: opacity 0.4s ease;
    }
}

@keyframes float {
    0%, 100% { transform: translate(0, 0) scale(1); }
    50% { transform: translate(20px, -26px) scale(1.08); }
}

@media (max-width: 560px) {
    .auth-layout {
        padding: 24px 14px;
        .brand {
            margin-bottom: 16px;
        }
    }
}
</style>
