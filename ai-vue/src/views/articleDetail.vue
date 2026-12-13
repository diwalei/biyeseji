<template>
    <div class="articleDetail-container">
        <div class="header-section">
            <div class="header-content">
                <el-image :src="iconUrl" style="width: 60px;height: 60px"></el-image>
                <h1>知识文章详情</h1>
            </div>
        </div>
        <div class="content">
            <div class="diary-card">
                <p class="title">文章信息</p>

                <div class="sub-title">
                    <!-- 标签 -->
                    <el-tag size="large" class="category-tag">{{ articleDetail.categoryName }}</el-tag>
                    <div class="flex-box">
                        <el-icon><List /></el-icon>
                        <!-- 图标和日期 -->
                        <span>{{ dayjs(articleDetail.updatedAt).format('YYYY-MM-DD') }}</span>
                    </div>
                </div>
                <!-- 文章标题 -->
                <h1 class="article-title">{{ articleDetail.title }}</h1>
                <!-- 有数据才显示 -->
                <div class="summary-content" v-if="articleDetail.summary ">
                    <p>{{ articleDetail.summary }}</p>
                </div>
                
                <div :style="{marginTop: '20px'}" class="flex-box">
                   <div class="item flex-box">
                        <el-icon><Avatar /></el-icon>
                        <span>{{ articleDetail.authorName }}</span>
                    </div>
                    <div class="item flex-box">
                        <el-icon><Platform /></el-icon>
                        <span>{{ articleDetail.readCount }} 次阅读</span>
                    </div>
                    <div class="favorite-box">
                        <!-- 收藏按钮：已收藏=橙黄镂空+实心星+“已收藏”，未收藏=默认样式+空心星+“收藏” -->
                        <!-- :loading 在请求期间转圈并禁止再次点击，防止重复收藏 -->
                        <el-button
                            :type="favorited ? 'warning' : ''"
                            :plain="favorited"
                            round
                            :loading="favoriteLoading"
                            @click="toggleFavorite">
                            <el-icon style="margin-right: 4px">
                                <StarFilled v-if="favorited" />
                                <Star v-else />
                            </el-icon>
                            {{ favorited ? '已收藏' : '收藏' }}
                        </el-button>
                        <!-- 仅登录后显示"我的收藏"入口，未登录展示也无意义（路由守卫会拦截） -->
                        <router-link v-if="isLoggedIn" to="/favorites" class="favorite-link">我的收藏</router-link>
                    </div>
                </div>
            </div>
            <div class="diary-card">
                <div class="title">正文内容</div>
                <div class="content-wrapper" v-html="formatContent(articleDetail.content)"></div>
                <div class="tags-content" v-if="articleDetail.tagArray && articleDetail.tagArray.length">
                    <h4 class="tags-title"> 相关标签 </h4>
                    <div class="tags-list">
                        <el-tag v-for="tag in articleDetail.tagArray" :key="tag" type="info" effect="light" class="tag-item">{{ tag }}</el-tag>
                    </div>
                </div>
            </div>
        </div>
    </div>
</template>
<script setup>
import { ref, onMounted, computed } from 'vue'
import { getKnowledgeDetail, checkFavorite, addFavorite, removeFavorite } from '@/api/frontend'
import { dayjs, ElMessage } from 'element-plus'
import { Avatar, Star, StarFilled } from '@element-plus/icons-vue'
import { useRouter } from 'vue-router'

const iconUrl = new URL('@/assets/images/book.png', import.meta.url).href

// 文章 id 来自路由参数 /knowledge/article/:id（路由配置了 props: true，所以这里能直接接收）
const props = defineProps({
    id: String
})

const router = useRouter()
// 文章详情数据，初始为空对象，避免模板访问 undefined.xxx 报错
const articleDetail = ref({})

// ===== 收藏 =====
const favorited = ref(false)        // 当前文章是否已收藏，决定按钮的样式和文案
const favoriteLoading = ref(false)  // 收藏请求是否进行中，用于按钮 loading + 防止重复点击
// 是否登录：从 localStorage 里有没有 token 判断，模板里收藏按钮和"我的收藏"链接都依赖它
const isLoggedIn = computed(() => !!localStorage.getItem('token'))

// 查询当前用户是否已收藏这篇文章（只在进入页面时调用一次）
const loadFavoriteState = async () => {
    // 未登录就不查了，按钮保持"收藏"初始态
    if (!isLoggedIn.value) return
    try {
        // 后端返回 Boolean：true=已收藏，false=未收藏
        favorited.value = await checkFavorite(props.id)
    } catch (e) {
        // 未登录或接口异常时按未收藏处理，不影响文章内容展示
        favorited.value = false
    }
}

