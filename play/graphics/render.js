// Renders the Play listing art and launcher icon PNGs.
// Run from any folder where `npm i playwright @fontsource/figtree` has been run: node <repo>/play/graphics/render.js
const { chromium } = require('playwright')
const fs = require('fs')
const path = require('path')

const root = path.resolve(__dirname, '../..')
const uri = (file, type) => `data:${type};base64,${fs.readFileSync(file).toString('base64')}`
const fontDir = path.join(process.cwd(), 'node_modules/@fontsource/figtree/files')
const fonts = [500, 600].map((w) => `@font-face{font-family:Figtree;font-weight:${w};src:url(${uri(`${fontDir}/figtree-latin-${w}-normal.woff2`, 'font/woff2')})}`).join('')
const watchScreen = (n) => uri(path.join(root, `play/wear-screenshots/${n}.png`), 'image/png')
const phoneScreen = uri(path.join(__dirname, 'src/phone-list.png'), 'image/png')

const SKY = '<stop offset="0" stop-color="#3FA0F0"/><stop offset=".55" stop-color="#5B8DEB"/><stop offset="1" stop-color="#7368DD"/>'

function random(seed) {
  return () => ((seed = (seed * 16807) % 2147483647) - 1) / 2147483646
}

function ridge(seed, width, base, height, rough) {
  const rnd = random(seed)
  let pts = [0.25, 0.8, 0.35, 1, 0.45, 0.75, 0.3].map((v) => v * (0.75 + rnd() * 0.35))
  for (let amp = rough; pts.length < 190; amp *= 0.52) {
    pts = pts.flatMap((p, i) => (i === pts.length - 1 ? [p] : [p, (p + pts[i + 1]) / 2 + (rnd() - 0.5) * amp]))
  }
  return pts.map((p, i) => [(i / (pts.length - 1)) * width, base - Math.max(p, 0.02) * height])
}

function mountains(seed, width, base, height, light, dark, snow) {
  const pts = ridge(seed, width, base, height, 0.3)
  const line = pts.map((p) => p.map((v) => v.toFixed(1)).join(',')).join(' ')
  const id = `m${seed}`
  const rnd = random(seed + 5)
  const top = Math.min(...pts.map((p) => p[1]))
  let faces = ''
  for (let i = 2; i < pts.length - 2; i++) {
    const [x, y] = pts[i]
    if (y < pts[i - 1][1] && y <= pts[i + 1][1]) {
      const drop = base - y
      const side = drop * (0.35 + rnd() * 0.35)
      const kink = drop * 0.45
      faces += `<polygon points="${x},${y} ${x + side * 0.3},${y + kink * 0.7} ${x + side * 0.15},${y + kink} ${x + side},${base} ${x - side * 0.1},${base} ${x - side * 0.12},${y + kink}" fill="${dark}" opacity=".34"/>`
    }
  }
  return `<defs><clipPath id="${id}"><polygon points="0,${base} ${line} ${width},${base}"/></clipPath>
    <linearGradient id="${id}g" x1="0" y1="${top}" x2="0" y2="${base}" gradientUnits="userSpaceOnUse"><stop offset="0" stop-color="${snow}"/><stop offset=".38" stop-color="${light}"/><stop offset="1" stop-color="${dark}"/></linearGradient></defs>
    <g clip-path="url(#${id})"><rect y="${top}" width="${width}" height="${base - top}" fill="url(#${id}g)"/>${faces}</g>`
}

function trees(seed, width, base, height, color) {
  const rnd = random(seed)
  let out = ''
  for (let x = -10; x < width + 10; x += height * 0.13) {
    const edge = Math.abs(x / width - 0.5) * 2
    const h = height * (0.22 + 0.78 * edge ** 1.6) * (0.65 + rnd() * 0.5)
    const w = height * 0.13
    out += `<path d="M${x - w},${base} L${x},${base - h} L${x + w},${base}Z"/>`
  }
  return `<g fill="${color}">${out}<rect y="${base - height * 0.1}" width="${width}" height="${height * 0.1}"/></g>`
}

