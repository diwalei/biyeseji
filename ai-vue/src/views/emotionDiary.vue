<template>
    <div class="emotionDiary-container">
        <div class="header-section">
            <div class="header-content">
                <el-image :src="iconUrl" style="width: 60px;height: 60px"></el-image>
                <h1>情绪日志</h1>
            </div>
        </div>
        <div class="content">
            <el-alert
                v-if="todayRecorded"
                class="today-tip"
                type="success"
                :closable="false"
                show-icon
                title="今天已经记录过啦，再次提交会覆盖更新今天的内容" />
            <!-- 情绪评分 -->
            <div class="diary-card">
                <div class="title">今日情绪评分</div>
                <div class="section">
                    <p>您今天的整体情绪状态如何？(1-10分)</p>
                    <div class="rate">
                        <!-- 评分组件 -->
                        <el-rate 
                            v-model="diaryForm.moodScore"
                            :texts="emotionStatus"
                            show-text
                            :max="10"
                            size="large"
                        />
                    </div>
                </div>
            </div>
            <!-- 主要情绪 -->
            <div class="diary-card">
                <div class="title">主要情绪</div>
                <div class="emotion-grid">
                    <!-- 如果点击,则采用另一个class 添加selected-->
                    <div v-for="emotion in emotionOptions" :key="emotion.name" class="emotion-card" :class="{'selected': emotion.name === diaryForm.dominantEmotion}" @click="selectEmotion(emotion.name)">
                        <el-image :src="emotion.url" style="width: 50px;height: 50px"></el-image>
                        <div class="emotion-name">{{emotion.name}}</div>
                    </div>
                </div>
            </div>
            <!-- 详细记录 -->
            <div class="diary-card">
                <div class="title">详细记录</div>
                <div class="detail-form">
                    <div class="form-group">
                        <div class="form-label">情绪触发因素</div>
                        <el-input v-model="diaryForm.emotionTriggers" placeholder="今天什么事情影响了您的情绪？" type="textarea" :rows="3" maxLength="1000" show-word-limit></el-input>
                    </div>
                     <div class="form-group">
                        <div class="form-label">今日感想</div>
                        <el-input v-model="diaryForm.diaryContent" placeholder="写下您今天的想法、感受或发生的有趣事情..." type="textarea" :rows="5" maxLength="2000" show-word-limit></el-input>
                    </div>
                    <!-- 生活指标 -->
                    <div class="life-indicators">
                        <div class="indicator-group">
                            <div class="form-label">睡眠质量</div>
                           <el-select v-model="diaryForm.sleepQuality" placeholder="请选择">
                                <el-option label="很差" :value="1"></el-option>
                                <el-option label="较差" :value="2"></el-option>
                                <el-option label="一般" :value="3"></el-option>
                                <el-option label="良好" :value="4"></el-option>
                                <el-option label="优秀" :value="5"></el-option>
                            </el-select>
                        </div>
                        <div class="indicator-group">
                            <div class="form-label">压力水平</div>
                            <el-select v-model="diaryForm.stressLevel" placeholder="请选择">
                                <el-option label="很低" :value="1"></el-option>
                                <el-option label="较低" :value="2"></el-option>
                                <el-option label="中等" :value="3"></el-option>
                                <el-option label="较高" :value="4"></el-option>
                                <el-option label="很高" :value="5"></el-option>
                            </el-select>
                        </div>
                    </div>
                    <div class="action-buttons">
                        <el-button  @click="resetForm">重置</el-button>
                        <el-button type="primary" @click="submit">提交记录</el-button>
                    </div>
                </div>
            </div>
            <!-- 我的历史日记 -->
            <div class="diary-card history-card">
                <div class="title">
                    我的情绪日记
                    <span class="history-count">共 {{ historyTotal }} 篇</span>
                </div>
                <div v-if="historyList.length === 0" class="empty-tip">
                    还没有历史记录，写下今天的第一篇吧～
                </div>
                <div v-for="item in historyList" :key="item.id" class="history-item" @click="loadToForm(item)">
                    <div class="history-date">
                        <div class="day">{{ String(item.diaryDate).slice(8, 10) }}</div>
                        <div class="month">{{ String(item.diaryDate).slice(0, 7) }}</div>
                    </div>
                    <div class="history-main">
                        <div class="history-head">
                            <el-tag v-if="item.dominantEmotion" size="small" effect="light">{{ item.dominantEmotion }}</el-tag>
                            <span class="history-score">{{ item.moodScore }} / 10 分</span>
                            <span class="history-meta">睡眠 {{ item.sleepQuality || '-' }} · 压力 {{ item.stressLevel || '-' }}</span>
                        </div>
                        <div class="history-text">
                            {{ item.diaryContent || item.emotionTriggers || '（未填写内容）' }}
                        </div>
                    </div>
                    <div class="history-action">再编辑</div>
                </div>
                <div v-if="historyTotal > historyPagination.size" class="history-pagination">
                    <el-pagination
                        layout="prev, pager, next"
                        :current-page="historyPagination.current"
                        :page-size="historyPagination.size"
                        :total="historyTotal"
                        @current-change="handleHistoryPage" />
                </div>
            </div>
        </div>
    </div>
