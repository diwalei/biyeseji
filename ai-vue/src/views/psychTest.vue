<template>
    <div class="center-page">
        <!-- 顶部 hero -->
        <section class="hero">
            <div class="hero-inner">
                <div class="hero-badge">专业 · 匿名 · 免费</div>
                <h1>心理测评中心</h1>
                <p class="hero-sub">
                    用几分钟看清此刻的情绪状态。题目来自公开验证的临床量表，
                    作答过程匿名，结果只保存在你自己的账号里。
                </p>
                <div class="hero-stats">
                    <div class="stat">
                        <b>{{ tests.length }}</b>
                        <span>个专业量表</span>
                    </div>
                    <div class="stat">
                        <b>{{ totalQuestions }}</b>
                        <span>道题目</span>
                    </div>
                    <div class="stat">
                        <b>{{ records.length }}</b>
                        <span>份我的记录</span>
                    </div>
                </div>
            </div>
        </section>

        <div class="content">
            <!-- 分类筛选 -->
            <div class="filter-bar">
                <button
                    v-for="item in filters"
                    :key="item"
                    class="filter-chip"
                    :class="{ active: activeCategory === item }"
                    @click="activeCategory = item"
                >
                    {{ item }}
                </button>
            </div>

            <div v-if="loading" class="state-tip">正在加载量表…</div>

            <template v-else>
                <div class="card-grid">
                    <article
                        v-for="item in shown"
                        :key="item.code"
                        class="test-card"
                        @click="enter(item)"
                    >
                        <div class="card-top">
                            <div class="icon">{{ iconOf(item) }}</div>
                            <div class="title-box">
                                <h3>{{ item.name }}</h3>
                                <span class="category">{{ item.category }}</span>
                            </div>
                        </div>
                        <p class="desc">{{ item.description }}</p>
                        <div class="meta">
                            <span>📝 {{ item.questionCount }} 题</span>
                            <span>⏱️ 约 {{ minutesOf(item) }} 分钟</span>
                        </div>
                        <div class="card-foot">
                            <el-button type="primary" round class="start-btn">
                                立即开始测试
                            </el-button>
                        </div>
                    </article>
                </div>

                <div v-if="shown.length === 0" class="state-tip">这个分类下暂时还没有量表</div>
            </template>

            <!-- 使用说明 -->
            <section class="guide">
                <h2 class="section-title">怎么用</h2>
                <div class="guide-grid">
                    <div class="guide-item">
                        <span class="step">1</span>
                        <h4>选一个量表</h4>
                        <p>想快速了解情绪做 PHQ-9 / GAD-7；想全面筛查做 SCL-90；想看压力与社交状态做 PSS-10 / LSAS。</p>
                    </div>
                    <div class="guide-item">
                        <span class="step">2</span>
                        <h4>如实作答</h4>
                        <p>按最近两周的真实感受选择，没有对错之分，作答过程不会记录身份信息。</p>
                    </div>
                    <div class="guide-item">
                        <span class="step">3</span>
                        <h4>看结果、留记录</h4>
                        <p>提交后立刻给出分数、等级和建议；登录状态下结果会自动保存，随时可以回看变化。</p>
                    </div>
                </div>
            </section>

            <!-- 我的测评记录 -->
            <section class="records">
                <div class="records-head">
                    <h2 class="section-title">我的测评记录</h2>
                    <el-button v-if="isLoggedIn" text type="primary" size="small" @click="loadRecords">
                        刷新
                    </el-button>
                </div>

                <div v-if="!isLoggedIn" class="empty-box">
                    <p>登录后可以保存每次测评结果，随时回看自己的情绪变化</p>
                    <el-button type="primary" round @click="goLogin">去登录</el-button>
                </div>
                <div v-else-if="records.length === 0" class="empty-box">
                    <p>还没有测评记录，先做一次 PHQ-9 试试吧</p>
                </div>
                <div v-else class="record-list">
                    <div v-for="record in records" :key="record.id" class="record-item">
                        <div class="record-main">
                            <span class="record-name">{{ record.testName }}</span>
                            <el-tag size="small" :type="levelTagType(record.level)" effect="light">
                                {{ record.levelText }}
                            </el-tag>
                            <span v-if="record.riskFlag === 1" class="risk-dot">需关注</span>
                        </div>
                        <div class="record-meta">
                            <span class="score">{{ record.totalScore }} / {{ record.maxScore }} 分</span>
                            <span>{{ record.createdAt }}</span>
                        </div>
                    </div>
                </div>
            </section>

            <!-- 常见问题 -->
            <section class="faq">
                <h2 class="section-title">常见问题</h2>
                <div class="faq-list">
                    <div v-for="(item, index) in faqList" :key="index" class="faq-item">
                        <h4>{{ item.q }}</h4>
                        <p>{{ item.a }}</p>
                    </div>
                </div>
            </section>
        </div>
    </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { PSYCH_TESTS } from '@/data/psychTests'
import { getPsychTestRecords } from '@/api/frontend'

const router = useRouter()