function scene(w, h, horizon, scale) {
  const base = h * horizon
  const land = `${mountains(41, w, base, scale * 1.0, '#7FA6DF', '#5E86CF', '#F4F8FF')}
    ${mountains(97, w, base, scale * 0.62, '#5C83C8', '#3C62AE', '#A9C5EE')}${trees(7, w, base, scale * 0.3, '#1F4C86')}`
  const rnd = random(3)
  let ripples = ''
  for (let i = 0; i < 90; i++) {
    const t = rnd() ** 1.5
    const len = w * (0.04 + rnd() * 0.16) * (0.4 + t)
    ripples += `<rect x="${rnd() * w - len / 2}" y="${base + 6 + t * (h - base)}" width="${len}" height="${1 + t * 3}" rx="2" fill="${rnd() > 0.45 ? '#fff' : '#2C4FA8'}" opacity="${0.07 + rnd() * 0.12}"/>`
  }
  const cloud = (x, y, s, o) => `<g opacity="${o}" filter="url(#soft)"><ellipse cx="${x * w}" cy="${y * h}" rx="${s * 1.6}" ry="${s * 0.2}" fill="#fff"/><ellipse cx="${x * w + s * 0.5}" cy="${y * h - s * 0.14}" rx="${s * 0.8}" ry="${s * 0.2}" fill="#fff"/></g>`
  return `<svg class="bg" width="${w}" height="${h}"><defs>
    <linearGradient id="sky" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#2F93EC"/><stop offset=".6" stop-color="#79BDF5"/><stop offset="1" stop-color="#D9EEFF"/></linearGradient>
    <linearGradient id="lake" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#8DB9EE" stop-opacity=".35"/><stop offset=".5" stop-color="#5A80DE" stop-opacity=".8"/><stop offset="1" stop-color="#6A5FD6"/></linearGradient>
    <filter id="soft" x="-50%" y="-200%" width="200%" height="500%"><feGaussianBlur stdDeviation="${scale * 0.05}"/></filter>
    <filter id="mirror"><feGaussianBlur stdDeviation="${scale * 0.012} ${scale * 0.03}"/></filter>
    <clipPath id="water"><rect y="${base}" width="${w}" height="${h - base}"/></clipPath></defs>
    <rect width="${w}" height="${base + 2}" fill="url(#sky)"/>
    ${cloud(0.15, 0.13, scale * 0.5, 0.5)}${cloud(0.9, 0.24, scale * 0.55, 0.45)}${cloud(0.45, 0.4, scale * 0.45, 0.35)}
    ${land}
    <g clip-path="url(#water)"><rect y="${base}" width="${w}" height="${h - base}" fill="#8DB9EE"/>
      <g transform="translate(0 ${2 * base}) scale(1 -1)" filter="url(#mirror)" opacity=".75">${land}</g>
      <rect y="${base}" width="${w}" height="${h - base}" fill="url(#lake)"/>${ripples}</g></svg>`
}

const gradient = '<div class="bg" style="background:linear-gradient(170deg,#4FA8F3 0%,#5B8DEB 50%,#7368DD 100%);width:100%;height:100%"></div>'

function watch(x, y, size, screen, extra = '') {
  const band = size * 0.62
  return `<div class="watch" style="left:${x - size / 2}px;top:${y - size / 2}px;width:${size}px;height:${size}px;${extra}">
    <i class="band" style="width:${band}px;height:${size * 0.62}px;left:${(size - band) / 2}px;top:${-size * 0.44}px;border-radius:${size * 0.12}px ${size * 0.12}px 0 0"></i>
    <i class="band" style="width:${band}px;height:${size * 2}px;left:${(size - band) / 2}px;top:${size * 0.82}px"></i>
    <i class="crown" style="width:${size * 0.06}px;height:${size * 0.15}px;right:${-size * 0.035}px;top:${size * 0.425}px;border-radius:${size * 0.025}px"></i>
    <i class="case"></i><img src="${watchScreen(screen)}" style="inset:${size * 0.06}px;width:${size * 0.88}px;height:${size * 0.88}px"></div>`
}

const text = (html, top, size, extra = '') => `<div class="text" style="top:${top}px;font-size:${size}px;${extra}">${html}</div>`

const mark = (() => {
  const finder = (x, y) => `<rect x="${x + 1.15}" y="${y + 1.15}" width="13.2" height="13.2" rx="3.6" fill="none" stroke="#2B4BA6" stroke-width="2.3"/><rect x="${x + 5}" y="${y + 5}" width="5.5" height="5.5" rx="1.6" fill="#2B4BA6"/>`
  const dot = (x, y) => `<rect x="${x}" y="${y}" width="4.4" height="4.4" rx="1.4" fill="#2B4BA6"/>`
  return finder(36, 36) + finder(56.5, 36) + finder(36, 56.5) + dot(56.5, 56.5) + dot(62, 62) + dot(67.5, 56.5) + dot(56.5, 67.5) + dot(67.5, 67.5)
})()

