import axios from 'axios'
import { ElMessage } from 'element-plus'

// 创建axios实例
const service = axios.create({
  baseURL: '/api', // 请求的前缀
  timeout: 15000, // 请求的超时时间（AI 接口较慢，别太短）
})

// 请求拦截器
service.interceptors.request.use(
  (config) => {
    // 在发送请求之前做些什么
    const token = localStorage.getItem('token')
    if (token) {
      config.headers['token'] = token
    }
    return config
  },
  (error) => {
    // 对请求错误做些什么
    return Promise.reject(error)
  }
)

// 统一的业务错误提示
const showError = (msg) => {
  ElMessage.error(msg || '操作失败')
}

// 响应拦截器：成功时直接把业务数据吐出来，失败时统一 reject
service.interceptors.response.use(
  (response) => {
    const { data, config } = response

    // 后端约定：code=200 才算成功
    if (data && data.code === '200') {
      return data.data
    }

    // 错误提示：校验类错误的具体原因在 data 字段里，业务异常在 msg 里
    // 取第一个能用的文案 —— 如果 data.data 是个非空字符串就用它，否则用 data.msg，再没有就用“操作失败”。
    const msg = (typeof data?.data === 'string' && data.data) || data?.msg || '操作失败'

    // token 失效：清理登录态并跳登录页
    if (data && data.code === '-1') {
      const err = new Error(msg)
      err.code = data.code
      // 告诉调用方“这个错误我已经提示过了，你不用再弹一次”。
      err.handled = true
      //非登录页
      if (!config.url?.includes('/login')) {
        //清除信息
        localStorage.removeItem('token')
        localStorage.removeItem('userInfo')
        showError(msg || '登录过期，请重新登录')
        window.location.href = '/auth/login'
      } else {
        showError(msg)
      }
      // reject 能让 await 直接抛异常，跳进调用方的 catch，责任链才清晰。
      return Promise.reject(err)
    }

    // 其他业务失败：提示并 reject，避免调用方把失败当成成功
    showError(msg)
    const error = new Error(msg)
    error.code = data?.code
    error.payload = data
    error.handled = true
    return Promise.reject(error)
  },
  (error) => {
    // 网络/HTTP 层错误不在这里提示，交给调用方判断（或统一在 catch 里兜底）
    return Promise.reject(error)
  }
)

export default service
