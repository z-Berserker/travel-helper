<template>
  <div ref="mapEl" class="baidu-map"></div>
</template>

<script lang="ts">
/** 地图标记点数据 */
export interface MapMarker {
  name: string
  lng?: number
  lat?: number
  city?: string
  color?: string
}

/** 景点图片标记（圆角照片+名称，点击添加到目的地） */
export interface PhotoMarker {
  name: string
  img: string
  lng: number
  lat: number
  city?: string
}

/** 按天路线地点（可带坐标；缺省则用地理编码解析） */
export interface RoutePlace {
  name: string
  lng?: number
  lat?: number
  city?: string
}
</script>
<script setup lang="ts">
import { ref, onMounted, watch } from 'vue'

const props = withDefaults(defineProps<{
  markers?: MapMarker[]
  photoMarkers?: PhotoMarker[]
  showPolyline?: boolean
  center?: { lng: number; lat: number }
  zoom?: number
  /** 按天路线：选中某天时聚焦这些地点并连线 */
  routePlaces?: RoutePlace[]
  routeCity?: string
  /** 是否按路线顺序连线（仅第一天需要；其余天只显示点位不连线） */
  connect?: boolean
  /** 可点击选城的城市名单（配置态：点地图上的城市名直接加入目的地） */
  pickCities?: string[]
}>(), {
  markers: () => [],
  photoMarkers: () => [],
  showPolyline: false,
  zoom: 5,
  routePlaces: () => [],
  routeCity: '',
  connect: true,
  pickCities: () => []
})

const emit = defineEmits<{
  (e: 'photoClick', p: PhotoMarker): void
  (e: 'cityPick', name: string): void
}>()

const mapEl = ref<HTMLElement>()
let map: BMapGL.Map | null = null
let polyline: BMapGL.Polyline | null = null
const resolvedPoints: BMapGL.Point[] = []

