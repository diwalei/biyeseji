<template>
    <div class="home-container">
        <div class="content">
            <div class="text">
                <h2 class="title">
                    一次温暖的对话<br/>
                    <span class="highlight-text">化孤独为慰藉</span>
                </h2>
                <p class="description">每个深夜，每个焦虑的时刻，我们都在这里。不必独自承受，让心与心的连接温暖您的每一天</p>
                <div class="hero-actions">
                    <el-button size="large" @click="goConsultation">开始倾诉，获得陪伴</el-button>
                    <el-button size="large" style="border-color: #fff" color="transparent" @click="goEmotionDiary">记录心情，释放情感</el-button>
                </div>
            </div>
            <div class="robot">
                <el-image style="width: 150px; height: 150px" :src="iconUrl" alt="机器人" class="robot-image" />
            </div>
        </div>
    </div>
</template>
<script setup>
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'

const router = useRouter()

const iconUrl = new URL('@/assets/images/robot-fill.png', import.meta.url).href

// 未登录先去登录，登录成功后自动回到目标页
const toPage = (path) => {
    if (!localStorage.getItem('token')) {
        ElMessage.warning('请先登录后再使用哦~')
        router.push({ path: '/auth/login', query: { redirect: path } })
        return
    }
    router.push(path)
}

// 开始倾诉 -> AI 咨询页
const goConsultation = () => toPage('/consultation')

// 记录心情 -> 情绪日记页
const goEmotionDiary = () => toPage('/emotion-diary')
</script>
<style scoped lang="scss">
.home-container {
    background: linear-gradient(135deg, #6fd3bd 0%, #63b8e8 100%);
    color: white;
    padding: 5rem 0;
    height: calc(100vh - 285px);
    display: flex;
    align-items: center;
    justify-content: center;
    .content {
      display: flex;
      justify-content: center;
      align-items: center;
      gap: 30px;
        .text {
            width: 500px;
            .title {
                font-size: 45px;
                font-weight: bold;
                // line-height: 1.2;
                margin-bottom: 15px;
                .highlight-text {
                    color: #e8f7ff;
                }
            }
            .hero-actions {
                margin-top: 30px;
            }
        }
        .robot {
            display: flex;
            justify-content: center;
            align-items: center;
            width: 260px;
            height: 260px;
            border-radius: 50%;
            border: 2px solid rgba(255, 255, 255, 0.2);
            background: linear-gradient(135deg, rgba(255, 255, 255, 0.15) 0%, rgba(255, 255, 255, 0.05) 100%);
            box-shadow: 0 15px 35px rgba(0, 0, 0, 0.1),inset 0 1px 0 rgba(255, 255, 255, 0.3);
        }
    }
}
</style>