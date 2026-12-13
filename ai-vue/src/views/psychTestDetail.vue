<template>
    <div class="detail-page">
        <div class="content">
            <div class="back-link" @click="goBack">← 返回测评中心</div>

            <div v-if="loading" class="state-tip">正在加载量表…</div>

            <template v-else-if="test">
                <!-- 结果报告 -->
                <template v-if="result">
                    <section class="report-card">
                        <div class="score-ring" :style="ringStyle">
                            <div class="score-inner">
                                <b>{{ result.totalScore }}</b>
                                <span>/ {{ result.maxScore }}</span>
                            </div>
                        </div>
                        <h1 class="level-text">{{ result.levelText }}</h1>
                        <p class="report-name">{{ result.testName }}</p>
                        <p class="summary">{{ result.summary }}</p>

                        <el-alert
                            v-if="result.riskFlag"
                            type="error"
                            :closable="false"
                            show-icon
                            title="请优先照顾好自己"
                            class="risk-alert"
                        >
                            <template #default>
                                <span>{{ result.riskTip }}</span>
                            </template>
                        </el-alert>

                        <div v-if="result.suggestions && result.suggestions.length" class="suggestions">
                            <h3>可以试试这些做法</h3>
                            <ul>
                                <li v-for="(tip, index) in result.suggestions" :key="index">{{ tip }}</li>
                            </ul>
                        </div>

                        <div class="report-actions">
                            <el-button type="primary" round @click="restart">再测一次</el-button>
                            <el-button round @click="goBack">返回测评中心</el-button>
                            <el-button text type="primary" @click="goRecords">查看我的记录</el-button>
                        </div>
                        <p class="report-time">测评时间：{{ result.createdAt }}</p>
                    </section>
                </template>

                <!-- 答题 -->
                <template v-else>
                    <section class="quiz-head">
                        <div class="head-top">
                            <div class="icon">{{ iconOf(test.code) }}</div>
                            <div>
                                <h1>{{ test.name }}</h1>
                                <p class="head-desc">{{ test.description }}</p>
                            </div>
                        </div>
                        <div class="meta-row">
                            <span>📝 {{ test.questionCount }} 道题</span>
                            <span>⏱️ 约 {{ minutes }} 分钟</span>
                            <span>🔒 完全匿名</span>
                            <span>✅ 即测即得</span>
                        </div>
                    </section>

                    <section class="quiz-body">
                        <div class="quiz-progress">
                            <div class="progress-text">
                                第 <b>{{ pageIndex + 1 }}</b> / {{ totalPages }} 页
                                <span class="done">已完成 {{ answeredCount }} / {{ total }} 题</span>
                            </div>
                            <div class="bar">
                                <div class="bar-inner" :style="{ width: answeredPercent + '%' }"></div>
                            </div>
                        </div>

                        <div class="question-list">
                            <div
                                v-for="question in pageQuestions"
                                :key="question.index"
                                class="question"
                            >
                                <div class="question-title">
                                    <span class="index">{{ question.index }}</span>
                                    <span>{{ question.text }}</span>
                                </div>
                                <div
                                    class="option-list"
                                    :style="{ gridTemplateColumns: `repeat(${test.options.length}, minmax(0, 1fr))` }"
                                >
                                    <button
                                        v-for="option in test.options"
                                        :key="option.value"
                                        class="option"
                                        :class="{ selected: answers[question.index - 1] === option.value }"
                                        @click="choose(question.index, option.value)"
                                    >
                                        <span class="dot"></span>
                                        <span>{{ option.label }}</span>
                                    </button>
                                </div>
                            </div>
                        </div>

                        <div class="quiz-foot">
                            <el-button :disabled="pageIndex === 0" round @click="prevPage">上一页</el-button>
                            <el-button v-if="pageIndex < totalPages - 1" type="primary" round @click="nextPage">
                                下一页
                            </el-button>
                            <el-button v-else type="primary" round :loading="submitting" @click="submit">
                                提交并查看结果
                            </el-button>
                        </div>
                    </section>
                </template>

                <!-- 量表说明 / 评分标准 / 免责 -->
                <section class="info-card">
                    <h2>关于{{ test.name }}</h2>
                    <p class="intro">{{ about.intro }}</p>
                    <div v-for="block in about.blocks" :key="block.title" class="info-block">
                        <h3>{{ block.title }}</h3>
                        <ul>
                            <li v-for="(line, index) in block.items" :key="index">{{ line }}</li>
                        </ul>
                    </div>

                    <h2>评分标准</h2>
                    <table class="level-table">
                        <thead>
                            <tr>
                                <th>总分区间</th>
                                <th>结果</th>
                                <th>说明</th>
                            </tr>
                        </thead>
                        <tbody>
                            <tr v-for="(level, index) in levelRows" :key="level.level">
                                <td>{{ level.range }}</td>
                                <td>{{ level.levelText }}</td>
                                <td>{{ level.summary }}</td>
                            </tr>
                        </tbody>
                    </table>

                    <div class="disclaimer">
                        <strong>重要提醒：</strong>
                        本测评仅供自我了解与筛查参考，不能替代专业医学诊断。
                        如果结果提示中重度，或你最近持续感到难以承受，请尽快联系学校心理咨询中心、
                        精神科医生，或拨打心理援助热线 12356。
                    </div>
                </section>
            </template>

            <div v-else class="state-tip">量表不存在或已下线</div>
        </div>
    </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { findTest, scoreTest } from '@/data/psychTests'