const cityCoords: Record<string, [number, number]> = {
  // 国内
  '广州': [113.264, 23.129], '北京': [116.404, 39.915], '上海': [121.473, 31.230],
  '深圳': [114.057, 22.543], '杭州': [120.155, 30.274], '南京': [118.778, 32.058],
  '苏州': [120.585, 31.299], '成都': [104.066, 30.572], '重庆': [106.551, 29.563],
  '西安': [108.940, 34.341], '昆明': [102.832, 24.880], '厦门': [118.089, 24.479],
  '青岛': [120.382, 36.067], '三亚': [109.508, 18.247], '丽江': [100.233, 26.872],
  '大理': [100.226, 25.605], '桂林': [110.290, 25.274], '温州': [120.672, 28.001],
  '丽水': [119.922, 28.451], '武汉': [114.305, 30.593], '长沙': [112.939, 28.228],
  '郑州': [113.625, 34.747], '贵阳': [106.630, 26.647], '南宁': [108.366, 22.817],
  '海口': [110.330, 20.022], '拉萨': [91.140, 29.645], '兰州': [103.834, 36.061],
  '哈尔滨': [126.534, 45.803], '长春': [125.323, 43.886], '沈阳': [123.429, 41.796],
  '济南': [117.120, 36.651], '合肥': [117.227, 31.821], '南昌': [115.892, 28.682],
  '福州': [119.296, 26.075], '太原': [112.549, 37.857], '呼和浩特': [111.751, 40.842],
  '香港': [114.170, 22.320], '澳门': [113.543, 22.199], '台北': [121.565, 25.033],
  '西宁': [101.778, 36.623], '银川': [106.231, 38.487], '乌鲁木齐': [87.617, 43.793],
  // 省级行政区 → 省会坐标（目的地可直接填省份，如 广东/广西/甘肃，落点到省会）
  '广东': [113.264, 23.129], '广西': [108.366, 22.817], '甘肃': [103.834, 36.061], '河北': [114.515, 38.043],
  // 全国地级行政区坐标（供地图“点击城市名选城”使用；覆盖景区库 regions 里的城市）
  '天津': [117.200, 39.084], '唐山': [118.175, 39.635], '秦皇岛': [119.600, 39.935],
  '邯郸': [114.539, 36.626], '邢台': [114.505, 37.070], '保定': [115.464, 38.874],
  '张家口': [114.884, 40.811], '承德': [117.937, 40.976], '沧州': [116.838, 38.304],
  '廊坊': [116.703, 39.538], '衡水': [115.665, 37.735],
  '大同': [113.300, 40.077], '阳泉': [113.583, 37.861], '长治': [113.116, 36.195],
  '晋城': [112.851, 35.491], '朔州': [112.433, 39.331], '晋中': [112.752, 37.687],
  '运城': [111.004, 35.028], '忻州': [112.734, 38.416], '临汾': [111.519, 36.088], '吕梁': [111.141, 37.524],
  '包头': [110.256, 40.657], '乌海': [106.825, 39.673], '赤峰': [118.920, 42.258],
  '通辽': [122.244, 43.652], '鄂尔多斯': [109.781, 39.609], '呼伦贝尔': [119.760, 49.212],
  '巴彦淖尔': [107.417, 40.757], '乌兰察布': [113.114, 41.022], '兴安': [122.038, 46.076],
  '锡林郭勒': [116.091, 43.944], '阿拉善': [105.734, 38.852],
  '大连': [121.615, 38.914], '鞍山': [122.995, 41.108], '抚顺': [123.957, 41.880],
  '本溪': [123.785, 41.316], '丹东': [124.354, 40.001], '锦州': [121.135, 41.119],
  '营口': [122.235, 40.667], '阜新': [121.670, 42.022], '辽阳': [123.172, 41.268],
  '盘锦': [122.070, 41.120], '铁岭': [123.844, 42.286], '朝阳': [120.451, 41.571], '葫芦岛': [120.837, 40.711],
  '吉林': [126.553, 43.843], '四平': [124.350, 43.167], '辽源': [125.145, 42.903],
  '通化': [125.942, 41.728], '白山': [126.423, 41.940], '松原': [124.825, 45.136],
  '白城': [122.841, 45.620], '延边': [129.474, 42.904],
  '齐齐哈尔': [123.955, 47.348], '鸡西': [130.942, 45.295], '鹤岗': [130.277, 47.350],
  '双鸭山': [131.159, 46.647], '大庆': [125.103, 46.588], '伊春': [128.842, 47.727],
  '佳木斯': [130.318, 46.800], '七台河': [131.003, 45.771], '牡丹江': [129.642, 44.554],
  '黑河': [127.564, 50.246], '绥化': [126.992, 46.653], '大兴安岭': [124.711, 52.335],
  '无锡': [120.312, 31.491], '徐州': [117.284, 34.262], '常州': [119.946, 31.772],
  '南通': [120.864, 31.980], '连云港': [119.221, 34.596], '淮安': [119.015, 33.610],
  '盐城': [120.139, 33.378], '扬州': [119.421, 32.393], '镇江': [119.455, 32.204],
  '泰州': [119.923, 32.456], '宿迁': [118.275, 33.963],
  '宁波': [121.550, 29.874], '嘉兴': [120.755, 30.746], '湖州': [120.087, 30.894],
  '绍兴': [120.582, 29.997], '金华': [119.649, 29.089], '衢州': [118.859, 28.970],
  '舟山': [122.207, 29.985], '台州': [121.421, 28.656],
  '芜湖': [118.433, 31.353], '蚌埠': [117.364, 32.934], '淮南': [116.999, 32.606],
  '马鞍山': [118.506, 31.670], '淮北': [116.799, 33.955], '铜陵': [117.812, 30.945],
  '安庆': [117.044, 30.509], '黄山': [118.296, 29.726], '滁州': [118.317, 32.302],
  '阜阳': [115.820, 32.901], '宿州': [116.965, 33.635], '六安': [116.520, 31.735],
  '亳州': [115.778, 33.844], '池州': [117.489, 30.657], '宣城': [118.759, 30.946],
  '莆田': [119.008, 25.455], '三明': [117.638, 26.263], '泉州': [118.675, 24.874],
  '漳州': [117.647, 24.513], '南平': [118.178, 26.642], '龙岩': [117.019, 25.075], '宁德': [119.548, 26.657],
  '景德镇': [117.186, 29.295], '萍乡': [113.856, 27.623], '九江': [115.993, 29.713],
  '新余': [114.930, 27.811], '鹰潭': [117.070, 28.260], '赣州': [114.935, 25.831],
  '吉安': [114.979, 27.111], '宜春': [114.416, 27.804], '抚州': [116.360, 27.981], '上饶': [117.943, 28.455],
  '淄博': [118.055, 36.814], '枣庄': [117.324, 34.811], '东营': [118.675, 37.435],
  '烟台': [121.448, 37.464], '潍坊': [119.162, 36.707], '济宁': [116.590, 35.416],
  '泰安': [117.130, 36.200], '威海': [122.120, 37.512], '日照': [119.527, 35.417],
  '临沂': [118.356, 35.104], '德州': [116.359, 37.434], '聊城': [115.985, 36.456],
  '滨州': [117.971, 37.382], '菏泽': [115.489, 35.234],
  '开封': [114.307, 34.797], '洛阳': [112.454, 34.620], '平顶山': [113.308, 33.766],
  '安阳': [114.392, 36.098], '鹤壁': [114.297, 35.748], '新乡': [113.927, 35.303],
  '焦作': [113.242, 35.216], '濮阳': [115.029, 35.762], '许昌': [113.852, 34.022],
  '漯河': [114.027, 33.575], '三门峡': [111.200, 34.772], '南阳': [112.540, 32.999],
  '商丘': [115.656, 34.415], '信阳': [114.091, 32.147], '周口': [114.652, 33.627],
  '驻马店': [114.022, 32.983], '济源': [112.602, 35.067],
  '黄石': [115.050, 30.199], '十堰': [110.798, 32.629], '宜昌': [111.286, 30.692],
  '襄阳': [112.250, 32.042], '鄂州': [114.730, 30.391], '荆门': [112.204, 31.035],
  '孝感': [113.927, 30.926], '荆州': [112.241, 30.335], '黄冈': [114.879, 30.460],
  '咸宁': [114.322, 29.841], '随州': [113.382, 31.690], '恩施': [109.486, 30.271],
  '仙桃': [113.454, 30.365], '潜江': [112.896, 30.402], '天门': [113.166, 30.654], '神农架': [110.675, 31.744],
  '株洲': [113.134, 27.827], '湘潭': [112.944, 27.830], '衡阳': [112.607, 26.900],
  '邵阳': [111.468, 27.239], '岳阳': [113.129, 29.357], '常德': [111.699, 29.040],
  '张家界': [110.479, 29.127], '益阳': [112.366, 28.578], '郴州': [113.032, 25.794],
  '永州': [111.608, 26.434], '怀化': [110.001, 27.569], '娄底': [112.005, 27.700], '湘西': [109.739, 28.311],
  '韶关': [113.594, 24.810], '珠海': [113.576, 22.270], '汕头': [116.708, 23.354],
  '佛山': [113.121, 23.021], '江门': [113.078, 22.578], '湛江': [110.359, 21.271],
  '茂名': [110.919, 21.659], '肇庆': [112.465, 23.085], '惠州': [114.416, 23.111],
  '梅州': [116.118, 24.289], '汕尾': [115.368, 22.780], '河源': [114.697, 23.743],
  '阳江': [111.982, 21.858], '清远': [113.051, 23.685], '东莞': [113.751, 23.021],
  '中山': [113.392, 22.517], '潮州': [116.630, 23.662], '揭阳': [116.373, 22.533], '云浮': [112.044, 22.915],
  '柳州': [109.428, 24.326], '梧州': [111.280, 23.477], '北海': [109.120, 21.481],
  '防城港': [108.348, 21.687], '钦州': [108.624, 21.967], '贵港': [109.595, 23.103],
  '玉林': [110.184, 22.655], '百色': [106.618, 23.898], '贺州': [111.567, 24.403],
  '河池': [108.062, 24.695], '来宾': [109.229, 23.734], '崇左': [107.363, 22.404],
  '三沙': [112.348, 16.831], '儋州': [109.580, 19.521],
  '自贡': [104.778, 29.339], '攀枝花': [101.716, 26.582], '泸州': [105.443, 28.870],
  '德阳': [104.398, 31.128], '绵阳': [104.679, 31.464], '广元': [105.844, 32.435],
  '遂宁': [105.571, 30.513], '内江': [105.058, 29.580], '乐山': [103.766, 29.552],
  '南充': [106.111, 30.837], '眉山': [103.848, 30.048], '宜宾': [104.642, 28.751],
  '广安': [106.633, 30.456], '达州': [107.494, 31.209], '雅安': [103.009, 29.986],
  '巴中': [106.747, 31.867], '资阳': [104.642, 30.122], '阿坝': [102.221, 31.899],
  '甘孜': [101.964, 30.050], '凉山': [102.267, 27.881],
  '六盘水': [104.854, 26.585], '遵义': [106.927, 27.726], '安顺': [105.928, 26.245],
  '毕节': [105.282, 27.302], '铜仁': [109.189, 27.718], '黔西南': [104.898, 25.088],
  '黔东南': [107.985, 26.583], '黔南': [107.517, 26.258],
  '曲靖': [103.796, 25.502], '玉溪': [102.543, 24.352], '保山': [99.161, 25.112],
  '昭通': [103.717, 27.337], '普洱': [100.980, 22.789], '临沧': [100.089, 23.886],
  '楚雄': [101.529, 25.040], '红河': [103.384, 23.366], '文山': [104.244, 23.369],
  '西双版纳': [100.798, 22.001], '德宏': [98.585, 24.033], '怒江': [98.855, 25.852], '迪庆': [99.702, 27.820],
  '日喀则': [88.885, 29.269], '昌都': [97.178, 31.136], '林芝': [94.362, 29.649],
  '山南': [91.766, 29.237], '那曲': [92.052, 31.476], '阿里': [80.105, 32.501],
  '铜川': [108.945, 34.897], '宝鸡': [107.144, 34.362], '咸阳': [108.709, 34.330],
  '渭南': [109.510, 34.499], '延安': [109.489, 36.596], '汉中': [107.029, 33.068],
  '榆林': [109.741, 38.290], '安康': [109.026, 32.690], '商洛': [109.940, 33.868],
  '嘉峪关': [98.277, 39.786], '金昌': [102.188, 38.514], '白银': [104.138, 36.545],
  '天水': [105.725, 34.580], '武威': [102.638, 37.928], '张掖': [100.449, 38.926],
  '平凉': [106.665, 35.543], '酒泉': [98.510, 39.744], '庆阳': [107.643, 35.709],
  '定西': [104.626, 35.580], '陇南': [104.922, 33.401], '临夏': [103.211, 35.601], '甘南': [102.911, 34.986],
  '海东': [102.103, 36.502], '海北': [100.901, 36.954], '黄南': [102.015, 35.518],
  '果洛': [100.246, 34.477], '玉树': [97.009, 33.004], '海西': [97.370, 37.373],
  '石嘴山': [106.379, 38.984], '吴忠': [106.199, 37.999], '固原': [106.285, 35.997], '中卫': [105.196, 37.499],
  '克拉玛依': [84.889, 45.580], '吐鲁番': [89.184, 42.947], '哈密': [93.515, 42.819],
  '昌吉': [87.308, 44.013], '博尔塔拉': [82.075, 44.905], '巴音郭楞': [86.145, 41.764],
  '阿克苏': [80.265, 41.168], '克孜勒苏': [76.167, 39.718], '喀什': [75.989, 39.468],
  '和田': [79.925, 37.110], '伊犁': [81.317, 43.922], '塔城': [82.978, 46.748],
  '阿勒泰': [88.139, 47.848], '石河子': [86.023, 44.305],
  // 东南亚
  '吉隆坡': [101.687, 3.139], '槟城': [100.332, 5.414], '兰卡威': [99.851, 6.350],
  '曼谷': [100.502, 13.756], '清迈': [98.985, 18.790], '普吉': [98.398, 7.880],
  '巴厘岛': [115.188, -8.409], '雅加达': [106.845, -6.209], '仰光': [96.195, 16.866],
  '河内': [105.834, 21.028], '胡志明': [106.630, 10.823], '岘港': [108.220, 16.068],
  '金边': [104.920, 11.550], '柬埔寨': [104.920, 11.550], '暹粒': [103.847, 13.363],
  '万象': [102.638, 17.967], '马尼拉': [120.984, 14.599], '宿务': [123.885, 10.317],
  '新加坡': [103.820, 1.352], '斯里巴加湾': [114.940, 4.943], '文莱': [114.940, 4.943],
  // 南亚
  '新德里': [77.209, 28.613], '孟买': [72.877, 19.076], '加德满都': [85.324, 27.717],
  '科伦坡': [79.861, 6.927], '马累': [73.509, 4.175], '达卡': [90.412, 23.810],
  '伊斯兰堡': [73.047, 33.684], '拉合尔': [74.358, 31.520], '尼泊尔': [85.324, 27.717],
  '印度': [77.209, 28.613], '斯里兰卡': [79.861, 6.927], '马尔代夫': [73.509, 4.175],
  '巴基斯坦': [73.047, 33.684], '不丹': [89.453, 27.514],
  // 大洋洲
  '悉尼': [151.209, -33.868], '墨尔本': [144.963, -37.813], '布里斯班': [153.025, -27.471],
  '珀斯': [115.858, -31.950], '奥克兰': [174.763, -36.848], '惠灵顿': [174.776, -41.286],
  '澳大利亚': [151.209, -33.868], '新西兰': [174.763, -36.848], '斐济': [178.424, -18.141],
  // 东亚
  '东京': [139.692, 35.690], '大阪': [135.502, 34.693], '京都': [135.768, 35.011],
  '首尔': [126.978, 37.566], '釜山': [129.075, 35.179], '日本': [139.692, 35.690],
  '韩国': [126.978, 37.566],
  // 欧美
  '巴黎': [2.352, 48.856], '伦敦': [-0.128, 51.507], '罗马': [12.496, 41.902],
  '柏林': [13.405, 52.520], '莫斯科': [37.617, 55.755], '纽约': [-74.006, 40.713],
  '洛杉矶': [-118.243, 34.052], '法国': [2.352, 48.856], '英国': [-0.128, 51.507],
}

