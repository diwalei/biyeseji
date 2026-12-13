<template>
    <div>
        <PageHead title="用户管理" />
        <TableSearch :formItem="formItem" @search="handleSearch" />

        <!-- 新建用户按钮 -->
        <div class="toolbar">
            <el-button type="primary" @click="openCreateDialog">
                <el-icon><Plus /></el-icon>&nbsp;新建用户
            </el-button>
        </div>

        <el-table :data="tableData" style="width: 100%">
            <el-table-column prop="id" label="ID" width="80" />
            <el-table-column label="用户">
                <template #default="scope">
                    <div class="user-cell">
                        <el-avatar :size="32">{{ scope.row.displayName?.charAt(0) }}</el-avatar>
                        <div class="user-meta">
                            <div class="user-name">{{ scope.row.displayName }}</div>
                            <div class="user-sub">@{{ scope.row.username }}</div>
                        </div>
                    </div>
                </template>
            </el-table-column>
            <el-table-column prop="email" label="邮箱" width="180" />
            <el-table-column prop="phone" label="手机号" width="130">
                <template #default="scope">{{ scope.row.phone || '-' }}</template>
            </el-table-column>
            <el-table-column label="角色" width="100">
                <template #default="scope">
                    <el-tag :type="scope.row.userType === 2 ? 'danger' : 'info'">
                        {{ scope.row.userTypeDisplayName }}
                    </el-tag>
                </template>
            </el-table-column>
            <el-table-column label="状态" width="100">
                <template #default="scope">
                    <el-tag :type="scope.row.status === 1 ? 'success' : 'danger'">
                        {{ scope.row.statusDisplayName }}
                    </el-tag>
                </template>
            </el-table-column>
            <el-table-column prop="createdAt" label="注册时间" width="170" />
            <el-table-column label="操作" width="220" fixed="right">
                <template #default="scope">
                    <!-- 封禁/解封 -->
                    <el-button
                        v-if="scope.row.status === 1"
                        text type="warning"
                        @click="handleToggleStatus(scope.row)"
                    >封禁</el-button>
                    <el-button
                        v-else
                        text type="success"
                        @click="handleToggleStatus(scope.row)"
                    >解封</el-button>
                    <el-button text type="danger" @click="handleDelete(scope.row)">删除</el-button>
                </template>
            </el-table-column>
        </el-table>

        <el-pagination
            style="margin-top: 25px"
            :page-size="pagination.size"
            layout="prev, pager, next"
            :total="pagination.total"
            @change="handleChange"
        />

        <!-- 新建用户弹窗 -->
        <el-dialog
            v-model="createDialogVisible"
            title="新建用户"
            width="520px"
            :close-on-click-modal="false"
        >
            <el-form ref="createFormRef" :model="createForm" :rules="createRules" label-width="90px">
                <el-form-item label="用户名" prop="username">
                    <el-input v-model="createForm.username" placeholder="字母/数字/下划线，3-50位" />
                </el-form-item>
                <el-form-item label="邮箱" prop="email">
                    <el-input v-model="createForm.email" placeholder="请输入邮箱" />
                </el-form-item>
                <el-form-item label="密码" prop="password">
                    <el-input v-model="createForm.password" type="password" show-password placeholder="至少6位" />
                </el-form-item>
                <el-form-item label="昵称" prop="nickname">
                    <el-input v-model="createForm.nickname" placeholder="选填" />
                </el-form-item>
                <el-form-item label="手机号" prop="phone">
                    <el-input v-model="createForm.phone" placeholder="选填，11位手机号" />
                </el-form-item>
                <el-form-item label="角色" prop="userType">
                    <el-select v-model="createForm.userType" style="width: 100%">
                        <el-option :value="1" label="普通用户" />
                        <el-option :value="2" label="管理员" />
                    </el-select>
                </el-form-item>
            </el-form>
            <template #footer>
                <el-button @click="createDialogVisible = false">取消</el-button>
                <el-button type="primary" :loading="creating" @click="handleCreate">确定</el-button>
            </template>
        </el-dialog>
    </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHead from '@/components/PageHead.vue'
