/**
 * 心理测评题库入口
 * ------------------------------------------------------------------
 * 每个量表一个文件（同目录下 phq9.js / gad7.js ...），这里只负责汇总。
 * 加一个量表：新建 xxx.js，再在下面的数组里加一行即可。
 */
import phq9 from './phq9.js'
import gad7 from './gad7.js'
import scl90 from './scl90.js'
import sds from './sds.js'
import pss10 from './pss10.js'
import lsas from './lsas.js'
import { scoreTest } from './score.js'
import { LEVEL_SUGGESTIONS } from './score.js'

export const PSYCH_TESTS = [phq9, gad7, scl90, sds, pss10, lsas]

/** 按 code 找量表 */
export const findTest = (code) => PSYCH_TESTS.find((item) => item.code === code) || null

export { scoreTest, LEVEL_SUGGESTIONS }