function getPoint(m: MapMarker): BMapGL.Point | null {
  if (m.lng != null && m.lat != null) return new BMapGL.Point(m.lng, m.lat)
  const key = (m.city || m.name).replace(/市$/, '')
  const c = cityCoords[key]
  if (c) return new BMapGL.Point(c[0], c[1])
  return null
}

function addMarkerAt(pt: BMapGL.Point, m: MapMarker, i: number) {
  if (!map) return
  resolvedPoints.push(pt)
  const marker = new BMapGL.Marker(pt)
  marker.setLabel(new BMapGL.Label(m.name, { offset: new BMapGL.Size(-20, -30) }))
  map.addOverlay(marker)
  drawPolylineIfReady()
}

function drawPolylineIfReady() {
  if (!map || !props.showPolyline) return
  if (resolvedPoints.length < 2) return
  if (polyline) map.removeOverlay(polyline)
  polyline = new BMapGL.Polyline(resolvedPoints, { strokeColor: '#287DFA', strokeWeight: 3, strokeOpacity: 0.8 })
  map.addOverlay(polyline)
}

// ---- 按天路线（聚焦当天地点 + 连线 + 路程公里数） ----
let routeOverlays: any[] = []
let routeRunId = 0

function clearRoute() {
  if (!map) return
  routeOverlays.forEach((o) => { try { map!.removeOverlay(o) } catch { /* ignore */ } })
  routeOverlays = []
}