</template>
<script setup>
    import { dayjs, ElMessage } from 'element-plus'
    import { ref, reactive, onMounted } from 'vue'
    import { addEmotionDiary, getMyDiaryPage, getMyDiaryOfDay } from '@/api/frontend'

    // 情绪评分
    const emotionStatus = ['绝望崩溃', '消沉抑郁', '焦虑烦躁', '低落不悦', '平静淡然', '轻松惬意', '愉悦舒心', '欢欣满足', '兴奋欣喜', '极致幸福']

    // 情绪选项
    const emotionOptions = [
        { name: '开心', url: new URL('@/assets/images/开心.png', import.meta.url).href },
        { name: '平静', url: new URL('@/assets/images/平静.png', import.meta.url).href },
        { name: '焦虑', url: new URL('@/assets/images/焦虑.png', import.meta.url).href },
        { name: '悲伤', url: new URL('@/assets/images/悲伤.png', import.meta.url).href },
        { name: '兴奋', url: new URL('@/assets/images/兴奋.png', import.meta.url).href },
        { name: '疲惫', url: new URL('@/assets/images/疲惫.png', import.meta.url).href },
        { name: '惊讶', url: new URL('@/assets/images/惊讶.png', import.meta.url).href },
        { name: '困惑', url: new URL('@/assets/images/困惑.png', import.meta.url).href },
    ]

    const selectEmotion = (emotion) => {
        diaryForm.dominantEmotion = emotion
    }

    const diaryForm = reactive({    
        // 日期格式化
        diaryDate: dayjs().format('YYYY-MM-DD'),
        moodScore: null,
        dominantEmotion: '',
        emotionTriggers: '',
        diaryContent: '',
        sleepQuality: null,
        stressLevel: null
    })

    const resetForm = () => {
        // 将当前的数据和默认的数据合并
        Object.assign(diaryForm, {
            diaryDate: dayjs().format('YYYY-MM-DD'),
            moodScore: null,
            dominantEmotion: '',
            emotionTriggers: '',
            diaryContent: '',
            sleepQuality: null,
            stressLevel: null
        })
    }

    const submit = async () => {
        console.log(diaryForm)
        if (!diaryForm.moodScore) {
            ElMessage.error('请选择情绪评分')
            return
        }
        const isToday = diaryForm.diaryDate === dayjs().format('YYYY-MM-DD')
        try {
            await addEmotionDiary(diaryForm)
            ElMessage.success(isToday ? '提交成功，今天的情绪已记录' : `提交成功，已更新 ${diaryForm.diaryDate} 的记录`)
            // 立刻刷新历史列表，让用户看到"确实写进去了"
            await loadHistory()
            if (isToday) {
                todayRecorded.value = true
            }
            resetForm()
        } catch (e) {
            // 以前这里没有 catch，接口一失败就完全静默，看起来像"点了没反应"
            console.error('提交情绪日记失败', e)
            const status = e?.response?.status
            if (status === 404) {
                ElMessage.error('提交失败：后端缺少 /api/emotion-diary 接口')
            } else if (status === 403) {
                // 本项目对"不存在的接口"会返回空 403，而不是 404
                ElMessage.error('提交失败：接口不存在或请求被安全拦截')
            } else if (status === 401) {
                ElMessage.error('登录已过期，请重新登录')
            } else {
                ElMessage.error('提交失败：' + (e?.response?.data?.msg || e?.message || '请稍后重试'))
            }
        }
    }

    const iconUrl = new URL('@/assets/images/like.png', import.meta.url).href

    // ============ 历史日记 ============
    const historyList = ref([])
    const historyTotal = ref(0)
    const historyPagination = reactive({ current: 1, size: 5 })
    // 今天是否已经记录过（提交后用来提示"再次提交会覆盖"）
    const todayRecorded = ref(false)
    //加载历史日记
    const loadHistory = async () => {
        try {
            const res = await getMyDiaryPage({
                current: historyPagination.current,
                size: historyPagination.size
            })
            historyList.value = res?.records || []
            historyTotal.value = res?.total || 0
        } catch (e) {
            console.error('加载历史日记失败', e)
        }
    }

    const handleHistoryPage = (page) => {
        historyPagination.current = page
        loadHistory()
    }

    // 今天已经写过就把内容回填到表单，避免重复录入
    const loadToday = async () => {
        try {
            const res = await getMyDiaryOfDay(dayjs().format('YYYY-MM-DD'))
            if (res) {
                Object.assign(diaryForm, {
                    diaryDate: res.diaryDate,
                    moodScore: res.moodScore,
                    dominantEmotion: res.dominantEmotion || '',
                    emotionTriggers: res.emotionTriggers || '',
                    diaryContent: res.diaryContent || '',
                    sleepQuality: res.sleepQuality,
                    stressLevel: res.stressLevel
                })
                todayRecorded.value = true
            }
        } catch (e) {
            console.error('读取今日记录失败', e)
        }
    }

    // 点历史记录 -> 回填到表单，方便修改
    const loadToForm = (item) => {
        Object.assign(diaryForm, {
            diaryDate: item.diaryDate,
            moodScore: item.moodScore,
            dominantEmotion: item.dominantEmotion || '',
            emotionTriggers: item.emotionTriggers || '',
            diaryContent: item.diaryContent || '',
            sleepQuality: item.sleepQuality,
            stressLevel: item.stressLevel
        })
        ElMessage.info(`已载入 ${item.diaryDate} 的记录，修改后点提交即可覆盖`)
        window.scrollTo({ top: 0, behavior: 'smooth' })
    }

    onMounted(() => {
        loadHistory()
        loadToday()
    })