// 点击收藏按钮：已收藏则取消，未收藏则收藏
const toggleFavorite = async () => {
    // ① 未登录：提示并跳转登录页，redirect 带上本页地址，登录成功后自动回到这篇文章
    if (!isLoggedIn.value) {
        ElMessage.warning('登录后才能收藏哦~')
        router.push({ path: '/auth/login', query: { redirect: `/knowledge/article/${props.id}` } })
        return
    }
    // ② 上锁：按钮进入 loading，同时避免用户连续点击造成重复请求
    favoriteLoading.value = true
    try {
        if (favorited.value) {
            // 已收藏 → 调用取消收藏接口，成功后再翻转状态
            await removeFavorite(props.id)
            favorited.value = false
            ElMessage.success('已取消收藏')
        } else {
            // 未收藏 → 调用收藏接口，成功后再翻转状态
            await addFavorite(props.id)
            favorited.value = true
            ElMessage.success('收藏成功，可在「我的收藏」中查看')
        }
    } catch (e) {
        // 请求失败：状态不改，避免出现"界面显示已收藏但服务端没存上"的假象
        console.error('收藏操作失败', e)
        ElMessage.error('操作失败，请稍后重试')
    } finally {
        // ③ 无论成功或失败都解锁按钮
        favoriteLoading.value = false
    }
}

// 简单的富文本整理：换行转 <br>，并支持 **粗体** / *斜体* 写法，配合模板 v-html 渲染
const formatContent = (content) => {
  if (!content) return ''
  
  // 基本的HTML清理和格式化
  let formatted = content
      .replace(/\n/g, '<br>')
      .replace(/\*\*(.*?)\*\*/g, '<strong>$1</strong>')
      .replace(/\*(.*?)\*/g, '<em>$1</em>')
  
  return formatted
}

onMounted(() => {
    // 拉取文章详情（标题、正文、作者、阅读数等）
    getKnowledgeDetail(props.id).then(res => {
        articleDetail.value = res
    })
    // 查询收藏状态，决定按钮显示"收藏"还是"已收藏"
    loadFavoriteState()
})
</script>

<style lang="scss" scoped>
.articleDetail-container {
    background: linear-gradient(135deg, #fafbfc 0%, #f7f9fc 50%, #f2f6fa 100%);
    .flex-box {
        display: flex;
        align-items: center;
        .item {
            margin-right: 20px;
            span {
                margin-left: 5px;
            }
        }
        .favorite-box {
            margin-left: auto;
            display: flex;
            align-items: center;
            gap: 12px;
            .favorite-link {
                font-size: 13px;
                color: #8b5cf6;
                text-decoration: none;
                &:hover {
                    text-decoration: underline;
                }
            }
        }
    }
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
        .diary-card {
            margin-bottom: 20px;
            background: white;
            border-radius: 10px;
            padding: 20px;
            box-shadow: 0 4px 6px rgba(0, 0, 0, 0.05);
            .title {
                margin-bottom: 15px;
                font-size: 20px;
                font-weight: 600;
                color: #374151;
            }
            .sub-title {
                margin-top: 20px;
                display: flex;
                align-items: center;
                .category-tag {
                    margin-right: 20px;
                }
            }
            .article-title {
                font-size: 28px;
                font-weight: bold;
                color: #111827;
                margin-top: 30px;
                margin-bottom: 10px;
            }
            .summary-content {
                background: rgba(126, 211, 33, 0.1);
                border-left: 4px solid #7ED321;
                padding: 10px 15px;
                border-radius: 0 8px 8px 0;
                position: relative;
            }
            .content-wrapper {
                font-size: 15px;
                color: #374151;
                :deep(p) {
                    margin-bottom: 10px;
                }
                :deep(h1),
                :deep(h2),
                :deep(h3),
                :deep(h4),
                :deep(h5),
                :deep(h6) {
                    margin: 15px 0 10px;
                    color: #111827;
                    font-weight: 600;
                }
                :deep(h2) {
                    font-size: 15px;
                    border-bottom: 2px solid #e5e7eb;
                    padding-bottom: 5px;
                }
                :deep(h3) {
                    font-size: 13px;
                }
                :deep(ul),
                :deep(ol) {
                    padding-left: 15px;
                    margin-bottom: 10px;
                }
                :deep(li) {
                    margin-bottom: 5px;
                }
            }
            .tags-content {
                margin-top: 20px;
                padding-top: 15px;
                border-top: 1px solid #e5e7eb;
                .tags-title {
                    margin-bottom: 10px;
                    font-size: 14px;
                    font-weight: 600;
                    color: #374151;
                }
                .tags-list {
                    display: flex;
                    flex-wrap: wrap;
                    gap: 10px;
                }
            }
        }
    }
}
</style>