import TableSearch from '@/components/TableSearch.vue'
import {
    adminUserPage,
    adminUserCreate,
    adminUserUpdateStatus,
    adminUserDelete
} from '@/api/admin'

// ============ 搜索区配置 ============
const formItem = [
    { comp: 'input', prop: 'username', label: '用户名', placeholder: '请输入用户名' },
    { comp: 'input', prop: 'email', label: '邮箱', placeholder: '请输入邮箱' },
    {
        comp: 'select',
        prop: 'userType',
        label: '角色',
        placeholder: '请选择角色',
        options: [
            { label: '普通用户', value: 1 },
            { label: '管理员', value: 2 }
        ]
    },
    {
        comp: 'select',
        prop: 'status',
        label: '状态',
        placeholder: '请选择状态',
        options: [
            { label: '正常', value: 1 },
            { label: '禁用', value: 0 }
        ]
    }
]

// ============ 列表 & 分页 ============
const tableData = ref([])
const pagination = reactive({
    current: 1,
    size: 10,
    total: 0
})

const handleChange = (page) => {
    pagination.current = page
    handleSearch()
}

const handleSearch = async (formData = {}) => {
    const params = { ...pagination, ...formData }
    const { records, total } = await adminUserPage(params)
    tableData.value = records
    pagination.total = total
}

// ============ 新建用户 ============
const createDialogVisible = ref(false)
const creating = ref(false)
const createFormRef = ref()
const createForm = reactive({
    username: '',
    email: '',
    password: '',
    nickname: '',
    phone: '',
    userType: 1
})

const createRules = {
    username: [
        { required: true, message: '请输入用户名', trigger: 'blur' },
        { min: 3, max: 50, message: '长度 3-50 个字符', trigger: 'blur' }
    ],
    email: [
        { required: true, message: '请输入邮箱', trigger: 'blur' },
        { type: 'email', message: '邮箱格式不正确', trigger: 'blur' }
    ],
    password: [
        { required: true, message: '请输入密码', trigger: 'blur' },
        { min: 6, message: '密码至少 6 位', trigger: 'blur' }
    ]
}

const openCreateDialog = () => {
    createForm.username = ''
    createForm.email = ''
    createForm.password = ''
    createForm.nickname = ''
    createForm.phone = ''
    createForm.userType = 1
    createDialogVisible.value = true
}

const handleCreate = async () => {
    await createFormRef.value.validate()
    creating.value = true
    try {
        await adminUserCreate({ ...createForm })
        ElMessage.success('创建成功')
        createDialogVisible.value = false
        handleSearch()
    } finally {
        creating.value = false
    }
}

// ============ 封禁 / 解封 ============
const handleToggleStatus = (row) => {
    const targetStatus = row.status === 1 ? 0 : 1
    const actionText = targetStatus === 0 ? '封禁' : '解封'
    ElMessageBox.confirm(
        `确定${actionText}用户 "${row.displayName}" 吗？`,
        `${actionText}确认`,
        { confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning' }
    ).then(async () => {
        await adminUserUpdateStatus(row.id, targetStatus)
        ElMessage.success(`${actionText}成功`)
        handleSearch()
    })
}

// ============ 删除 ============
const handleDelete = (row) => {
    ElMessageBox.confirm(
        `确定删除用户 "${row.displayName}" 吗？\n删除后该用户的会话、日记、测评记录、收藏都会一并清除，此操作不可恢复。`,
        '删除确认',
        { confirmButtonText: '确定删除', cancelButtonText: '取消', type: 'danger' }
    ).then(async () => {
        await adminUserDelete(row.id)
        ElMessage.success('删除成功')
        handleSearch()
    })
}

onMounted(() => {
    handleSearch()
})
</script>

<style lang="scss" scoped>
.toolbar {
    margin: 16px 0;
}
.user-cell {
    display: flex;
    align-items: center;
    gap: 10px;
    .user-meta {
        .user-name {
            font-weight: 500;
            color: #333;
        }
        .user-sub {
            font-size: 12px;
            color: #999;
        }
    }
}
</style>