// ---- 地理编码：并发限流 + 本地缓存 + 城市兜底 ----
// 百度 JS 地理编码是「账号级同时在途请求数」限额（常见 3/3），与总量无关。
// 前端队列约束本页面在途数、缓存避免重复调用，显著降低触顶概率。
const GEO_CONCURRENCY = 2
let geoActive = 0
const geoWaiters: Array<() => void> = []
function acquireGeo(): Promise<void> {
  if (geoActive < GEO_CONCURRENCY) { geoActive++; return Promise.resolve() }
  return new Promise<void>((resolve) => geoWaiters.push(() => { geoActive++; resolve() }))
}
function releaseGeo() {
  geoActive = Math.max(0, geoActive - 1)
  const next = geoWaiters.shift()
  if (next) next()
}

const GEO_CACHE_PREFIX = 'wenlv_geo_v1:'
function readGeoCache(name: string, city: string): [number, number] | null {
  try {
    const raw = localStorage.getItem(GEO_CACHE_PREFIX + city + ':' + name)
    if (!raw) return null
    const obj = JSON.parse(raw)
    if (obj && typeof obj.lng === 'number' && typeof obj.lat === 'number') return [obj.lng, obj.lat]
  } catch { /* ignore */ }
  return null
}
function writeGeoCache(name: string, city: string, lng: number, lat: number) {
  try { localStorage.setItem(GEO_CACHE_PREFIX + city + ':' + name, JSON.stringify({ lng, lat })) } catch { /* ignore */ }
}

