/**
 * GAD-7 焦虑筛查（gad7）
 * 题目、选项分值、分档、科普文案都定义在这里。
 */
import { FREQ4 } from './options.js'

export default {
    code: "gad7",
    name: "GAD-7 焦虑筛查",
    category: "抑郁与焦虑",
    icon: "💭",
    description: "广泛性焦虑障碍筛查量表，共 7 题，回顾最近两周的感受。",
    riskIndex: 0,
    reverse: [],
    options: FREQ4,
    questions: [
        "感到紧张、焦虑或急切",
        "不能够停止或控制担忧",
        "对各种各样的事情担忧过多",
        "很难放松下来",
        "由于不安而无法静坐",
        "变得容易烦恼或急躁",
        "感到似乎将有可怕的事情发生而害怕"
    ],
    levels: [
        {
            minScore: 0,
            level: "normal",
            levelText: "无明显焦虑",
            summary: "你近两周的焦虑水平在正常范围内。"
        },
        {
            minScore: 5,
            level: "mild",
            levelText: "轻度焦虑",
            summary: "存在轻度焦虑，偶尔会紧张、难以放松，但通常不影响日常功能。"
        },
        {
            minScore: 10,
            level: "moderate",
            levelText: "中度焦虑",
            summary: "焦虑已经比较明显，可能会影响睡眠、注意力或情绪稳定。"
        },
        {
            minScore: 15,
            level: "severe",
            levelText: "重度焦虑",
            summary: "分数较高，焦虑症状已经在明显影响你的生活，建议尽快寻求专业帮助。"
        }
    ],
    about: {
        intro: "GAD-7（Generalized Anxiety Disorder-7）是广泛性焦虑障碍的筛查量表，共 7 个条目，评估最近两周内焦虑相关症状出现的频率，也常用于评估整体的焦虑水平与干预效果。",
        blocks: [
            {
                title: "它评估的七个方面",
                items: [
                    "感到紧张、焦虑或急切",
                    "无法停止或控制担忧",
                    "对各类事情担忧过多",
                    "很难放松下来",
                    "静不下来，坐立不安",
                    "容易烦恼或易怒",
                    "感到害怕，好像会有可怕的事发生"
                ]
            },
            {
                title: "结果怎么看",
                items: [
                    "0-4 分：焦虑水平正常",
                    "5-9 分：轻度焦虑，可以通过呼吸练习、运动、减少咖啡因缓解",
                    "10-14 分：中度焦虑，建议寻求心理咨询",
                    "15 分及以上：重度焦虑，建议尽快寻求专业帮助"
                ]
            }
        ]
    }
}