</script>
<style lang="scss" scoped>
    .emotionDiary-container {
    background: linear-gradient(135deg, #fafbfc 0%, #f7f9fc 50%, #f2f6fa 100%);
    .header-section {
        background: linear-gradient(135deg, #7ED321 0%, #F5A623 100%);
        color: white;
        padding: 48px;
        .header-content {
            display: flex;
            align-items: center;
            gap: 12px;
        }
    }
    .content {
        margin: 0 auto;
        width: 980px;
        padding: 20px;
        .diary-card {
            margin-bottom: 20px;
            background: white;
            border-radius: 10px;
            padding: 20px;
            box-shadow: 0 4px 6px rgba(0, 0, 0, 0.05);
            .title {
                margin-bottom: 20px;
                font-size: 25px;
                font-weight: 600;
                color: #374151;
            }
            .section {
                margin-bottom: 20px;
                p {
                    font-size: 15px;
                    color: #6B7280;
                    margin-bottom: 15px;
                }
            }
            .emotion-grid {
                display: flex;
                flex-wrap: wrap;
                gap: 10px;
                .emotion-card {
                    padding: 15px;
                    border: 2px solid #E5E7EB;
                    border-radius: 15px;
                    text-align: center;
                    cursor: pointer;
                    background: #F9FAFB;
                    .emotion-name {
                        margin-top: 10px;
                        padding: 0 75px;
                        color: #374151;
                    }
                    &.selected {
                        border-color: #7ED321;
                        background: #F0FDF4;
                        transform: translateY(-3px);
                    }
                }
            }
            .detail-form {
                .form-label {
                    margin: 10px 0;
                    color: #374151;
                }
                .life-indicators {
                    display: flex;
                    gap: 20px;
                    .indicator-group {
                        flex: 1;
                    }
                }
                .action-buttons {
                    margin-top: 40px
                }
            }
        }
        .today-tip {
            margin-bottom: 20px;
            border-radius: 10px;
        }
        .history-card {
            .history-count {
                margin-left: 10px;
                font-size: 14px;
                font-weight: 400;
                color: #9CA3AF;
            }
            .empty-tip {
                padding: 30px 0;
                text-align: center;
                color: #9CA3AF;
                font-size: 14px;
            }
            .history-item {
                display: flex;
                align-items: center;
                gap: 16px;
                padding: 14px;
                margin-bottom: 10px;
                border: 1px solid #EEF2F7;
                border-radius: 12px;
                cursor: pointer;
                transition: all 0.25s ease;
                &:hover {
                    border-color: #7ED321;
                    background: #F7FDF5;
                    transform: translateX(3px);
                }
                .history-date {
                    width: 70px;
                    text-align: center;
                    flex-shrink: 0;
                    .day {
                        font-size: 26px;
                        font-weight: 700;
                        color: #374151;
                        line-height: 1.1;
                    }
                    .month {
                        font-size: 12px;
                        color: #9CA3AF;
                    }
                }
                .history-main {
                    flex: 1;
                    min-width: 0;
                    .history-head {
                        display: flex;
                        align-items: center;
                        gap: 10px;
                        margin-bottom: 6px;
                        .history-score {
                            font-size: 14px;
                            font-weight: 600;
                            color: #7ED321;
                        }
                        .history-meta {
                            font-size: 12px;
                            color: #9CA3AF;
                        }
                    }
                    .history-text {
                        font-size: 13px;
                        color: #6B7280;
                        line-height: 1.5;
                        display: -webkit-box;
                        -webkit-line-clamp: 2;
                        -webkit-box-orient: vertical;
                        overflow: hidden;
                    }
                }
                .history-action {
                    flex-shrink: 0;
                    font-size: 13px;
                    color: #7ED321;
                }
            }
            .history-pagination {
                display: flex;
                justify-content: center;
                margin-top: 10px;
            }
        }
    }
}
</style>
