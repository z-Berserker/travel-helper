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
</script>
<script setup lang="ts">
import { ref, onMounted, watch } from 'vue'

const props = withDefaults(defineProps<{
  markers?: MapMarker[]
  photoMarkers?: PhotoMarker[]
  showPolyline?: boolean
  center?: { lng: number; lat: number }
  zoom?: number
}>(), {
  markers: () => [],
  photoMarkers: () => [],
  showPolyline: false,
  zoom: 5
})

const emit = defineEmits<{ (e: 'photoClick', p: PhotoMarker): void }>()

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
}

function initMap() {
  if (!mapEl.value || typeof BMapGL === 'undefined') return
  map = new BMapGL.Map(mapEl.value)
  const c = props.center || { lng: 113.264, lat: 23.129 }
  map.centerAndZoom(new BMapGL.Point(c.lng, c.lat), props.zoom)
  map.enableScrollWheelZoom()
  renderMarkers()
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
</script>

<style scoped>
.baidu-map { width: 100%; height: 100%; min-height: 400px; }
</style>