const loading = ref(false)
// 题库写在前端 src/data/psychTests/，questionCount 由题目数量算出
const tests = computed(() =>
    PSYCH_TESTS.map((item) => ({ ...item, questionCount: item.questions.length }))
)
const records = ref([])
const activeCategory = ref('全部')
const isLoggedIn = computed(() => !!localStorage.getItem('token'))

// 分类顺序与常见量表目录一致，未列出的分类排在最后
const CATEGORY_ORDER = ['人格类', '心理健康筛查', '抑郁与焦虑', '情绪与关系']

const filters = computed(() => {
    const exists = new Set(tests.value.map((item) => item.category))
    const ordered = CATEGORY_ORDER.filter((item) => exists.has(item))
    const extra = [...exists].filter((item) => !CATEGORY_ORDER.includes(item))
    return ['全部', ...ordered, ...extra]
})

const shown = computed(() => {
    if (activeCategory.value === '全部') {
        return tests.value
    }
    return tests.value.filter((item) => item.category === activeCategory.value)
})

const totalQuestions = computed(() =>
    tests.value.reduce((sum, item) => sum + (item.questionCount || 0), 0)
)

const minutesOf = (item) => Math.max(1, Math.ceil((item.questionCount || 0) * 0.25))

const iconOf = (item) => item.icon || '📋'

const faqList = [
    {
        q: '测试结果准确吗？',
        a: '本站的 PHQ-9、GAD-7、SCL-90、SDS、PSS-10、LSAS 都是公开发布的自评量表，结果能反映近期的情绪与压力状态，但自评量表不能替代医生的诊断。如果分数较高，建议带着结果去找学校心理咨询中心或精神科医生聊聊。'
    },
    
    {
        q: '多久测一次比较合适？',
        a: '建议间隔两周以上，或者在自己感觉状态明显变化时做一次。频繁重复测量容易放大焦虑，反而看不清变化。'
    },
    {
        q: '这些题目和评分标准是从哪来的？',
        a: '题目来自公开发布的自评量表（PHQ-9、GAD-7、SCL-90、SDS、PSS-10、LSAS），选项分值、反向计分题和分档边界都按原量表的标准设置。'
    }
]

const levelTagType = (level) => {
    const map = {
        normal: 'success',
        mild: 'info',
        moderate: 'warning',
        moderately_severe: 'warning',
        severe: 'danger'
    }
    return map[level] || 'info'
}

const loadRecords = async () => {
    if (!isLoggedIn.value) {
        return
    }
    try {
        records.value = (await getPsychTestRecords()) || []
    } catch (e) {
        console.error('加载测评记录失败', e)
    }
}

const enter = (item) => {
    if (!isLoggedIn.value) {
        ElMessage.warning('登录后才能保存测评结果哦~')
        router.push({ path: '/auth/login', query: { redirect: `/psych-tests/${item.code}` } })
        return
    }
    router.push(`/psych-tests/${item.code}`)
}

const goLogin = () => {
    router.push({ path: '/auth/login', query: { redirect: '/psych-tests' } })
}

onMounted(() => {
    loadRecords()
})
</script>