import { savePsychTestRecord } from '@/api/frontend'

const route = useRoute()
const router = useRouter()

// 长量表（超过 30 题）每页 10 题，短量表每页 5 题
const PAGE_SIZE = computed(() => (total.value > 30 ? 10 : 5))

const loading = ref(false)
const submitting = ref(false)
// 题目与分档都在前端题库里，直接按路由参数取
const test = ref(findTest(route.params.code))
const answers = ref([])
const pageIndex = ref(0)
const result = ref(null)

const total = computed(() => test.value?.questions?.length || 0)
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / PAGE_SIZE.value)))
const answeredCount = computed(() => answers.value.filter((value) => value >= 0).length)
const answeredPercent = computed(() =>
    total.value ? Math.round((answeredCount.value / total.value) * 100) : 0
)
const minutes = computed(() => Math.max(1, Math.ceil(total.value * 0.25)))

const pageQuestions = computed(() => {
    const list = test.value?.questions || []
    const start = pageIndex.value * PAGE_SIZE.value
    return list.slice(start, start + PAGE_SIZE.value).map((item, offset) => ({
        index: start + offset + 1,
        text: typeof item === 'string' ? item : item.text
    }))
})

const iconOf = (code) => findTest(code)?.icon || '📋'

const about = computed(() => ({
    intro: test.value?.about?.intro || test.value?.description || '',
    blocks: test.value?.about?.blocks || []
}))

const levelRows = computed(() => {
    const levels = test.value?.levels || []
    return levels.map((level, index) => {
        const next = levels[index + 1]
        const range = next ? `${level.minScore}-${next.minScore - 1} 分` : `${level.minScore} 分及以上`
        return { ...level, range }
    })
})

const RING_COLORS = {
    normal: '#2ec4a6',
    mild: '#f0b429',
    moderate: '#f08a2c',
    moderately_severe: '#f08a2c',
    severe: '#ee4b4b'
}

const ringStyle = computed(() => {
    const total = result.value?.totalScore || 0
    const max = result.value?.maxScore || 1
    const percent = Math.min(100, Math.round((total / max) * 100))
    const color = RING_COLORS[result.value?.level] || '#409eff'
    return { background: `conic-gradient(${color} ${percent}%, #edf1f4 0)` }
})

const choose = (index, value) => {
    answers.value[index - 1] = value
}

const prevPage = () => {
    if (pageIndex.value > 0) {
        pageIndex.value -= 1
    }
}

const nextPage = () => {
    const start = pageIndex.value * PAGE_SIZE.value
    const end = start + pageQuestions.value.length
    const missing = []
    for (let i = start; i < end; i += 1) {
        if (!(answers.value[i] >= 0)) {
            missing.push(i + 1)
        }
    }
    if (missing.length) {
        ElMessage.warning(`第 ${missing.join('、')} 题还没有作答`)
        return
    }
    if (pageIndex.value < totalPages.value - 1) {
        pageIndex.value += 1
    }
}

