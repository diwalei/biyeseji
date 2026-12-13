import service from '@/utils/request'

export function login(data) {
    return service.post('/user/login', data)
}


export function categoryTree() {
    return service.get('/knowledge/category/tree')
}

export function articlePage(params) {
     return service.get('/knowledge/article/page', { params })
}
//上传图片
export function uploadFile(file, businessInfo) {
    const formData = new FormData()
    formData.append('file', file)
    formData.append('businessType', 'ARTICLE')
    formData.append('businessId', businessInfo.businessId)
    formData.append('businessField', 'cover')

    return service.post('/file/upload', formData, {
        headers: {
            'Content-Type': 'multipart/form-data'
        }
    })
}

//新增文章
export function createArticle(data) {
    return service.post('/knowledge/article', data)
}

export function getArticleDetail(id) {
    return service.get(`/knowledge/article/${id}`)
}

//更新文章
export function updateArticle(id, data) {
    return service.put(`/knowledge/article/${id}`, data)
}
//改变文章状态
export function changeArticleStatus(id, data) {
    return service.put(`/knowledge/article/${id}/status`, data)
}
//删除文章
export function deleteArticle(id) {
    return service.delete(`/knowledge/article/${id}`)
}

export function getConsultationPage(params) {
    return service.get('/psychological-chat/sessions', { params })
}
//获取会话列表
export function getSessionDetail(sessionId) {
    return service.get(`/psychological-chat/sessions/${sessionId}/messages`)
}
//查询情绪页面
export function getEmotionalPage(params) {
    return service.get('/emotion-diary/admin/page', { params })
}
//删除情绪日志
export function deleteEmotional(id) {
    return service.delete(`/emotion-diary/admin/${id}`)
}

//数据分析接口
export function getAnalyticsOverview() {
    return service.get(`/data-analytics/overview`)
}

export function logout() {
    return service.post('/user/logout')
}

// ============ 后台用户管理 ============
// 分页查询用户
export function adminUserPage(params) {
    return service.get('/admin/users', { params })
}
// 管理员创建用户（普通用户 / 管理员）
export function adminUserCreate(data) {
    return service.post('/admin/users', data)
}
// 修改用户状态（封禁 / 解封）
export function adminUserUpdateStatus(userId, status) {
    return service.put(`/admin/users/${userId}/status`, { status })
}
// 删除用户（级联清理）
export function adminUserDelete(userId) {
    return service.delete(`/admin/users/${userId}`)
}