/** 地理编码失败时用城市中心点兜底（带极小偏移，避免多个失败点完全重叠） */
function cityFallbackPoint(city: string, idx: number): BMapGL.Point | null {
  const key = (city || '').replace(/市$/, '')
  const c = cityCoords[key]
  if (!c) return null
  const off = 0.006 * (idx + 1)
  return new BMapGL.Point(c[0] + off, c[1] + off)
}

function geocodePlace(geocoder: any, name: string, city?: string): Promise<BMapGL.Point | null> {
  const c = city || ''
  // 1) 命中本地缓存 → 直接返回，不消耗额度
  const cached = readGeoCache(name, c)
  if (cached) return Promise.resolve(new BMapGL.Point(cached[0], cached[1]))
  // 2) 未命中 → 进入并发队列（本页面同时在途 ≤ GEO_CONCURRENCY）
  return acquireGeo().then(
    () => new Promise<BMapGL.Point | null>((resolve) => {
      let done = false
      const finish = (pt: BMapGL.Point | null) => { if (!done) { done = true; releaseGeo(); resolve(pt) } }
      const timer = setTimeout(() => finish(null), 4500)
      try {
        geocoder.getPoint(name, (pt: any) => {
          clearTimeout(timer)
          if (pt && typeof pt.lng === 'number' && typeof pt.lat === 'number') writeGeoCache(name, c, pt.lng, pt.lat)
          finish(pt || null)
        }, c || undefined)
      } catch {
        clearTimeout(timer)
        finish(null)
      }
    })
  )
}

