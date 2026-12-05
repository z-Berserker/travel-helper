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
</script>
<script setup lang="ts">
import { ref, onMounted, watch } from 'vue'

const props = withDefaults(defineProps<{
  markers?: MapMarker[]
  showPolyline?: boolean
  center?: { lng: number; lat: number }
  zoom?: number
}>(), {
  markers: () => [],
  showPolyline: false,
  zoom: 5
})

const mapEl = ref<HTMLElement>()
let map: BMapGL.Map | null = null
let polyline: BMapGL.Polyline | null = null
const resolvedPoints: BMapGL.Point[] = []

// 常用城市坐标缓存（避免地理编码延迟与失败）
const cityCoords: Record<string, [number, number]> = {
  '广州': [113.264, 23.129], '北京': [116.404, 39.915], '上海': [121.473, 31.230],
  '深圳': [114.057, 22.543], '杭州': [120.155, 30.274], '南京': [118.778, 32.058],
  '苏州': [120.585, 31.299], '成都': [104.066, 30.572], '重庆': [106.551, 29.563],
  '西安': [108.940, 34.341], '昆明': [102.832, 24.880], '厦门': [118.089, 24.479],
  '青岛': [120.382, 36.067], '三亚': [109.508, 18.247], '丽江': [100.233, 26.872],
  '大理': [100.226, 25.605], '桂林': [110.290, 25.274],
  '吉隆坡': [101.687, 3.139], '柬埔寨': [104.920, 11.550], '金边': [104.920, 11.550],
  '曼谷': [100.502, 13.756], '新加坡': [103.820, 1.352], '东京': [139.692, 35.690],
  '首尔': [126.978, 37.566], '巴黎': [2.352, 48.856], '伦敦': [-0.128, 51.507],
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

function renderMarkers() {
  if (!map) return
  map.clearOverlays()
  polyline = null
  resolvedPoints.length = 0
  props.markers.forEach((m, i) => {
    const pt = getPoint(m)
    if (pt) {
      addMarkerAt(pt, m, i)
    } else if (m.city || m.name) {
      // 地理编码兜底
      const geo = new BMapGL.Geocoder()
      geo.getPoint(m.city || m.name, (p) => { if (p) addMarkerAt(p, m, i) }, m.city)
    }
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

watch(() => props.markers, () => renderMarkers(), { deep: true })
</script>

<style scoped>
.baidu-map { width: 100%; height: 100%; min-height: 400px; }
</style>
