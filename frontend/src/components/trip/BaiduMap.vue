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
    if (pt) {
      addMarkerAt(pt, m, i)
    } else if (m.city || m.name) {
      const geo = new BMapGL.Geocoder()
      geo.getPoint(m.city || m.name, (p) => { if (p) addMarkerAt(p, m, i) }, m.city)
    }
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