async function drawRoute() {
  if (!map) return
  const runId = ++routeRunId
  clearRoute()
  const places = props.routePlaces || []
  if (!places.length) return

  const geocoder = (BMapGL as any).Geocoder ? new (BMapGL as any).Geocoder() : null
  const pts: { name: string; point: BMapGL.Point }[] = []
  for (const p of places) {
    if (runId !== routeRunId || !map) return
    if (p.lng != null && p.lat != null) {
      pts.push({ name: p.name, point: new BMapGL.Point(p.lng, p.lat) })
    } else if (geocoder) {
      let pt = await geocodePlace(geocoder, p.name, p.city || props.routeCity)
      // 失败兜底：退到城市中心点，保证不断线、不掉点
      if (!pt) pt = cityFallbackPoint(p.city || props.routeCity, pts.length)
      if (pt) pts.push({ name: p.name, point: pt })
    } else {
      const pt = cityFallbackPoint(p.city || props.routeCity, pts.length)
      if (pt) pts.push({ name: p.name, point: pt })
    }
  }
  if (runId !== routeRunId || !map || !pts.length) return

  pts.forEach((it, i) => {
    const mk = new BMapGL.Marker(it.point)
    map!.addOverlay(mk)
    routeOverlays.push(mk)
    const lb = new BMapGL.Label(`${i + 1}. ${it.name}`, { position: it.point, offset: new BMapGL.Size(10, -30) })
    ;(lb as any).setStyle({
      color: '#1f2329', backgroundColor: '#ffffff', border: '1px solid #287dfa',
      borderRadius: '4px', padding: '2px 6px', fontSize: '11px'
    })
    map!.addOverlay(lb)
    routeOverlays.push(lb)
  })

  if (props.connect && pts.length >= 2) {
    const line = new BMapGL.Polyline(pts.map((p) => p.point), { strokeColor: '#287DFA', strokeWeight: 5, strokeOpacity: 0.85 })
    map.addOverlay(line)
    routeOverlays.push(line)
    for (let i = 1; i < pts.length; i++) {
      const a = pts[i - 1].point
      const b = pts[i].point
      const d = (map as any).getDistance(a, b) || 0
      const mid = new BMapGL.Point((a.lng + b.lng) / 2, (a.lat + b.lat) / 2)
      const dl = new BMapGL.Label(`${(d / 1000).toFixed(1)}km`, { position: mid, offset: new BMapGL.Size(0, 0) })
      ;(dl as any).setStyle({
        color: '#ffffff', backgroundColor: '#287dfa', border: 'none',
        borderRadius: '4px', padding: '2px 6px', fontSize: '11px'
      })
      map.addOverlay(dl)
      routeOverlays.push(dl)
    }
  }

  ;(map as any).setViewport(pts.map((p) => p.point), { margins: [60, 60, 60, 60] })
}

