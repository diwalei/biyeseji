<template>
    <!-- dialogvisible的值用来关闭打开弹窗 -->
    <el-dialog
        :title="isEdit ? '编辑文章' : '新增文章'"
        v-model="dialogVisible"
        width="50%"
        @close="handleClose"
    >
        <el-form :model="formData" :rules="rules" ref="formRef" label-width="120px">
            <el-form-item label="文章标题" prop="title">
                <el-input v-model="formData.title" placeholder="请输入文章标题" maxlength="200" show-word-limit clearable />
            </el-form-item>
            <!-- "prop=""categoryId"""	"连接""数据字段""和""校验规则""的钥匙" -->
            <el-form-item label="所属分类" prop="categoryId">
                <!-- 提交表单时，为选中的id,下拉框选项为父组件传递的分类集合 -->
                 <!-- ":value=""item.value"""	用户选中后，真正存到 formData.categoryId 里的值（数字 id，比如 1） -->
                  <!-- Vue 的列表渲染标识——key 必须唯一，否则 Vue 不知道哪个选项对应哪个 -->
                <el-select v-model="formData.categoryId" placeholder="请选择分类">
                    <el-option v-for="item in props.categories" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
            </el-form-item>
            <el-form-item label="文章摘要" prop="summary">
                <el-input type="textarea" v-model="formData.summary" placeholder="请输入文章摘要(可选)" maxlength="1000" show-word-limit :rows="4" />
            </el-form-item>
            <el-form-item label="标签" prop="tags">
                <!-- 调用提交函数时才处理标签传递的字符串 将tags赋值-->
                <el-select v-model="formData.tagArray" placeholder="请输入文章标签(逗号分隔)" multiple filterable allow-create style="width: 100%">
                    <el-option v-for="tag in commonTags" :key="tag" :label="tag" :value="tag" />
                </el-select>
            </el-form-item>
            <el-form-item label="封面图片">
                <div class="cover-upload">
                    <!-- handleUploadRequest"""	劫持默认上传行为：不用 Element Plus 自带的上传逻辑，改由我们自己写函数上传 -->
                     <!-- "accept=""image/*"""	文件选择器里只允许选图片（其他文件灰掉） -->
                    <el-upload
                        class="avatar-uploader"
                        action="#"
                        :before-upload="beforeUpload"
                        :http-request="handleUploadRequest"
                        :show-file-list="false"
                        accept="image/*"
                    >
                        <div v-if="!imgUrl" class="cover-placeholder">
                            <p>点击上传封面</p>
                        </div>
                        <img v-else :src="imgUrl" class="cover-image" alt="封面图片" />
                    </el-upload>
                    <div v-if="imgUrl" class="cover-remove">
                        <el-button type="danger" size="mini" @click="handleRemove">移除封面</el-button>
                    </div>
                </div>
            </el-form-item>
            <el-form-item label="文章内容" prop="content">
                <RichTextEditor
                    v-model="formData.content"
                    placeholder="请输入文章内容，支持富文本格式\n\n可以使用加粗、斜体、列表、标题等格式来丰富文章内容。"
                    :maxCharCount="5000"
                    @change="handleContentChange"  
                    @created="handleEditorCreated"
                    min-height="400px"
                    />
            </el-form-item>
        </el-form>
        <div v-if="btnPreview">
            <h3>内容预览</h3>
            <div v-html="formData.content"></div>
        </div>
        <template #footer>
            <el-button @click="btnPreview = !btnPreview">{{ btnPreview ? '隐藏预览' : '预览效果' }}</el-button>
            <el-button @click="handleClose">取消</el-button>
            <el-button type="primary" @click="handleSubmit" :loading="loading">{{ isEdit ? '更新文章' : '创建文章' }}</el-button>
        </template>
    </el-dialog>
