<template>

    <el-form ref="ruleFormRef" :model="formData">
        <el-row :gutter="24">
            <template v-for="item in formItemAttrs" :key="item.prop">
                <el-col v-bind="item.col">
                    
                    <el-form-item :label="item.label" :prop="item.prop">
                        <!-- 动态渲染类型选择框，输入框，或者多选框，根据 父组件中formitem[1].comp的值映射出相应的类型。也就是类型值 -->
                        <component v-model="formData[item.prop]" :is="isComp(item.comp)" :placeholder="item.placeholder">
                            <!-- 针对下拉框单独处理 -->
                            <template v-if="item.comp === 'select'">
                                <el-option label="全部" value="" />
                                <!-- 其他数据 -->
                                <el-option
                                    v-for="opt in item.options"
                                  
                                    :key="opt.value"
                                    :label="opt.label"
                                    :value="opt.value"/>
                            </template>
                        </component>
                    </el-form-item>
                </el-col>
            </template>
        </el-row>
        <el-row>
            <el-button type="primary" @click="handleSearch">查询</el-button>
            <el-button @click="handleReset(ruleFormRef)">重置</el-button>
        </el-row>
    </el-form>
</template>
<script setup>
import { ref, reactive, computed } from 'vue'

const props = defineProps({
    formItem: {
        type: Array,
        default: () => []
    }
})
const emit = defineEmits(['search'])

const formItemAttrs = computed(() => {
    // 等价于 const formItem = props.formItem，就是把父组件传下来的那个配置数组取出来。
    const { formItem } = props
    //添加属性col
    formItem.forEach(item => {
        item.col = { xs: 24, sm: 12, md: 8, lg: 6, xl: 6 }
    })
    return formItem
})

// 表单实例DOm元素
const ruleFormRef = ref()
//存表单数据
const formData = reactive({})

//把类型传进去，做一个映射返回。
const isComp = (comp) => {
    return {
        input: 'elInput',
        select: 'elSelect'
    }[comp]
}

const handleSearch = () => {
    emit('search', formData)
}
const handleReset = (formEl) => {
    // 先重置表单，然后在触发查询
    if (!formEl)  return
    formEl.resetFields()
    emit('search', formData)
}
</script>