// ---- 城市点击选城（配置态：任意缩放级别都可连续点选） ----
// 小比例尺下用弱化小字样式（不遮挡照片/景区），放大后恢复完整标签
let cityPickOverlays: any[] = []
const PICK_SUBTLE_ZOOM = 7

function clearCityPicks() {
  if (!map) return
  cityPickOverlays.forEach((o) => { try { map!.removeOverlay(o) } catch { /* ignore */ } })
  cityPickOverlays = []
}

function currentMapZoom(): number {
  try { return (map as any)?.getZoom?.() ?? 5 } catch { return 5 }
}

/** 自定义 DOM 覆盖物：放 markerPane 且 z-index 低于照片(10)，永不遮挡照片/景区标签 */
function addCityChipOverlay(name: string, pt: BMapGL.Point, subtle: boolean) {
  if (!map) return
  const Overlay = (BMapGL as any).Overlay
  if (!Overlay) return
  const ov: any = new Overlay()
  ov.point = pt
  ov.map = map
  ov.initialize = function (m: any) {
    const div = document.createElement('div')
    div.textContent = name
    div.style.cssText = subtle
      ? 'position:absolute;z-index:1;transform:translate(-50%,-50%);cursor:pointer;user-select:none;color:#9aa7b6;font-size:10px;text-shadow:0 0 3px #fff,0 0 3px #fff;white-space:nowrap;padding:0 2px;'
      : 'position:absolute;z-index:1;transform:translate(-50%,-50%);cursor:pointer;user-select:none;color:#4a5b74;background:rgba(255,255,255,0.85);border:1px solid #dfe6ee;border-radius:4px;padding:1px 6px;font-size:11px;white-space:nowrap;'
    div.onclick = (e: Event) => { e.stopPropagation(); emit('cityPick', name) }
    m.getPanes().markerPane.appendChild(div)
    this.div = div
    return div
  }
  ov.draw = function () {
    if (!this.div) return
    const px = this.map.pointToOverlayPixel(this.point)
    this.div.style.left = px.x + 'px'
    this.div.style.top = px.y + 'px'
  }
  map.addOverlay(ov)
  cityPickOverlays.push(ov)
}

