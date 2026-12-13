import service from '@/utils/request'
//前台接口
export const register = (data) => {
    return service.post('/user/add', data)
}
//新建会话
export const startSession = (data) => {
    return service.post('/psychological-chat/session/start', data)
}
//获取会话列表
export const getSessionList = (params) => {
    return service.get('/psychological-chat/sessions', { params })
}

//删除会话列表中的某一会话
export const deleteSession = (sessionId) => {
    return service.delete(`/psychological-chat/sessions/${sessionId}`)
}
//获取会话详情
export const getSessionDetail = (sessionId) => {
    return service.get(`/psychological-chat/sessions/${sessionId}/messages`)
}

export const getSessionEmotion = (sessionId) => {
    return service.get(`/psychological-chat/session/${sessionId}/emotion`)
}
//添加情绪日记
export const addEmotionDiary = (data) => {
    return service.post('/emotion-diary', data)
}

export const getMyDiaryPage = (params) => {
    return service.get('/emotion-diary/my/page', { params })
}

export const getMyDiaryOfDay = (date) => {
    return service.get(`/emotion-diary/my/date/${date}`)
}
//知识库得到文章列表
export const getKnowledgeList = (params) => {
    return service.get('/knowledge/article/page', { params })
}

export const getKnowledgeDetail = (articleId) => {
    return service.get(`/knowledge/article/${articleId}`)
}

// ===== 文章收藏 =====
export const addFavorite = (articleId) => {
    return service.post(`/favorite/${articleId}`)
}

export const removeFavorite = (articleId) => {
    return service.delete(`/favorite/${articleId}`)
}

export const checkFavorite = (articleId) => {
    return service.get(`/favorite/check/${articleId}`)
}

export const getMyFavorites = (params) => {
    return service.get('/favorite/page', { params })
}

// ===== 心理测试 =====
// 心理测评：题目与计分都在前端（src/data/psychTests/），后端只保存记录
export const savePsychTestRecord = (data) => {
    return service.post('/psych-test/record', data)
}

export const getPsychTestRecords = () => {
    return service.get('/psych-test/records/my')
}