const submit = async () => {
    nextPage()
    if (answeredCount.value < total.value) {
        const firstMissing = answers.value.findIndex((value) => !(value >= 0))
        if (firstMissing >= 0) {
            pageIndex.value = Math.floor(firstMissing / PAGE_SIZE.value)
        }
        ElMessage.warning('还有题目没有作答，请完成后再提交')
        return
    }
    submitting.value = true
    // 计分在前端完成，后端只保存这条记录
    const scored = scoreTest(test.value, answers.value)
    const now = new Date()
    const localTime = `${now.getFullYear()}-${`${now.getMonth() + 1}`.padStart(2, '0')}-${`${now.getDate()}`.padStart(2, '0')} ${`${now.getHours()}`.padStart(2, '0')}:${`${now.getMinutes()}`.padStart(2, '0')}:${`${now.getSeconds()}`.padStart(2, '0')}`
    result.value = { ...scored, testCode: test.value.code, testName: test.value.name, createdAt: localTime }
    window.scrollTo({ top: 0, behavior: 'smooth' })

    try {
        const saved = await savePsychTestRecord({
            testCode: test.value.code,
            testName: test.value.name,
            totalScore: scored.totalScore,
            maxScore: scored.maxScore,
            level: scored.level,
            levelText: scored.levelText,
            riskFlag: scored.riskFlag ? 1 : 0,
            answers: answers.value
        })
        if (saved?.createdAt) {
            result.value.createdAt = saved.createdAt
        }
    } catch (e) {
        console.error('保存测评记录失败', e)
        ElMessage.warning('这次结果没有保存成功，登录后重试可以留下记录')
    } finally {
        submitting.value = false
    }
}

const restart = () => {
    result.value = null
    answers.value = new Array(total.value).fill(-1)
    pageIndex.value = 0
    window.scrollTo({ top: 0, behavior: 'smooth' })
}

const goBack = () => {
    router.push('/psych-tests')
}

const goRecords = () => {
    router.push('/psych-tests')
}

onMounted(() => {
    answers.value = new Array(total.value).fill(-1)
})
</script>