// Same geometry as res/drawable/ic_launcher_*.xml; the viewBox is the part of an adaptive icon that is always visible
const icon = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72" width="100%" height="100%"><defs><linearGradient id="s" x1="0" y1="0" x2="0" y2="1">${SKY}</linearGradient></defs>
  <rect width="108" height="108" fill="url(#s)"/>
  <path d="M0,80 L22,62 L33,71 L48,56 L64,72 L82,55 L108,78 V108 H0Z" fill="#A9C5F5" fill-opacity=".55"/>
  <path d="M0,88 L18,78 L36,87 L58,76 L78,87 L94,77 L108,85 V108 H0Z" fill="#3B55B8" fill-opacity=".8"/>
  <circle cx="54" cy="54" r="30" fill="#fff"/>${mark}</svg>`

const page = (w, h, body) => `<style>${fonts}*{margin:0;box-sizing:border-box}body{width:${w}px;height:${h}px;overflow:hidden;position:relative;font-family:Figtree;color:#fff}
  .bg{position:absolute;left:0;top:0}.text{position:absolute;left:0;width:100%;text-align:center;font-weight:500;line-height:1.17;letter-spacing:-.01em;text-shadow:0 2px 24px rgba(20,60,140,.28)}
  .watch,.watch>*{position:absolute}.watch{filter:drop-shadow(0 ${w * 0.018}px ${w * 0.03}px rgba(20,30,90,.38))}
  .case{inset:0;border-radius:50%;background:linear-gradient(145deg,#4a4f5c,#14161d 40%,#23262f)}.watch img{border-radius:50%}
  .band{background:linear-gradient(90deg,#d5e0f7,#f6f9ff 45%,#c6d3ef)}.crown{background:linear-gradient(#777d8b,#2b2e37)}
  .phone{position:absolute;background:#14161d;box-shadow:0 30px 80px rgba(20,30,90,.4)}.phone img{display:block;width:100%}</style>${body}`

const W = 1080
const H = 1920
const art = {
  'feature-graphic': [1024, 500, `${scene(1024, 500, 0.8, 165)}
    ${text('DashCode', 92, 84, 'left:72px;width:520px;text-align:left;font-weight:600')}
    ${text('Your QR codes,<br>on your wrist', 194, 42, 'left:75px;width:520px;text-align:left')}${watch(770, 250, 330, 1)}`],
  'phone-1': [W, H, `${scene(W, H, 0.8, 480)}${text('DashCode', 150, 128, 'font-weight:600')}
    ${text('Your QR codes,<br>on your wrist', 345, 78)}${watch(W / 2, 1230, 620, 1)}`],
  'phone-2': [W, H, `${gradient}${text('Add your codes<br>on your phone', 160, 82)}
    <div class="phone" style="left:110px;top:470px;width:860px;padding:26px;border-radius:112px"><div style="overflow:hidden;border-radius:88px;background:#fef7ff;padding-top:44px"><img src="${phoneScreen}"></div></div>`],
  'phone-3': [W, H, `${gradient}${text('Swipe from one<br>to the next', 160, 82)}
    ${watch(-50, 1180, 440, 1, 'opacity:.8')}${watch(W + 50, 1180, 440, 3, 'opacity:.8')}${watch(W / 2, 1180, 640, 2)}`],
  'phone-4': [W, H, `${scene(W, H, 0.8, 480)}${text('Ready even when your<br>phone isn’t nearby', 160, 82)}${watch(W / 2, 1210, 700, 3)}`],
  'app-icon': [512, 512, icon],
}

;(async () => {
  const browser = await chromium.launch()
  const shoot = async (w, h, body, file) => {
    const tab = await browser.newPage({ viewport: { width: w, height: h } })
    await tab.setContent(page(w, h, body))
    await tab.evaluate(() => Promise.all([...document.fonts].map((f) => f.load())))
    await tab.screenshot({ path: file })
    await tab.close()
  }
  for (const [name, [w, h, body]] of Object.entries(art)) await shoot(w, h, body, path.join(__dirname, `${name}.png`))
  for (const [density, size] of Object.entries({ mdpi: 48, hdpi: 72, xhdpi: 96, xxhdpi: 144, xxxhdpi: 192 })) {
    for (const module of ['app', 'mobile']) await shoot(size, size, icon, path.join(root, `${module}/src/main/res/mipmap-${density}/ic_launcher.png`))
  }
  await browser.close()
})()
