/**
 * echarts 按需引入（替代全量 `import * as echarts from 'echarts'`）：
 * 全量包约 1MB（gzip 343KB），按需只打包实际用到的图表与组件，显著减小 bundle。
 *
 * 项目内用到的图表：柱状图（各人付款/人流时段）、饼图（分类占比）、折线图（趋势/预测）、
 * 热力图（工作台今日人流热力图，配套 VisualMapComponent 色阶）。
 * 新页面需要其他图表类型（如地图、散点）时，在此处补充注册后 import 本文件即可。
 */
import * as echarts from 'echarts/core'
import { BarChart, HeatmapChart, LineChart, PieChart } from 'echarts/charts'
import {
  GridComponent,
  LegendComponent,
  TitleComponent,
  TooltipComponent,
  VisualMapComponent,
} from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'

echarts.use([
  BarChart,
  HeatmapChart,
  LineChart,
  PieChart,
  GridComponent,
  LegendComponent,
  TitleComponent,
  TooltipComponent,
  VisualMapComponent,
  CanvasRenderer,
])

// 类型断言：echarts/core 的运行时已满足主包用法（init/use/类型 ECharts 仅类型空间引用），
// 使各业务文件无需改动 `echarts.ECharts` 类型标注即可切换到按需包。
export default echarts as unknown as typeof import('echarts')
