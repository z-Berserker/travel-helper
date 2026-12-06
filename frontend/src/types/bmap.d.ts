/** 百度地图 JavaScript API GL 全局类型声明（最小子集，仅覆盖本项目用到的 API） */
declare namespace BMapGL {
  class Map {
    constructor(el: HTMLElement | string, opts?: MapOptions)
    centerAndZoom(center: Point, zoom: number): void
    enableScrollWheelZoom(): void
    addOverlay(overlay: any): void
    removeOverlay(overlay: any): void
    clearOverlays(): void
    setCenter(center: Point): void
    setZoom(zoom: number): void
    getCenter(): Point
  }
  interface MapOptions {
    minZoom?: number
    maxZoom?: number
  }
  class Point {
    constructor(lng: number, lat: number)
    lng: number
    lat: number
  }
  class Marker {
    constructor(point: Point, opts?: MarkerOptions)
    setLabel(label: Label): void
  }
  interface MarkerOptions {
    icon?: Icon
  }
  class Label {
    constructor(content: string, opts?: { offset?: Size; position?: Point })
  }
  class Polyline {
    constructor(points: Point[], opts?: { strokeColor?: string; strokeWeight?: number; strokeOpacity?: number })
  }
  class Icon {
    constructor(url: string, size: Size, opts?: any)
  }
  class Size {
    constructor(width: number, height: number)
  }
  class Geocoder {
    constructor()
    getPoint(address: string, cb: (point: Point) => void, city?: string): void
  }
}
