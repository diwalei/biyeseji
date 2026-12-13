/**
 * 各量表共用的选项（分值与文案）
 * 多个量表用同一套选项时，只需要在这里改一次。
 */

/** 频率四档（PHQ-9 / GAD-7 用） */
export const FREQ4 = [
    { value: 0, label: "完全不会" },
    { value: 1, label: "好几天" },
    { value: 2, label: "一半以上的天数" },
    { value: 3, label: "几乎每天" }
]

/** 严重程度五档（SCL-90 用） */
export const SEVERITY5 = [
    { value: 1, label: "没有" },
    { value: 2, label: "很轻" },
    { value: 3, label: "中等" },
    { value: 4, label: "偏重" },
    { value: 5, label: "严重" }
]

/** 时间占比四档（SDS 用） */
export const TIME4 = [
    { value: 1, label: "没有或很少时间" },
    { value: 2, label: "小部分时间" },
    { value: 3, label: "相当多时间" },
    { value: 4, label: "绝大部分或全部时间" }
]

/** 频率五档（PSS-10 用） */
export const PSS5 = [
    { value: 0, label: "从不" },
    { value: 1, label: "偶尔" },
    { value: 2, label: "有时" },
    { value: 3, label: "经常" },
    { value: 4, label: "总是" }
]

/** 恐惧 / 回避四档（LSAS 用） */
export const LSAS4 = [
    { value: 0, label: "无" },
    { value: 1, label: "轻度" },
    { value: 2, label: "中度" },
    { value: 3, label: "严重" }
]