<style lang="scss" scoped>
.detail-page {
    background: linear-gradient(180deg, #f6fafb 0%, #f4f8fc 100%);
    min-height: calc(100vh - 200px);
    padding: 28px 24px 64px;
}

.content {
    max-width: 880px;
    margin: 0 auto;
}

.back-link {
    font-size: 13px;
    color: #7d8f9c;
    cursor: pointer;
    margin-bottom: 16px;

    &:hover {
        color: #34a882;
    }
}

.state-tip {
    text-align: center;
    color: #8896a4;
    padding: 60px 0;
    font-size: 14px;
}

.quiz-head {
    background: #fff;
    border-radius: 20px;
    padding: 26px 28px;
    border: 1px solid #eef3f6;

    .head-top {
        display: flex;
        gap: 16px;
        align-items: flex-start;
    }

    .icon {
        width: 52px;
        height: 52px;
        flex: none;
        border-radius: 16px;
        background: #f1f9fc;
        display: flex;
        align-items: center;
        justify-content: center;
        font-size: 26px;
    }

    h1 {
        margin: 0 0 8px;
        font-size: 22px;
        color: #23323f;
    }

    .head-desc {
        margin: 0;
        font-size: 13px;
        line-height: 1.8;
        color: #6b7c8a;
    }

    .meta-row {
        display: flex;
        flex-wrap: wrap;
        gap: 20px;
        margin-top: 18px;
        padding-top: 16px;
        border-top: 1px dashed #e8eff3;
        font-size: 12px;
        color: #8aa0ae;
    }
}

.quiz-body {
    background: #fff;
    border-radius: 20px;
    padding: 24px 28px;
    border: 1px solid #eef3f6;
    margin-top: 16px;
}

.quiz-progress {
    margin-bottom: 20px;

    .progress-text {
        font-size: 13px;
        color: #6b7c8a;
        margin-bottom: 10px;

        b {
            color: #34a882;
        }

        .done {
            float: right;
            color: #9aabb8;
        }
    }

    .bar {
        height: 6px;
        border-radius: 999px;
        background: #eef2f5;
        overflow: hidden;
    }

    .bar-inner {
        height: 100%;
        border-radius: 999px;
        background: linear-gradient(90deg, #6fd3bd, #63b8e8);
        transition: width 0.3s;
    }
}

.question {
    padding: 18px 0;
    border-bottom: 1px dashed #eef3f6;

    &:last-child {
        border-bottom: none;
    }
}

.question-title {
    display: flex;
    gap: 10px;
    font-size: 15px;
    color: #23323f;
    line-height: 1.7;
    margin-bottom: 12px;

    .index {
        flex: none;
        width: 22px;
        height: 22px;
        border-radius: 50%;
        background: #eaf7f3;
        color: #34a882;
        font-size: 12px;
        display: flex;
        align-items: center;
        justify-content: center;
        margin-top: 3px;
    }
}

.option-list {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
    gap: 10px;
    margin-left: 32px;
}

.option {
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 11px 14px;
    border-radius: 12px;
    border: 1px solid #e8eff3;
    background: #fbfdfe;
    font-size: 13px;
    color: #5b6b7a;
    cursor: pointer;
    transition: all 0.18s;
    text-align: left;

    .dot {
        width: 14px;
        height: 14px;
        border-radius: 50%;
        border: 2px solid #cfdde5;
        flex: none;
        transition: all 0.18s;
    }

    &:hover {
        border-color: #9fd8c9;
        background: #f6fcfa;
    }

    &.selected {
        border-color: #52c2a4;
        background: #eefaf6;
        color: #1f8f74;
        font-weight: 500;

        .dot {
            border-color: #52c2a4;
            background: radial-gradient(circle, #52c2a4 0 4px, transparent 5px);
        }
    }
}

.quiz-foot {
    display: flex;
    justify-content: center;
    gap: 12px;
    margin-top: 24px;
    padding-top: 20px;
    border-top: 1px dashed #eef3f6;
}

.report-card {
    background: #fff;
    border-radius: 22px;
    padding: 40px 32px 28px;
    border: 1px solid #eef3f6;
    text-align: center;
}

.score-ring {
    width: 170px;
    height: 170px;
    border-radius: 50%;
    margin: 0 auto 22px;
    display: flex;
    align-items: center;
    justify-content: center;
}

.score-inner {
    width: 138px;
    height: 138px;
    border-radius: 50%;
    background: #fff;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;

    b {
        font-size: 38px;
        color: #23323f;
        line-height: 1;
    }

    span {
        font-size: 12px;
        color: #9aabb8;
        margin-top: 6px;
    }
}

.level-text {
    margin: 0 0 8px;
    font-size: 24px;
    color: #23323f;
}

.report-name {
    margin: 0 0 16px;
    font-size: 13px;
    color: #9aabb8;
}

.summary {
    margin: 0 auto 20px;
    max-width: 600px;
    font-size: 14px;
    line-height: 1.9;
    color: #5b6b7a;
}

.risk-alert {
    text-align: left;
    margin: 0 auto 20px;
    max-width: 640px;
}

.suggestions {
    text-align: left;
    max-width: 640px;
    margin: 0 auto;
    background: #f7fbfc;
    border-radius: 14px;
    padding: 18px 22px;

    h3 {
        margin: 0 0 10px;
        font-size: 14px;
        color: #23323f;
    }

    ul {
        margin: 0;
        padding: 0;
    }

    li {
        list-style: disc;
        margin-left: 18px;
        font-size: 13px;
        line-height: 2;
        color: #5b6b7a;
    }
}

.report-actions {
    display: flex;
    justify-content: center;
    gap: 12px;
    margin-top: 26px;
}

.report-time {
    margin: 16px 0 0;
    font-size: 12px;
    color: #9aabb8;
}

.info-card {
    background: #fff;
    border-radius: 20px;
    padding: 28px 30px 32px;
    border: 1px solid #eef3f6;
    margin-top: 18px;

    h2 {
        font-size: 18px;
        color: #23323f;
        margin: 26px 0 12px;

        &:first-child {
            margin-top: 0;
        }
    }

    h3 {
        font-size: 15px;
        color: #33475a;
        margin: 18px 0 8px;
    }

    .intro {
        margin: 0;
        font-size: 13px;
        line-height: 2;
        color: #6b7c8a;
    }

    ul {
        margin: 0;
        padding: 0;
    }

    li {
        list-style: disc;
        margin-left: 20px;
        font-size: 13px;
        line-height: 2;
        color: #6b7c8a;
    }
}

.level-table {
    width: 100%;
    border-collapse: collapse;
    font-size: 13px;

    th,
    td {
        text-align: left;
        padding: 10px 12px;
        border-bottom: 1px solid #eef3f6;
        color: #5b6b7a;
    }

    th {
        color: #8aa0ae;
        font-weight: 500;
        background: #f8fbfc;
    }

    td:first-child {
        white-space: nowrap;
        color: #23323f;
    }
}

.disclaimer {
    margin-top: 22px;
    padding: 16px 18px;
    border-radius: 14px;
    background: #fff8ee;
    font-size: 13px;
    line-height: 1.9;
    color: #8a6a3a;

    strong {
        color: #9a5b1f;
    }
}

@media (max-width: 768px) {
    .detail-page {
        padding: 20px 14px 44px;
    }

    .quiz-head,
    .quiz-body,
    .info-card,
    .report-card {
        padding: 20px 18px;
    }

    .option-list {
        grid-template-columns: 1fr;
        margin-left: 0;
    }

    .quiz-progress .progress-text .done {
        float: none;
        display: block;
        margin-top: 4px;
    }

    .report-actions {
        flex-direction: column;
    }
}
</style>