<style lang="scss" scoped>
.center-page {
    background: linear-gradient(180deg, #f6fafb 0%, #f4f8fc 100%);
    min-height: calc(100vh - 200px);
}

.hero {
    background: linear-gradient(135deg, #6fd3bd 0%, #63b8e8 100%);
    color: #fff;
    padding: 64px 32px 72px;

    .hero-inner {
        max-width: 900px;
        margin: 0 auto;
        text-align: center;
    }

    .hero-badge {
        display: inline-block;
        padding: 6px 18px;
        border-radius: 999px;
        background: rgba(255, 255, 255, 0.25);
        font-size: 13px;
        letter-spacing: 2px;
        margin-bottom: 22px;
    }

    h1 {
        margin: 0 0 16px;
        font-size: 42px;
        letter-spacing: 2px;
        font-weight: 600;
    }

    .hero-sub {
        margin: 0 auto;
        max-width: 620px;
        font-size: 15px;
        line-height: 1.9;
        color: rgba(255, 255, 255, 0.92);
    }

    .hero-stats {
        display: flex;
        justify-content: center;
        gap: 64px;
        margin-top: 36px;

        .stat {
            display: flex;
            flex-direction: column;
            gap: 6px;

            b {
                font-size: 30px;
                font-weight: 600;
            }

            span {
                font-size: 13px;
                color: rgba(255, 255, 255, 0.85);
            }
        }
    }
}

.content {
    max-width: 1080px;
    margin: -40px auto 0;
    padding: 0 24px 64px;
    position: relative;
}

.filter-bar {
    display: flex;
    flex-wrap: wrap;
    gap: 10px;
    background: #fff;
    border-radius: 16px;
    padding: 14px 18px;
    box-shadow: 0 10px 30px rgba(70, 120, 140, 0.08);
    margin-bottom: 26px;

    .filter-chip {
        border: none;
        background: transparent;
        padding: 8px 18px;
        border-radius: 999px;
        font-size: 14px;
        color: #5b6b7a;
        cursor: pointer;
        transition: all 0.2s;

        &:hover {
            background: #f0f7f9;
        }

        &.active {
            background: linear-gradient(135deg, #6fd3bd, #63b8e8);
            color: #fff;
        }
    }
}

.state-tip {
    text-align: center;
    color: #8896a4;
    padding: 40px 0;
    font-size: 14px;
}

.card-grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
    gap: 18px;
}

.test-card {
    background: #fff;
    border-radius: 18px;
    padding: 22px 22px 18px;
    border: 1px solid #eef3f6;
    display: flex;
    flex-direction: column;
    gap: 12px;
    cursor: pointer;
    transition: transform 0.2s, box-shadow 0.2s;
    position: relative;

    &:hover {
        transform: translateY(-3px);
        box-shadow: 0 16px 36px rgba(70, 120, 140, 0.12);
    }


    .card-top {
        display: flex;
        align-items: flex-start;
        gap: 14px;
    }

    .icon {
        width: 46px;
        height: 46px;
        flex: none;
        border-radius: 14px;
        background: #f1f9fc;
        display: flex;
        align-items: center;
        justify-content: center;
        font-size: 24px;
    }

    .title-box {
        min-width: 0;

        h3 {
            margin: 0 0 6px;
            font-size: 17px;
            color: #23323f;
            font-weight: 600;
        }

        .category {
            font-size: 12px;
            color: #8aa0ae;
        }
    }

    .desc {
        margin: 0;
        font-size: 13px;
        line-height: 1.8;
        color: #6b7c8a;
        min-height: 44px;
    }

    .meta {
        display: flex;
        flex-wrap: wrap;
        align-items: center;
        gap: 12px;
        font-size: 12px;
        color: #8aa0ae;

    }

    .card-foot {
        margin-top: 2px;
        display: flex;
        justify-content: flex-end;

        .start-btn {
            background: linear-gradient(135deg, #6fd3bd, #63b8e8);
            border: none;
            padding: 10px 22px;
        }
    }
}

.section-title {
    font-size: 20px;
    color: #23323f;
    margin: 44px 0 18px;
    font-weight: 600;

    &::before {
        content: '';
        display: inline-block;
        width: 4px;
        height: 18px;
        border-radius: 2px;
        background: linear-gradient(180deg, #6fd3bd, #63b8e8);
        margin-right: 10px;
        vertical-align: -2px;
    }
}

.guide-grid {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
    gap: 16px;
}

.guide-item {
    background: #fff;
    border-radius: 16px;
    padding: 20px 22px;
    border: 1px solid #eef3f6;

    .step {
        display: inline-flex;
        width: 26px;
        height: 26px;
        border-radius: 50%;
        background: #eaf7f3;
        color: #34a882;
        align-items: center;
        justify-content: center;
        font-size: 13px;
        font-weight: 600;
        margin-bottom: 12px;
    }

    h4 {
        margin: 0 0 8px;
        font-size: 15px;
        color: #23323f;
    }

    p {
        margin: 0;
        font-size: 13px;
        line-height: 1.9;
        color: #6b7c8a;
    }
}

.records-head {
    display: flex;
    align-items: center;
    justify-content: space-between;
}

.record-list {
    display: flex;
    flex-direction: column;
    gap: 10px;
}

.record-item {
    background: #fff;
    border-radius: 14px;
    border: 1px solid #eef3f6;
    padding: 14px 20px;
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 16px;

    .record-main {
        display: flex;
        align-items: center;
        gap: 10px;
        min-width: 0;
    }

    .record-name {
        font-size: 14px;
        color: #23323f;
        white-space: nowrap;
        overflow: hidden;
        text-overflow: ellipsis;
    }

    .risk-dot {
        font-size: 12px;
        color: #e8833a;
        background: #fff4e8;
        padding: 2px 8px;
        border-radius: 6px;
    }

    .record-meta {
        display: flex;
        align-items: center;
        gap: 16px;
        font-size: 12px;
        color: #8aa0ae;
        flex: none;

        .score {
            color: #34a882;
            font-weight: 600;
        }
    }
}

.empty-box {
    background: #fff;
    border-radius: 16px;
    border: 1px dashed #dfe9ef;
    padding: 34px 20px;
    text-align: center;

    p {
        margin: 0 0 14px;
        font-size: 13px;
        color: #8896a4;
    }
}

.faq-list {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(320px, 1fr));
    gap: 16px;
}

.faq-item {
    background: #fff;
    border-radius: 16px;
    border: 1px solid #eef3f6;
    padding: 20px 22px;

    h4 {
        margin: 0 0 8px;
        font-size: 14px;
        color: #23323f;
    }

    p {
        margin: 0;
        font-size: 13px;
        line-height: 1.9;
        color: #6b7c8a;
    }
}

@media (max-width: 768px) {
    .hero {
        padding: 44px 20px 56px;

        h1 {
            font-size: 30px;
        }

        .hero-stats {
            gap: 32px;
        }
    }

    .content {
        padding: 0 14px 44px;
    }

    .record-item {
        flex-direction: column;
        align-items: flex-start;
        gap: 8px;
    }
}
</style>
