<template>
    <div class="favorites-container">
        <div class="header-section">
            <div class="header-content">
                <el-image :src="iconUrl" style="width: 60px;height: 60px"></el-image>
                <h1>我的收藏</h1>
            </div>
        </div>
        <div class="content">
            <!-- 三种状态互斥展示：加载中 / 空列表 / 正常列表 -->
            <div v-if="loading" class="state-tip">加载中...</div>

            <div v-else-if="list.length === 0" class="empty-box">
                <div class="empty-icon">📚</div>
                <p class="empty-text">还没有收藏任何文章</p>
                <el-button type="primary" round @click="goKnowledge">去知识库逛逛</el-button>
            </div>

            <div v-else>
                <div class="count-tip">共收藏 {{ pagination.total }} 篇文章</div>
                <!-- 整行可点击进入详情；取消收藏按钮上的 .stop 阻止冒泡，避免顺带跳转 -->
                <div v-for="item in list" :key="item.id" class="favorite-item" @click="goDetail(item.id)">
                    <el-image class="cover" :src="getImage(item.coverImage)" fit="cover"></el-image>
                    <div class="info">
                        <h3 class="title">{{ item.title }}</h3>
                        <div class="meta">
                            <el-tag size="small" effect="light">{{ item.categoryName || '未分类' }}</el-tag>
                            <span>{{ item.authorName || '匿名' }}</span>
                            <span>{{ dayjs(item.updatedAt).format('YYYY-MM-DD') }}</span>
                            <span>收藏于 {{ item.favoritedAt || '-' }}</span>
                        </div>
                        <p class="summary">{{ item.summary || '暂无摘要' }}</p>
                    </div>
                    <div class="actions">
                        <!-- .stop：只取消收藏，不触发外层条目的点击跳转 -->
                        <el-button text type="danger" @click.stop="handleRemove(item)">取消收藏</el-button>
                    </div>
                </div>

                <div class="pagination-wrapper">
                    <!-- current-change：用户点页码后触发，回调里重新请求对应页数据 -->
                    <el-pagination
                        layout="prev, pager, next"
                        :page-size="pagination.size"
                        :total="pagination.total"
                        :current-page="pagination.current"
                        @current-change="handlePage" />
                </div>
            </div>
        </div>
    </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { dayjs, ElMessage, ElMessageBox } from 'element-plus'
import { getMyFavorites, removeFavorite } from '@/api/frontend'
import { fileBaseUrl } from '@/config/index.js'

const router = useRouter()
const iconUrl = new URL('@/assets/images/book.png', import.meta.url).href

const list = ref([])        // 当前页的收藏文章列表
const loading = ref(false)  // 是否正在加载，控制"加载中"与列表的互斥展示
// 分页参数：current 当前页，size 每页条数，total 总条数（由后端返回）
const pagination = reactive({ current: 1, size: 5, total: 0 })

// 封面图处理：后端存的是相对路径，拼上文件服务器前缀；没有封面则用默认图
const getImage = (url) => {
    return url ? fileBaseUrl + url : 'https://file.itndedu.com/psychology_ai.png'
}

// 拉取当前页的收藏列表
const loadList = async () => {
    loading.value = true
    try {
        // 后端分页接口，返回 { records: 文章数组, total: 总条数 }
        const res = await getMyFavorites({ current: pagination.current, size: pagination.size })
        list.value = res?.records || []
        pagination.total = res?.total || 0
    } catch (e) {
        console.error('加载收藏失败', e)
        ElMessage.error('加载收藏失败，请稍后重试')
    } finally {
        // 无论成功失败都要关闭 loading
        loading.value = false
    }
}

// 翻页：更新页码后重新请求
const handlePage = (page) => {
    pagination.current = page
    loadList()
}

// 点击整个条目 → 进入文章详情
const goDetail = (id) => {
    router.push(`/knowledge/article/${id}`)
}

// 空状态时的"去知识库逛逛"
const goKnowledge = () => {
    router.push('/knowledge')
}

// 取消收藏（先确认，再请求，最后刷新列表）
const handleRemove = async (item) => {
    // ① 二次确认，防止误点；用户点"取消"会让 Promise reject，这里静默返回
    try {
        await ElMessageBox.confirm(`确定取消收藏《${item.title}》吗？`, '提示', {
            confirmButtonText: '确定',
            cancelButtonText: '取消',
            type: 'warning'
        })
    } catch {
        return
    }
    try {
        await removeFavorite(item.id)
        ElMessage.success('已取消收藏')
        // ② 删掉的是当前页最后一条时，往前翻一页，避免停留在空页
        if (list.value.length === 1 && pagination.current > 1) {
            pagination.current -= 1
        }
        // ③ 重新拉取，保证列表和总条数同步更新
        loadList()
    } catch (e) {
        ElMessage.error('取消收藏失败，请稍后重试')
    }
}

// 进入页面就加载第一页
onMounted(loadList)
</script>

<style lang="scss" scoped>
.favorites-container {
    background: linear-gradient(135deg, #fafbfc 0%, #f7f9fc 50%, #f2f6fa 100%);
    min-height: calc(100vh - 200px);

    .header-section {
        background: linear-gradient(135deg, #f59e0b 0%, #8b5cf6 100%);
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

        .state-tip {
            padding: 60px 0;
            text-align: center;
            color: #9ca3af;
        }

        .empty-box {
            padding: 60px 0;
            text-align: center;
            background: white;
            border-radius: 12px;
            box-shadow: 0 4px 6px rgba(0, 0, 0, 0.05);
            .empty-icon {
                font-size: 42px;
                margin-bottom: 12px;
            }
            .empty-text {
                color: #9ca3af;
                margin-bottom: 20px;
            }
        }

        .count-tip {
            margin-bottom: 12px;
            font-size: 13px;
            color: #9ca3af;
        }

        .favorite-item {
            display: flex;
            align-items: center;
            gap: 16px;
            padding: 16px;
            margin-bottom: 14px;
            background: white;
            border-radius: 12px;
            box-shadow: 0 4px 6px rgba(0, 0, 0, 0.05);
            cursor: pointer;
            transition: all 0.25s ease;

            &:hover {
                transform: translateY(-2px);
                box-shadow: 0 10px 20px rgba(139, 92, 246, 0.12);
            }

            .cover {
                width: 160px;
                height: 100px;
                border-radius: 8px;
                flex-shrink: 0;
                background: #f3f4f6;
            }

            .info {
                flex: 1;
                min-width: 0;
                .title {
                    font-size: 18px;
                    color: #111827;
                    margin-bottom: 8px;
                    overflow: hidden;
                    text-overflow: ellipsis;
                    white-space: nowrap;
                }
                .meta {
                    display: flex;
                    align-items: center;
                    gap: 14px;
                    font-size: 12px;
                    color: #9ca3af;
                    margin-bottom: 8px;
                }
                .summary {
                    font-size: 13px;
                    color: #6b7280;
                    line-height: 1.5;
                    display: -webkit-box;
                    -webkit-line-clamp: 2;
                    -webkit-box-orient: vertical;
                    overflow: hidden;
                }
            }

            .actions {
                flex-shrink: 0;
            }
        }

        .pagination-wrapper {
            display: flex;
            justify-content: center;
            margin: 20px 0;
        }
    }
}
</style>