function renderCityPicks() {
  if (!map) return
  clearCityPicks()
  // 任何缩放级别都渲染（可连续点选）；小比例尺用弱化样式
  const subtle = currentMapZoom() < PICK_SUBTLE_ZOOM
  for (const raw of props.pickCities || []) {
    const key = raw.replace(/市$/, '')
    const c = cityCoords[key]
    if (!c) continue
    addCityChipOverlay(raw, new BMapGL.Point(c[0], c[1]), subtle)
  }
}

/** 添加景点图片覆盖物（圆角照片+名称，点击触发 photoClick） */
function addPhotoOverlay(m: any, point: BMapGL.Point, photo: PhotoMarker) {
  const Overlay = (BMapGL as any).Overlay
  if (!Overlay) return
  const ov: any = new Overlay()
  ov.point = point
  ov.map = m
  ov.initialize = function (map: any) {
    const div = document.createElement('div')
    div.style.cssText = 'position:absolute;cursor:pointer;z-index:10;'
    const img = document.createElement('img')
    img.src = photo.img
    img.style.cssText = 'width:60px;height:60px;border-radius:10px;border:2px solid #fff;box-shadow:0 2px 10px rgba(0,0,0,0.35);display:block;object-fit:cover;'
    const label = document.createElement('div')
    label.textContent = photo.name
    label.style.cssText = 'position:absolute;bottom:-20px;left:50%;transform:translateX(-50%);font-size:11px;color:#fff;background:rgba(0,0,0,0.65);border-radius:3px;padding:1px 6px;white-space:nowrap;'
    div.appendChild(img)
    div.appendChild(label)
    div.onclick = () => emit('photoClick', photo)
    map.getPanes().markerPane.appendChild(div)
    this.div = div
    return div
  }
  ov.draw = function () {
    if (!this.div) return
    const px = this.map.pointToOverlayPixel(this.point)
    this.div.style.left = (px.x - 30) + 'px'
    this.div.style.top = (px.y - 30) + 'px'
  }
  m.addOverlay(ov)
}

function renderMarkers() {
  if (!map) return
  map.clearOverlays()
  polyline = null
  resolvedPoints.length = 0
  props.markers.forEach((m, i) => {
    const pt = getPoint(m)
    if (pt) addMarkerAt(pt, m, i)
    // 无坐标且静态缓存未命中时不再调用 Geocoder API，避免消耗百度地图并发额度
  })
  // 景点图片标记
  props.photoMarkers.forEach((p) => {
    addPhotoOverlay(map, new BMapGL.Point(p.lng, p.lat), p)
  })
  // 可点击选城的城市名标签
  renderCityPicks()
}

function initMap() {
  if (!mapEl.value || typeof BMapGL === 'undefined') return
  map = new BMapGL.Map(mapEl.value)
  const c = props.center || { lng: 113.264, lat: 23.129 }
  map.centerAndZoom(new BMapGL.Point(c.lng, c.lat), props.zoom)
  map.enableScrollWheelZoom()
  // 缩放结束时按级别切换“点选城市”标签样式（小比例尺弱化 / 放大完整）
  ;(map as any).addEventListener('zoomend', renderCityPicks)
  renderMarkers()
  drawRoute()
}

onMounted(() => {
  if (typeof BMapGL !== 'undefined') {
    initMap()
  } else {
    const timer = setInterval(() => {
      if (typeof BMapGL !== 'undefined') { clearInterval(timer); initMap() }
    }, 100)
    setTimeout(() => clearInterval(timer), 5000)
  }
})

watch(() => [props.markers, props.photoMarkers], () => renderMarkers(), { deep: true })
watch(() => props.routePlaces, () => drawRoute(), { deep: true })
watch(() => props.pickCities, () => renderCityPicks(), { deep: true })
</script>

<style scoped>
.baidu-map { width: 100%; height: 100%; min-height: 400px; }
</style>