</template>
<script setup>
import { ref, reactive, computed, nextTick, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { uploadFile, createArticle, updateArticle } from '@/api/admin'
import { fileBaseUrl } from '@/config/index.js'
import RichTextEditor from '@/components/RichTextEditor.vue'
//接受父组件传递的参数，只有父组件才可以修改其中的属性
const props = defineProps({
    modelValue: {
        type: Boolean,
        default: false
    },
    categories: {
        type: Array,
        default: () => []
    },
    article: {
        type: Object,
        default: null
    }
})

const emit = defineEmits(['update:modelValue', 'success'])
//监听父组件的状态变化。
const dialogVisible = computed({
    get() {
        return props.modelValue
    },
    //修改计算属性，可以，传递到父组件修改。val为dialogvisible的值，update为内置事件
    set(val) {
        emit('update:modelValue', val)
    }
})
//判断文章是否有id.两个！转换成Boole类型
const isEdit = computed(() => !!props.article?.id)

// 监听父组件编辑数据
// 同一个组件实例，每次打开弹窗时数据都不一样 ——所以必须监听`props.article` 的变化， 每次变化都重新回填表单 。

// ### 原因 2：props 变化时表单不会自动跟着变props.article 和 formData 是两个独立的数据 ——props.article 变了，formData 不会自动跟着变。
// 必须手动把 props.article 的值"拷"进 formData。
// 回调函数——当 props.article 变化时，自动执行，新值通过 newVal 传进来
watch(() => props.article, (newVal) => {
    if (newVal) {
        nextTick(() => {
            // newVal 里的所有字段，拷贝到 formData 上
            Object.assign(formData, newVal)
            // 使用现有ID，把文章 id 存到 businessId ——提交时用这个 id 调用"更新"接口（而不是"创建"接口）
            businessId.value = newVal.id
            // 封面Url拼接封面图的完整 URL ——后端返回的是相对路径`/files/cover/uuid.png` ，前端要拼接上服务器地址`http://localhost:1236` 才能显示预览图。
            imgUrl.value = fileBaseUrl + newVal.coverImage
        })
    }
})

const handleClose = () => {
    // 重置表单
    formRef.value.resetFields()
    // 重置ID
    businessId.value = null
    // 重置标签
    formData.tagArray = []
    // 重置封面图片和数据
    handleRemove()
    emit('update:modelValue', false)
}

// 表单数据
const formData = reactive({
    "title": "",
    "content": "",
    "coverImage": "",
    "categoryId": "",
    "summary": "",
    "tags": "",
    "id": ""
})

const rules = reactive({
    title: [
        { required: true, message: '请输入文章标题', trigger: 'blur' },
        { max: 200, message: '文章标题最多200个字符', trigger: 'blur' }
    ],
    categoryId: [
        { required: true, message: '请选择分类', trigger: 'change' }
    ],
    content: [
        { required: true, message: '请输入文章内容', trigger: 'blur' },
        { max: 5000, message: '文章内容最多5000个字符', trigger: 'blur' }
    ],
})

const commonTags = [
  '情绪管理', '焦虑', '抑郁', '压力', '睡眠', 
  '冥想', '正念', '放松', '心理健康', '自我成长',
  '人际关系', '工作压力', '学习方法', '生活技巧'
]

// 上传
const imgUrl = ref('')
const beforeUpload = (file) => {
    // 针对上传的文件进行校验
    console.log(file)
    const isImage = file.type.startsWith('image/')
    const isLt5M = file.size / 1014 / 1014 < 5
    if (!isImage) {
        ElMessage.error('上传封面图片，请选择图片文件')
        return false
    }
    if (!isLt5M) {
        ElMessage.error('上传封面图片，图片大小不能超过5MB')
        return false
    }
    return true
}
// 后端保存新文件到 ./files/cover/新UUID.png
const businessId = ref(null)
const handleUploadRequest = async ({ file }) => {
    // ① 生成一个临时 UUID 作为 businessId（关联这次上传）
    businessId.value = crypto.randomUUID()

    // ② 调用你自己的 api 上传（不是 Element Plus 默认的）
    const fileRes = await uploadFile(file, {
        businessId: businessId.value
    })

    // ③ 拿到后端返回的 filePath（比如 "/files/cover/xxx.png"）
    //    拼接完整 URL 显示预览图
    imgUrl.value = fileBaseUrl + fileRes.filePath

    // ④ 把 filePath 存到 formData，提交表单时一起发给后端（相对路径）
    formData.coverImage = fileRes.filePath
}

const handleRemove = () => {
    imgUrl.value = ''            // 清空预览图 → v-if 切回占位符
    formData.coverImage = ''     // 清空表单字段 → 提交时不带封面
}

// 富文本内容开始变化时回调
const handleContentChange = (data) => {
    console.log(data, '富文本内容')
    formData.content = data.html
}
//编辑器创建完成后，回调
//初始变量存储富文本实例
const editorInstance = ref(null)
const handleEditorCreated = (editor) => {
  editorInstance.value = editor
// 因为编辑器刚创建时 DOM 还没完全渲染好，直接`setHtml` 可能失败
// `nextTick` 等 Vue 更新完 DOM 再调用，确保万无一失。
  if (formData.content && editor) {
    nextTick(() => {
      editor.setHtml(formData.content)    // ← 把旧内容灌进编辑器
    })
  }
}

const btnPreview = ref(false)

// 提交
const formRef = ref()
const loading = ref(false)
const handleSubmit = () => {
    formRef.value.validate((valid, fields) => {
        if (valid) {
            loading.value = true
        }
        console.log(formData, 'FormData')
        //解构formdata，单独将tags传进去。对象属性的合并。
        const submitData = {
            ...formData,
            tags: formData.tagArray.join(',')
        }
        delete submitData.tagArray
        
        if (!isEdit.value) {
            submitData.id = businessId.value
            createArticle(submitData).then(res => {
                loading.value = false
                emit('success')
            })
        } else {
            updateArticle(props.article.id, submitData).then(res => {
                loading.value = false
                emit('success')
            })
        }

        

    })
}
</script>
<style lang="scss" scoped>
.cover-placeholder {
    width: 200px;
    height: 120px;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    color: #8b949e;
    background: #f6f8fa;
}
.cover-image {
    width: 200px;
    height: 120px;
    display: block;
}
</style>
