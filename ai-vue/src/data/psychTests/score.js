/**
 * 计分引擎：反向题翻转 → 求和 → 匹配分档 → 风险题判定
 * 所有量表共用这一套逻辑，量表本身只提供数据。
 */
export const LEVEL_SUGGESTIONS = {
    normal: ['保持规律作息与运动，继续现在的节奏就好。', '如果之后状态有变化，可以隔两周再测一次。'],
    mild: [
        '每天安排 20 分钟户外散步或拉伸。',
        '把困扰写进情绪日记，帮自己理清情绪来源。',
        '和信任的人聊聊，别把情绪一个人扛着。'
    ],
    moderate: [
        '尽快和学校心理咨询中心的老师聊聊。',
        '保持三餐与睡眠的基本节律，避免熬夜。',
        '可以和 AI 咨询助手聊聊最近的困扰。'
    ],
    moderately_severe: [
        '建议本周内预约学校心理咨询中心或医院心理科。',
        '把状态告诉一位可信任的家人或朋友，请对方陪着你。',
        '减少独处时间，保持与他人联系。'
    ],
    severe: [
        '请尽快前往医院心理科/精神科就诊，或联系学校心理咨询中心。',
        '不要独自承受，把情况告诉家人或朋友，请他们陪你就医。',
        '如果出现伤害自己的念头，请立刻联系辅导员、家人，或拨打心理援助热线 12356。'
    ]
};

/**
 * 计分：反向题翻转 → 求和 → 匹配分档 → 风险题判定
 * answers 是每题选中的分值数组，长度必须等于题目数
 */
export const scoreTest = (test, answers) => {
    const values = test.options.map((option) => option.value);
    const minOption = Math.min(...values);
    const maxOption = Math.max(...values);

    let totalScore = 0;
    answers.forEach((value, index) => {
        totalScore += test.reverse.includes(index + 1) ? minOption + maxOption - value : value;
    });

    let matched = test.levels[0];
    test.levels.forEach((level) => {
        if (totalScore >= level.minScore) {
            matched = level;
        }
    });

    const riskFlag = test.riskIndex > 0 && answers[test.riskIndex - 1] > 0;

    return {
        totalScore,
        maxScore: test.questions.length * maxOption,
        level: matched.level,
        levelText: matched.levelText,
        summary: matched.summary,
        suggestions: LEVEL_SUGGESTIONS[matched.level] || [],
        riskFlag,
        riskTip: riskFlag
            ? '你在「' +
              test.questions[test.riskIndex - 1] +
              '」这道题上选择了非零选项，这说明你现在可能非常痛苦。请尽快联系辅导员、家人或学校心理咨询中心；如果情况紧急，请拨打心理援助热线 12356。'
            : ''
    };
};
